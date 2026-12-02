# Подготовка репозитория GitHub

## Рекомендуемые настройки

- **Имя репозитория:** `livesklad-caller-id`
- **Видимость:** сначала `Private`; публиковать после выбора лицензии и проверки, что проект не нарушает условия LiveSklad.
- **Основная ветка:** `main`.
- **Язык:** Kotlin.

### Короткое описание (About)

```text
Карточка клиента и заказов LiveSklad при входящем звонке на Android
```

### Расширенное описание

```text
Android-приложение для мастерских и сервисных центров: определяет входящий звонок, находит клиента и его заказы в LiveSklad и показывает компактную карточку поверх экрана вызова. Приложение не управляет звонками и не использует стороннюю аналитику.
```

### Topics

```text
android
kotlin
jetpack-compose
caller-id
call-screening
live-sklad
crm
overlay
samsung
```

### Social preview

В настройках репозитория GitHub загрузите:

```text
docs/screenshots/github-cover.png
```

Размер обложки — 1280×640.

## Что подготовлено

- `README.md` — публичное описание, возможности, скриншоты, сборка и ограничения.
- `PRIVACY.md` — политика обработки данных.
- `SECURITY.md` — порядок сообщения об уязвимостях.
- `CHANGELOG.md` — история версий.
- `docs/API_PERMISSIONS.md` — создание API LiveSklad и разбор прав.
- `docs/screenshots/` — восемь изображений: интерфейс приложения, схема прав API и обложка `github-cover.png` 1280×640.
- `.github/workflows/android.yml` — сборка и unit-тесты на GitHub Actions.
- `.gitignore` — исключает локальные SDK-пути, key-store, APK, логи и внутреннее ТЗ.
- `.gitattributes` — единые окончания строк и бинарные форматы.

Скриншоты используют только вымышленные данные. Реальные клиенты, номера и заказы не публикуются.

## Перед первым коммитом

Проверить, что в индекс не попали:

- `local.properties`;
- `*.jks`, `*.keystore`, `keystore.properties`;
- `app/build/` и APK/AAB;
- `.gradle/`, `.kotlin/`, `.idea/`;
- `LiveSklad_CallerID_TZ_OpenCode.md`;
- реальные логи и скриншоты клиентов.

Команды:

```bash
git init
git add .
git status --short
```

Убедиться, что в списке нет перечисленных файлов. Затем:

```bash
git commit -m "Initial public release 0.1.0"
```

## Создание удалённого репозитория

Вариант через GitHub CLI:

```bash
gh repo create livesklad-caller-id --private --source=. --remote=origin --push
```

Вариант вручную:

```bash
git remote add origin git@github.com:<USER>/livesklad-caller-id.git
git branch -M main
git push -u origin main
```

Перед публикацией заменить `<USER>` на аккаунт GitHub.

## Первый релиз

1. Убедиться, что `versionCode = 1` и `versionName = "0.1.0"`.
2. Собрать и проверить APK.
3. Создать тег:

```bash
git tag -a v0.1.0 -m "LiveSklad Caller ID 0.1.0"
git push origin v0.1.0
```

4. Создать GitHub Release по тегу `v0.1.0`.
5. Заголовок: `LiveSklad Caller ID 0.1.0`.
6. Приложить к релизу **release APK**, подписанный собственным ключом.
7. Не загружать debug APK как production-релиз и не коммитить ключ подписи.

## Лицензия

Выбрана модель **source-available + коммерческое лицензирование**:

- `LICENSE` — бесплатное личное и внутреннее использование любой мастерской;
- `COMMERCIAL_LICENSE.md` — продажа, white-label, SaaS и распространение только по отдельному договору;
- `TRADEMARKS.md` — правила использования названия и логотипа;
- `THIRD_PARTY_NOTICES.md` — лицензии сторонних компонентов;
- `CONTRIBUTING.md` — условия передачи прав на внешние изменения.

Это не open-source лицензия. Публичный репозиторий не даёт права на коммерческое распространение.

Перед заключением платных коммерческих договоров рекомендуется юридическая проверка итоговых документов.
