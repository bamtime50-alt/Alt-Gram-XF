# Подготовка сборки Alt Gram XF

## Важно о текущем этапе

Workflow `.github/workflows/base-apk.yml` собирает **базовый Nagram XF** из upstream-ветки `dev`, меняя Android package name на `org.altgramxf`. Это технический первый этап, а не готовый Alt Gram XF: нижняя панель/плеер/Vosk из Aprel Gram и отдельная интеграция AyuGram ещё не внесены.

Исходники upstream скачиваются непосредственно во время CI вместе с рекурсивными submodules. Они не копируются в этот репозиторий автоматически.

## Секреты репозитория

Откройте **Settings → Secrets and variables → Actions → New repository secret** и добавьте:

| Secret | Содержание |
|---|---|
| `KEYSTORE_BASE64` | Собственный release keystore в Base64 |
| `KEYSTORE_PASS` | Пароль keystore |
| `ALIAS_NAME` | Имя ключевого alias |
| `ALIAS_PASS` | Пароль alias |
| `GOOGLE_SERVICES_JSON` | Полное содержимое собственного `google-services.json` для package `org.altgramxf` |

`TELEGRAM_APP_ID` и `TELEGRAM_APP_HASH` теперь необязательны **только для пробной базовой сборки**: если их не задать, Gradle использует встроенные fallback-значения upstream Nagram XF. Это не рекомендуется для публичного/производственного релиза; для собственного приложения следует получить собственные данные через Telegram Developer Portal и добавить их как secrets.

Не публикуйте приватные значения в Issues, README, коммитах или сообщениях. Не используйте чужой ключ подписи.

### Получение KEYSTORE_BASE64

На компьютере с файлом собственного `release.keystore`:

```bash
base64 -w 0 release.keystore
```

Скопируйте результат в secret `KEYSTORE_BASE64`. На macOS используйте `base64 < release.keystore | tr -d '\\n'`.

## Запуск

После добавления секретов откройте **Actions → Alt Gram XF base APK → Run workflow**. Результат появится в Artifacts как `altgramxf-nagram-baseline`.

Первый запуск может быть долгим: проект содержит крупные нативные зависимости и submodules.

## Следующие этапы

1. Успешно собрать базовую ветку и проверить установку/обновление с package `org.altgramxf`.
2. Внести отдельные launcher aliases и брендинг Alt XF.
3. Реализовать настройки Aprel Gram (dock, плеер, Vosk) по независимой реализации.
4. Добавить и проверить отдельный Ayugram settings section.
5. Сверить лицензии и атрибуцию всех заимствованных компонентов перед публикацией.
