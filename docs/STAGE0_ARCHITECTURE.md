# Архитектурная записка — LiveSklad Caller ID (Этап 0)

**Дата:** 30.11.2026  
**Статус:** проект решения, код не писался  
**Связанные документы:**

- `docs/LIVESKLAD_API_RESEARCH.md`
- `docs/ANDROID_CALL_DETECTION.md`
- `docs/KNOWN_LIMITATIONS.md`

---

## 1. Цель MVP

При входящем звонке на Samsung Android 10:

1. Получить номер, не задерживая и не изменяя звонок.
2. Нормализовать номер.
3. Мгновенно показать номер и кэшированные данные.
4. Найти клиента и его заказы в LiveSklad.
5. Показать компактную карточку поверх экрана звонка.
6. Если overlay недоступен — показать уведомление.
7. При ошибке сети/API — не мешать звонку, показать номер и кэш.

Не входит в MVP:

- блокировка/отклонение/запись звонков;
- исходящие звонки;
- default dialer;
- фоновая синхронизация всей базы;
- несколько аккаунтов LiveSklad;
- iOS/другие платформы.

---

## 2. Высокоуровневая схема

```
┌─────────────────────────────────────────────────────────────┐
│                        Android 10                           │
│                                                             │
│  CallScreeningService ──┐                                   │
│  (роль, до ringing)     │                                   │
│                         ├──► CallEventNormalizer            │
│  PHONE_STATE receiver ──┤      (номер, состояние, время)     │
│  (fallback, ringing)    │                                   │
│                         │                                   │
│  PhoneStateListener ────┘                                   │
│  (ответ/завершение)                                         │
│                                                             │
│                    CallSessionStore                         │
│                    (in-memory, StateFlow)                   │
│                         │                                   │
│          ┌──────────────┴──────────────┐                    │
│          ▼                             ▼                    │
│    Room cache                   LiveSklad API               │
│    (быстрый ответ)              (обновление)                │
│          └──────────────┬──────────────┘                    │
│                         ▼                                   │
│                  CallCardService                            │
│                  (foreground service)                       │
│                    │              │                         │
│                    ▼              ▼                         │
│             Overlay window    Notification fallback         │
│             (TYPE_APPLICATION_OVERLAY)                      │
└─────────────────────────────────────────────────────────────┘
```

---

## 3. Компоненты и ответственность

### 3.1. `calls/screening`

`LiveSkladCallScreeningService : CallScreeningService`

- Проверяет `callDirection == DIRECTION_INCOMING`.
- Извлекает `handle`, `handlePresentation`, `creationTimeMillis`.
- **Сразу** вызывает `respondToCall` с `allow all`.
- Передаёт событие в `CallSessionStore`.
- Запускает `CallCardService` (foreground).
- Не делает сетевых запросов до `respondToCall`.

### 3.2. `calls/state`

`PhoneStateReceiver : BroadcastReceiver`

- Слушает `android.intent.action.PHONE_STATE`.
- Берёт `EXTRA_STATE` и `EXTRA_INCOMING_NUMBER` (если есть).
- Игнорирует broadcast без номера, если уже есть сессия.
- Дедуплицирует с screening-событием.

`PhoneStateListener`

- Внутри `CallCardService` слушает `LISTEN_CALL_STATE`.
- `OFFHOOK` → ответ/разговор.
- `IDLE` → завершение, запуск таймера скрытия.

`CallSessionStore`

- Единственный источник истины о текущем звонке.
- `StateFlow<CallSession>`.
- Создаёт/обновляет/закрывает сессию.
- Защищён `Mutex`.

`CallEventDeduplicator`

- Склеивает события одного звонка.
- Ключ: `normalizedNumber + creationTime` (screening) или `normalizedNumber + state + elapsedRealtime` (broadcast).
- Не допускает двух lookup на один звонок.

### 3.3. `util`

`PhoneNumberNormalizer`

- libphonenumber.
- Вход: raw number + default region.
- Выход: `NormalizedPhone(e164, nationalDisplay, isValid, isPossible)`.
- Обрабатывает `+`, `8`, ведущий `0`, скобки, дефисы, пробелы.
- Не использует «последние 7 цифр» как универсальное правило.
- Скрытый номер → отдельный флаг, не нормализуется.

### 3.4. `data/livesklad`

`LiveSkladApi` (Retrofit)

