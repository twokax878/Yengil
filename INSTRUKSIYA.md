# Yengil — инструкция

## Установка APK
1. GitHub → репозиторий `twokax878/Yengil` → Actions → последний запуск `build` → Artifacts → `yengil-release-apk` (zip, внутри `yengil.apk`).
2. Скопируйте `yengil.apk` на телефон, откройте. Разрешите «Установка из неизвестных источников» для приложения, из которого открываете файл.
3. При первом запуске разрешите уведомления и «Физическую активность» (для шагов).

## Подпись (один раз)
Файлы лежат в `signing/` (в git не попадают): `yengil.jks`, `yengil.jks.b64`, `SECRETS.txt`.
GitHub → репозиторий → Settings → Secrets and variables → Actions → New repository secret. Добавьте 4 секрета: `KEYSTORE_B64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, `KEY_PASSWORD` (значения в `SECRETS.txt`). Затем Actions → build → Run workflow.
**Храните `yengil.jks` и пароль в двух местах** (менеджер паролей/флешка). Потеряете — новая версия не установится поверх старой (придётся удалить приложение и данные; сделайте резервную копию в приложении).
Не публикуйте ключ и пароли. Репозиторий публичный — секреты хранятся только в GitHub Secrets.

## Ключ Gemini API
1. https://aistudio.google.com/apikey → Create API key (бесплатный тариф).
2. В приложении: Sozlama → «Gemini API kaliti» → вставить → Saqlash. Ключ хранится зашифрованным (Android Keystore), не входит в APK и резервную копию.
3. Модель по умолчанию `gemini-3.8-flash`; можно изменить в том же разделе, если Google переименует.

## Данные
Всё хранится на телефоне. Резервная копия: Sozlama → Zaxira nusxa (JSON) / Tiklash. API-ключ в копию не попадает.
