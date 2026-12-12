"""Backend лицензий «Детской площадки»: заказы, ЮKassa, ключи, активация.

Принципы: статус оплаты определяет только ответ ЮKassa API (webhook лишь повод его запросить), секреты только из ENV,
ключ хранится хешем, выдача идемпотентна (по событию и по заказу)."""
from __future__ import annotations

import logging
import re
import time
import uuid
from collections import defaultdict, deque

from fastapi import FastAPI, HTTPException, Request
from fastapi.responses import HTMLResponse, JSONResponse
from pydantic import BaseModel, Field

from .config import Settings
from .db import Db
from .keys import Signer, key_for_order, key_hash, normalize_key
from .yookassa import YooKassaClient, YooKassaError

log = logging.getLogger("licenses")


# Длины ограничены, чтобы чужие запросы не раздували память и логи.
class OrderIn(BaseModel):
    product_id: str = Field(max_length=64)


class ActivateIn(BaseModel):
    license_key: str = Field(max_length=64)
    install_id: str = Field(max_length=100)
    app_version: str = Field(default="", max_length=32)


class StatusIn(BaseModel):
    license_id: str = Field(max_length=64)
    install_id: str = Field(max_length=100)


# Идентификаторы объектов ЮKassa (платёж, возврат): латиница, цифры, дефис; чужой мусор в их API не отправляем.
_YK_ID = re.compile(r"[A-Za-z0-9_-]{1,64}")


def _err(status: int, code: str) -> HTTPException:
    return HTTPException(status_code=status, detail=code)