- `POST /auth`
- `GET /counteragents`
- `GET /company/orders`
- `GET /shops`
- `GET /statuses` (для диагностики/настроек)
- `GET /orders/{id}` (только по действию пользователя)

`TokenManager`

- Хранит токен в памяти.
- Синхронизированный `authenticate()`.
- По `401` — один повторный `auth` и один повтор запроса.
- Не делает фоновый refresh.

`QuotaGuard` / `ApiBudget`

- Читает `remainRequest`, `expireDate`.
- При `429`/`403` запоминает `blockedUntil` и не делает запросов до него.
- Показывает статус в UI.
- Не повторяет `429`/`403`.

`LiveSkladRepository`

- `findCustomer(number)`: cache → API → cache.
- `getOrders(customerId)`: cache → API → cache.
- `lookup(number)`: объединяет, возвращает `LookupResult`.
- Типизированные ошибки: `Unauthorized`, `Forbidden`, `RateLimited`, `Server`, `Network`, `Timeout`, `Malformed`, `NotFound`, `Ambiguous`.

`DtoMapper`

- DTO → domain.
- Nullable-поля не подменяются фиктивными значениями.
- `isClosed` = `status.id/name` входит в `closedIds` («Выдан», «Отказ клиента от заказа», «Утилизирован»); не по `status.type`.

### 3.5. `data/local`

Room:

- `CustomerEntity`
- `CustomerPhoneEntity` (normalized, unique index)
- `OrderEntity`
- `LookupCacheEntity` (query, result type, customerId, ambiguous IDs, createdAt, expiresAt)
- `CallEventEntity` (история, выключена по умолчанию)
- `StatusEntity` (кэш статусов, если понадобится)

DAO:

- `findCustomerByNormalizedPhone`
- `getOrdersByCustomer`
- `getLookup`
- `upsert...`
- `clearCache`, `clearHistory`, `trimHistory(500)`

### 3.6. `overlay`

`OverlayController`

- Проверяет `Settings.canDrawOverlays`.
- Добавляет/обновляет/удаляет `TYPE_APPLICATION_OVERLAY`.
- Флаги: `FLAG_NOT_FOCUSABLE | FLAG_NOT_TOUCH_MODAL`.
- `gravity = TOP | CENTER_HORIZONTAL`.
- Не перекрывает нижние кнопки звонка.
- Учитывает `KeyguardManager` для приватности.

`CallCardView`

- Compose-контент в `ComposeView` с отдельным `LifecycleOwner`.
- Компактная карточка (приоритеты пользователя):
  - заголовок «Входящий звонок»;
  - имя или «Клиент не найден»;
  - номер;
  - **статус заказа** (бейдж с цветом);
  - **номер заказа** — выделяемый/копируемый текст (без ссылки);
  - **марка + модель** — `device` из списка (в этом аккаунте уже содержит марку+модель);
  - **оплата**: «К оплате: N», «Оплачен», «Без ремонта» (только «Готов» с ценой 0) или «Возврат: N»; если цена 0 и статус не «Готов» — строку оплаты не показывать;
  - дополнительно: краткое описание проблемы, дата поступления;
  - последние 2–3 заказа;
  - кнопки: «Копировать номер заказа», «Скрыть». Ссылки на CRM не делаем.
- Закрытые заказы: «Выдан», «Отказ клиента от заказа», «Утилизирован»; активные — все остальные, включая «Готов».
- `status.type` не использовать как признак закрытия: у «Отказ»/«Утилизирован» он `finish`.
- Lock screen: по умолчанию **показывать** имя и заказы; настройка «скрывать на lock screen» — выключена по умолчанию.
- Состояния: loading, found, notFound, error, stale, hiddenNumber.

### 3.7. `notifications`

- Канал `incoming_call` — `IMPORTANCE_HIGH`, fallback-карточка.
- Канал `call_card_service` — `IMPORTANCE_LOW`, постоянное уведомление FGS.
- Проверка `areNotificationsEnabled()` и важности канала.
- `POST_NOTIFICATIONS` не нужен на API 29.
- Полноэкранный intent не используется.

### 3.8. `presentation`

- `MainActivity` — статус подключения, роли, overlay, разрешений, квоты.
- `SettingsScreen` — настройки.
- `TestLookupScreen` — ручной поиск.
- `HistoryScreen` — история.
- `CardActivity` — полная карточка (открывается по тапу на уведомление/карточку).
- `OnboardingScreen` — пошаговые разрешения.

### 3.9. `security`

`KeystoreSecretStore`

