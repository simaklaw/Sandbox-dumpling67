# Выпуск «Детской площадки»

## Что уже настроено
- Идентификатор `ru.simaklaw.playground`, версия 1.0 (`versionCode` 2). После публикации идентификатор менять нельзя.
- CI на каждый push собирает release APK и AAB (артефакт `app-release`). Без секретов подписи они неподписанные: в магазин их не загрузить.
- Боевые рекламные блоки Яндекса только в release, в debug демо. Продажи выключены (`MONETIZATION_ENABLED = false`).

## Что нужно сделать владельцу
1. **Ключ подписи** (один раз; потеря ключа = нельзя обновлять приложение, храните копию отдельно):
   `keytool -genkeypair -v -keystore release.jks -alias playground -keyalg RSA -keysize 4096 -validity 10000`
2. **Секреты GitHub** (Settings → Secrets and variables → Actions):
   `RELEASE_KEYSTORE_BASE64` (вывод `base64 -w0 release.jks`), `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD`.
3. **Политика конфиденциальности** (`docs/legal/PRIVACY_POLICY.md`): проставить дату и поля в скобках, опубликовать по открытой ссылке и указать её в карточке магазина. Пока продажи выключены, разделы о покупке лучше убрать или пометить как будущие.
4. **Карточка магазина**: название, описание, скриншоты, значок 512×512 (`tools/app_icon/play_store_512.png`), возрастная категория, отметка о рекламе.
5. **Проверка на телефоне** по `DEVICE_CHECKLIST.md` именно release-сборки (в ней настоящая реклама: не нажимать на свои объявления).
