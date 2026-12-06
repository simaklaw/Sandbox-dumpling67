FROM python:3.12-slim
WORKDIR /srv
COPY requirements.txt .
RUN pip install --no-cache-dir -r requirements.txt
COPY app ./app
# Не root: БД лежит в томе /data (DB_PATH=/data/licenses.db).
RUN useradd --system --uid 10001 --no-create-home appuser && mkdir -p /data && chown appuser /data
USER appuser
ENV PYTHONUNBUFFERED=1
EXPOSE 8000
# FORWARDED_ALLOW_IPS: адрес(а) reverse proxy, которым верим в X-Forwarded-For (иначе лимиты считаются по адресу прокси).
CMD ["uvicorn", "--factory", "app.main:create_app_from_env", "--host", "0.0.0.0", "--port", "8000", "--proxy-headers"]