- AES/GCM/NoPadding, ключ в AndroidKeyStore.
- Хранит логин/пароль API (и, при необходимости, токен).
- Не пишет секреты в Room/логи.
- Кнопка «Удалить сохранённый ключ».
- `allowBackup=false` или исключение секретов из backup.

### 3.10. `app`

`CallerIdApplication`

- Создаёт `AppContainer` (ручной DI).
- Инициализирует Room, Retrofit, Keystore, каналы уведомлений.
- Не делает сетевых запросов при старте.

`AppContainer`

- Ленивые синглтоны.
- Без Hilt/Koin на MVP: меньше зависимостей и kapt/ksp.

---

## 4. Поток обработки звонка

1. `CallScreeningService.onScreenCall(details)`.
2. Если входящий — извлечь номер; если скрыт — сессия `HiddenNumber`, API не вызывать.
3. `respondToCall(allow all)`.
4. `CallSessionStore.start(...)`.
5. `startForegroundService(CallCardService)` с номером/сессией.
6. `CallCardService`:
   - `startForeground` (low-importance notification);
   - показать overlay/уведомление с номером и состоянием «Поиск…»;
   - нормализовать номер;
   - прочитать Room-кэш;
   - если кэш свежий — показать сразу;
   - если нет/устарел — выполнить lookup (с учётом квоты);
   - обновить карточку;
   - записать результат в Room.
   
   Детали lookup:
   1. `/statuses` (кэш 24 ч) → `closedIds` = «Выдан», «Отказ клиента от заказа», «Утилизирован»; `activeIds` = все остальные (включая «Готов»).
   2. `/counteragents?phone=<E.164>&pageSize=50` → exact-match по `phones[]`.
   3. `/company/orders?counteragentId=<id>&isVisible=true&pageSize=50&statusIds[]=<activeId>...` → активные заказы.
   4. Для карточки: `device` = марка+модель; если `soldPrice > 0` — `soldPrice - cash.summ` («К оплате» или «Оплачен»); если `0` и статус «Готов» — «Без ремонта»; если `0` и другой статус — оплату не показывать; если `cash.summ > 0` — «Возврат».
   5. Детали `GET /orders/{id}` — только по нажатию пользователя.
7. `PHONE_STATE`/`PhoneStateListener`:
   - `OFFHOOK` — ответ; оставить карточку на N секунд;
   - `IDLE` — завершение; скрыть через N секунд.
8. `CallCardService` удаляет overlay, `stopForeground`, `stopSelf`.

---

## 5. Состояния карточки

```
Hidden
  └─ Ringing
       ├─ Loading(number)
       ├─ Found(customer, orders, isStale)
       ├─ NotFound(number)
       ├─ Ambiguous(number, candidates)
       ├─ Error(number, cached?, error)
       └─ HiddenNumber
  └─ Answered / Ended
       └─ (таймер) → Hidden
```

Правила:

- `Loading` показывается максимум 300–500 мс, затем заменяется кэшем/результатом.
- `Found` с `isStale=true` — бейдж «данные могут быть устаревшими».
- `NotFound` — «Клиент не найден» + номер.
- `Ambiguous` — список кандидатов (2–3), без автоматического выбора.
- `Error` — номер + кэш (если есть) + понятная ошибка без секретов.
- `HiddenNumber` — «Номер скрыт», без API.

---

## 6. API-клиент: решения

| Вопрос | Решение |
|---|---|
| Библиотека | Retrofit + OkHttp |
| Сериализация | kotlinx.serialization (или Moshi; выбрать на Этапе 2) |
| Base URL | `https://api.livesklad.com` |
| Авторизация | `POST /auth`, `Authorization: <token>` |
| Таймауты | connect 3 с, read 4 с, write 3 с, call 5 с |
| Retry | GET: 1 повтор на `5xx`/таймаут; никогда на `429`/`403`; `401` — 1 re-auth + 1 повтор |
| Логи | без body; только метод, путь без query, статус, длительность |
| Ошибки | типизированные domain errors |
| Квота | `remainRequest`, `expireDate`, `blockedUntil` |
| Кэш | Room, TTL 10 мин (positive), 2 мин (negative), 5 мин (orders) |
| Секреты | Keystore; не в BuildConfig/Git/Room |

---

## 7. Нормализация телефона