def create_app(settings: Settings, yk: YooKassaClient, clock=time.time) -> FastAPI:
    app = FastAPI(title="Licenses", docs_url=None, redoc_url=None)
    db = Db(settings.db_path)
    signer = Signer(settings.signing_private_key_b64)
    fails: dict[str, deque] = defaultdict(deque)
    order_hits: dict[str, deque] = defaultdict(deque)

    @app.exception_handler(HTTPException)
    async def _http_error(_: Request, exc: HTTPException):
        return JSONResponse({"error": str(exc.detail)}, status_code=exc.status_code)

    def _prune(store: dict[str, deque], window_s: int) -> None:
        """Выбрасывает устаревшие отметки и пустые очереди, чтобы словарь не рос бесконечно."""
        now = clock()
        for key in list(store):
            q = store[key]
            while q and now - q[0] > window_s:
                q.popleft()
            if not q:
                del store[key]

    def _over_limit(store: dict[str, deque], ip: str, limit: int, window_s: int) -> bool:
        if len(store) > 5000:  # редкая уборка: хватает на обычную нагрузку, но не даёт раздуть память
            _prune(store, window_s)
        q = store.get(ip)
        if q is None:
            return False
        now = clock()
        while q and now - q[0] > window_s:
            q.popleft()
        if not q:
            del store[ip]
            return False
        return len(q) >= limit

    def client_ip(request: Request) -> str:
        # За reverse proxy адрес клиента подставляет uvicorn (--proxy-headers), если прокси указан в FORWARDED_ALLOW_IPS.
        return request.client.host if request.client else "unknown"

    def rate_limited(ip: str) -> bool:
        return _over_limit(fails, ip, settings.activate_fail_limit, settings.activate_fail_window_s)

    @app.get("/api/v1/products")
    def products():
        return [{"id": p.id, "title": p.title, "kind": p.kind, "price": p.price} for p in settings.products]

    @app.post("/api/v1/orders")
    def create_order(body: OrderIn, request: Request):
        product = settings.product(body.product_id)
        if product is None or product.kind != "durable":
            raise _err(400, "unknown_product")
        ip = client_ip(request)
        if _over_limit(order_hits, ip, settings.order_limit, settings.order_window_s):
            raise _err(429, "rate_limited")
        order_hits[ip].append(clock())
        order_id = str(uuid.uuid4())
        amount = f"{product.price:.2f}"
        now = int(clock())
        with db.tx() as c:
            c.execute("INSERT INTO orders(id, product_id, amount, status, created_at) VALUES (?,?,?,?,?)",
                      (order_id, product.id, amount, "pending", now))
            c.execute("INSERT INTO licenses(id, order_id, key_hash, product_id, status) VALUES (?,?,?,?,?)",
                      (order_id, order_id, key_hash(key_for_order(settings.license_key_secret, order_id)), product.id, "issued"))
        description = f"{product.title}: Детская площадка"
        try:
            payment = yk.create_payment(
                order_id=order_id, amount=amount, description=description,
                return_url=f"{settings.backend_base_url}/pay/return?order={order_id}",
                idempotence_key=order_id,
            )
            url = payment["confirmation"]["confirmation_url"]
            with db.tx() as c:
                c.execute("UPDATE orders SET yk_payment_id=? WHERE id=?", (payment["id"], order_id))
        except (YooKassaError, KeyError, ValueError, OSError) as e:
            log.error("create_payment failed for %s: %s", order_id, e)
            with db.tx() as c:
                c.execute("UPDATE orders SET status='failed' WHERE id=?", (order_id,))
            raise _err(502, "payment_unavailable")
        return {"order_id": order_id, "confirmation_url": url,
                "amount": {"value": amount, "currency": "RUB"}, "description": description}

    @app.get("/api/v1/orders/{order_id}")
    def order_status(order_id: str):
        with db.tx() as c:
            row = c.execute("SELECT status FROM orders WHERE id=?", (order_id,)).fetchone()
        if row is None:
            raise _err(404, "not_found")
        if row["status"] == "paid":
            return {"status": "paid", "license_key": key_for_order(settings.license_key_secret, order_id)}
        return {"status": "failed" if row["status"] in ("failed", "refunded") else "pending"}

    @app.get("/pay/return", response_class=HTMLResponse)
    def pay_return():
        return ("<html><meta charset='utf-8'><meta name='viewport' content='width=device-width,initial-scale=1'>"
                "<body style='font-family:sans-serif;padding:24px'><h2>Спасибо!</h2>"
                "<p>Вернитесь в приложение «Детская площадка» и нажмите «Я оплатил(а) — проверить».</p></body></html>")

    @app.post("/api/v1/yookassa/webhook")
    async def webhook(request: Request):
        try:
            data = await request.json()
            event = data["event"]
            obj_id = data["object"]["id"]
            if not isinstance(event, str) or not isinstance(obj_id, str) or not _YK_ID.fullmatch(obj_id):
                raise ValueError("bad ids")
        except (ValueError, KeyError, TypeError):
            raise _err(400, "bad_request")
        event_key = f"{event}:{obj_id}"
        with db.tx() as c:
            if c.execute("SELECT 1 FROM processed_events WHERE event_key=?", (event_key,)).fetchone():
                return {"ok": True}
        try:
            if event in ("payment.succeeded", "payment.canceled"):
                payment = yk.get_payment(obj_id)  # доверяем только ответу API ЮKassa, не телу уведомления
                _apply_payment(payment, event_key)
            elif event == "refund.succeeded":
                refund = yk.get_refund(obj_id)
                _apply_refund(refund, event_key)
            else:
                return {"ok": True}  # прочие события не нужны
        except (YooKassaError, OSError) as e:
            log.error("webhook %s: %s", event_key, e)
            raise _err(500, "retry")  # ЮKassa повторит доставку
        return {"ok": True}

    def _mark(c, event_key: str):
        c.execute("INSERT OR IGNORE INTO processed_events(event_key, at) VALUES (?,?)", (event_key, int(clock())))

    def _apply_payment(payment: dict, event_key: str):
        order_id = (payment.get("metadata") or {}).get("order_id")
        with db.tx() as c:
            order = c.execute("SELECT * FROM orders WHERE id=?", (order_id,)).fetchone() if order_id else None
            if order is None or order["yk_payment_id"] != payment.get("id"):
                log.warning("payment %s does not match any order", payment.get("id"))
                _mark(c, event_key)
                return
            amount = payment.get("amount") or {}
            if payment.get("status") == "succeeded" and payment.get("paid") and \
                    amount.get("currency") == "RUB" and amount.get("value") == order["amount"]:
                if order["status"] == "pending":
                    c.execute("UPDATE orders SET status='paid', paid_at=? WHERE id=?", (int(clock()), order["id"]))
                    c.execute("UPDATE licenses SET status='valid' WHERE id=? AND status='issued'", (order["id"],))
            elif payment.get("status") == "succeeded":
                log.error("amount mismatch for order %s: %s", order["id"], amount)
            elif payment.get("status") == "canceled" and order["status"] == "pending":
                c.execute("UPDATE orders SET status='failed' WHERE id=?", (order["id"],))
            _mark(c, event_key)

    def _apply_refund(refund: dict, event_key: str):
        with db.tx() as c:
            order = c.execute("SELECT * FROM orders WHERE yk_payment_id=?", (refund.get("payment_id"),)).fetchone()
            amount = refund.get("amount") or {}
            if order is not None and refund.get("status") == "succeeded":
                try:
                    full = float(amount.get("value", "0")) >= float(order["amount"])
                except ValueError:
                    full = False
                if full:  # частичный возврат доступ не отзывает
                    c.execute("UPDATE orders SET status='refunded' WHERE id=?", (order["id"],))
                    c.execute("UPDATE licenses SET status='revoked' WHERE id=?", (order["id"],))
            _mark(c, event_key)

    @app.post("/api/v1/licenses/activate")
    def activate(body: ActivateIn, request: Request):
        ip = client_ip(request)
        if rate_limited(ip):
            raise _err(429, "rate_limited")
        install_id = body.install_id.strip()
        if not install_id or len(install_id) > 100:
            raise _err(400, "invalid_install_id")

        def fail(status: int, code: str):
            fails[ip].append(clock())
            raise _err(status, code)

        now = int(clock())
        with db.tx() as c:
            lic = c.execute("SELECT * FROM licenses WHERE key_hash=?", (key_hash(normalize_key(body.license_key)),)).fetchone()
            if lic is None:
                fail(404, "invalid_key")
            if lic["status"] == "revoked":
                fail(403, "revoked")
            if lic["status"] != "valid":
                fail(402, "not_paid")
            have = c.execute("SELECT COUNT(*) AS n FROM activations WHERE license_id=?", (lic["id"],)).fetchone()["n"]
            known = c.execute("SELECT 1 FROM activations WHERE license_id=? AND install_id=?", (lic["id"], install_id)).fetchone()
            if known:  # повторная активация того же устройства слот не занимает
                c.execute("UPDATE activations SET last_at=? WHERE license_id=? AND install_id=?", (now, lic["id"], install_id))
            else:
                if have >= settings.max_activations:
                    fail(403, "too_many_activations")
                c.execute("INSERT INTO activations(license_id, install_id, first_at, last_at) VALUES (?,?,?,?)",
                          (lic["id"], install_id, now, now))
                have += 1
        return {"entitlement": signer.entitlement(lic["product_id"], lic["id"], now, install_id=install_id),
                "product_id": lic["product_id"], "activations_left": max(settings.max_activations - have, 0)}

    @app.post("/api/v1/licenses/status")
    def status(body: StatusIn):
        with db.tx() as c:
            lic = c.execute("SELECT status FROM licenses WHERE id=?", (body.license_id,)).fetchone()
            if lic is None:
                return {"active": True}  # неизвестную лицензию не отзываем (подпись токена проверена на устройстве)
            if lic["status"] == "revoked":
                return {"active": False}
            known = c.execute("SELECT 1 FROM activations WHERE license_id=? AND install_id=?",
                              (body.license_id, body.install_id)).fetchone()
        return {"active": bool(known)}

    return app


def create_app_from_env() -> FastAPI:
    s = Settings.from_env()
    return create_app(s, YooKassaClient(s.yookassa_shop_id, s.yookassa_secret_key))