- libphonenumber (`com.googlecode.libphonenumber`), Apache 2.0.
- Страна по умолчанию — настройка (по умолчанию RU, уточнить у пользователя).
- Форматы:
  - `+7 (999) 123-45-67` → `+79991234567`;
  - `8 999 123-45-67` → `+79991234567` (для RU);
  - `09991234567` → в зависимости от страны;
  - `+44 ...` → международный.
- Невалидный номер: показать как есть, API не вызывать (или вызвать только если пользователь явно ищет).
- Скрытый номер: `HiddenNumber`, API не вызывать.
- Сравнение — по E.164, не по raw string и не по последним 7 цифрам.
- При нескольких совпадениях — `Ambiguous`.

---

## 8. Кэш

| Данные | TTL | Комментарий |
|---|---|---|
| Клиент + телефоны | 10 мин | положительный результат |
| Заказы | 5 мин | чтобы карточка была свежей |
| «Не найден» | 2 мин | защита от повторных событий |
| «Ошибка сети/API» | не кэшировать как «не найден» | показывать ошибку/кэш |
| Статусы | 24 ч (если понадобятся) | редко меняются |
| История звонков | 500 событий | выключена по умолчанию |

Очистка:

- «Очистить кэш» — клиенты/заказы/lookup.
- «Очистить историю» — CallEvent.
- «Удалить credentials» — Keystore + токен.

---

## 9. Безопасность

- HTTPS only, `usesCleartextTraffic=false`.
- `allowBackup=false` или исключение секретов.
- Логи без ПДн: никаких номеров, имён, тел запросов/ответов, токенов.
- Ошибки без секретов.
- Нет сторонних SDK/аналитики/прокси.
- Нет `READ_CONTACTS`, если не понадобится.
- Нет `ANSWER_PHONE_CALLS`, `CALL_PHONE`, `RECORD_AUDIO`.
- Нет Accessibility Service.
- Нет root/скрытых API.
- Скриншоты экрана настроек с секретами — `FLAG_SECURE` (опционально).

---

## 10. UI/UX (MVP)

### Главный экран

- «LiveSklad Caller ID».
- Статус подключения: `Подключено` / `Ошибка` / `Не настроено`.
- Статус роли Call Screening.
- Статус overlay.
- Статус `READ_PHONE_STATE` / `READ_CALL_LOG`.
- Статус уведомлений.
- Остаток API-квоты (`remainRequest`).
- Кнопки: «Настроить LiveSklad», «Проверить номер», «История», «Настройки».

### Настройка API

- «Логин API», «Пароль API» (скрытый ввод).
- Показать/скрыть.
- «Проверить подключение».
- Результат: успех/401/403/сеть.
- «Удалить сохранённый ключ».

### Тестовый поиск

- Ввод номера.
- Поиск.
- Клиент + заказы.
- Ошибки.
- Проверка нормализации (показать E.164).

### Настройки

- Включить caller lookup.
- Показывать overlay.
- Fallback-уведомление.
- Время показа (5–10 с).
- Скрывать данные на lock screen — **выключено по умолчанию** (показываем имя и заказы).
- Показывать активные/закрытые заказы.
- TTL кэша.
- Страна по умолчанию.
- История on/off.
- Очистить кэш/историю.
- Удалить credentials.

### Онбординг

1. Объяснение, зачем приложению звонки.
2. Роль Call Screening (системный экран).
3. Overlay (системный экран).
4. `READ_PHONE_STATE` (runtime).
5. `READ_CALL_LOG` — опционально, с объяснением.
6. Уведомления/каналы.
7. Рекомендации по батарее Samsung (если нужно).
8. Проверка статусов.

---

## 11. Build configuration (предложение)

| Параметр | Значение | Комментарий |
|---|---|---|
| Язык | Kotlin | |
| UI | Jetpack Compose (Material 3) | |
| minSdk | 29 | решение для одного целевого устройства S9/Android 10; упрощает роль и onboarding |
| targetSdk | 29 | соответствует целевому Android 10; Play не требуется |
| compileSdk | 34 | для современных библиотек |
| JDK | 17 | |
| Gradle | 8.x + wrapper | |
| AGP | 8.x | |
| Модули | один `app` | без лишней модульности |
| DI | ручной `AppContainer` | без Hilt |
| Room | KSP | |
| Сеть | Retrofit + OkHttp + kotlinx.serialization | |
| Телефоны | libphonenumber | |
| Тесты | JUnit4, MockWebServer, Room in-memory | |

**Решение:** `minSdk 29`, потому что целевое устройство — Samsung S9 на Android 10, а поддержка API 26–28 требует отдельной ветки без роли Call Screening и не даёт выгоды для личного использования. При необходимости minSdk можно понизить до 26 позже.

---

## 12. План Этапа 1

### Предварительное условие

На текущей машине **не найдены**:

- JDK (`java` отсутствует);
- Android SDK (`ANDROID_HOME` пуст, `adb` отсутствует);
- Gradle;
- Android Studio;
- `~/.gradle`.

Это блокер сборки. До Этапа 1 нужно установить:

- JDK 17 (Temurin/Microsoft OpenJDK);
- Android SDK: Platform 29, Build-Tools, Platform-Tools;
- Android Studio (рекомендуется) или command-line tools;
- USB-драйвер Samsung / включить отладку по USB.

### Шаги Этапа 1

1. Создать Gradle-проект `LiveSkladCallerId` с одним модулем `app`.
2. Настроить Kotlin, Compose, theme, navigation.
3. Создать структуру пакетов по ТЗ (пустые/минимальные классы, без фейковой интеграции).
4. Главный экран со статусами (без API-интеграции).
5. Экран настроек (без API-интеграции).
6. README с командами сборки.
7. Собрать `assembleDebug`.
8. Установить на Samsung/эмулятор API 29, проверить запуск.

### Acceptance Этапа 1

- `gradlew assembleDebug` успешен;
- APK устанавливается;
- приложение запускается на API 29;
- UI открывается, навигация работает;
- нет API-запросов и фейковых данных;
- README описывает сборку.

---

## 13. Ответы пользователя (30.11.2026)

1. Устройство: **Samsung Galaxy S9 (SM-G960F/DS), Android 10, One UI 2.5, две SIM.**
2. Страна: **Россия**, номера РФ.
3. Клиенты CRM **не сохраняются** в телефонной книге; контакты не трогаем. Это снижает риск contact-gate: номера клиентов для Telecom — «не в контактах».
4. Официальное приложение LiveSklad пробовали: неудобное, зависает, показывает только имя. Нужно своё.
5. Закрытый заказ — **«Выдан»**; активные — все остальные статусы.
6. В карточке показывать: **имя, статус, номер заказа, марка+модель, сумма к оплате (если есть)**.
7. `minSdk` — на наше усмотрение; выбрано **29**.
8. Приложение для личного использования, sideload.

### Уточнения пользователя (30.11.2026)

- Полностью оплаченный заказ: пишем **«Оплачен»**, а не «К оплате: 0». При `soldPrice = 0`, `cash.summ = 0` и статусе «Готов» — **«Без ремонта»**; при `soldPrice = 0` и другом статусе — оплату не показывать; при `soldPrice = 0`, `cash.summ > 0` — **«Возврат: N ₽»**.
- «Отказ клиента от заказа» и «Утилизирован» — **закрытые**, как «Выдан». Активные — все остальные, включая «Готов».
- Ссылки на заказ в браузере **не нужны**: номер заказа выделяется/копируется для ручного ввода на другом ПК.
- Lock screen: по умолчанию **показывать** имя и заказы; настройка скрытия выключена.
- Пароль API изменён пользователем; старые данные для проверки больше не используются.

### Осталось выяснить

1. Только окружение сборки: JDK 17, Android SDK (platform 29), `adb`, Gradle/Android Studio.
2. Больше открытых вопросов по API нет.

---

## 14. Критерии выхода из Этапа 0

- ✅ Изучена документация LiveSklad, зафиксированы endpoint'ы, поля, лимиты, неизвестные.
- ✅ Изучены штатные API Android 10, выбран способ получения номера.
- ✅ Определён fallback и ограничения.
- ✅ Описана архитектура MVP.
- ✅ Определены риски Samsung и протокол проверки.
- ✅ Проверены авторизация, контрагенты, статусы, лимит, частичный поиск по телефону.
- ✅ Проверены заказы, мастерские, `statusIds[]`, `cash.summ`, активные/закрытые.
- ✅ Подтверждены «Оплачен», закрытые статусы, отказ от ссылок, lock screen.
- ⚠️ На машине нет JDK/Android SDK — Этап 1 заблокирован до установки.

**Следующий этап:** Этап 1 — каркас Android-приложения (Kotlin, Compose, структура пакетов, главный экран, настройки, сборка). Перед началом нужно установить JDK/SDK; API-доступ к заказам выдан и проверен.
