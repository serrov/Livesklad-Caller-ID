# Определение входящего звонка на Samsung Android 10

**Этап:** 0 (исследование, без кода приложения)  
**Целевое устройство:** Samsung Galaxy S9 (SM-G960F/DS), Android 10, One UI 2.5, две SIM  
**Дата:** 30.11.2026

---

## 1. Итог

Для Android 10 подтверждён следующий способ:

1. **Основной источник — `CallScreeningService` с ролью `ROLE_CALL_SCREENING`.**
   - Система сама привязывает сервис до начала звонка и передаёт номер в `Call.Details.getHandle()`.
   - Сервис обязан вызвать `respondToCall()` в течение ~5 секунд (внутренний таймаут AOSP — 4,5 с). Пока ответа нет, телефон **не начинает звонить**.
   - Поэтому сначала нужно **сразу разрешить звонок**, и только потом делать lookup в LiveSklad.
   - Роль назначается пользователем в системных настройках; приложение только открывает системный экран.

2. **Страховочный источник — broadcast `android.intent.action.PHONE_STATE`.**
   - Даёт номер, если у приложения есть `READ_CALL_LOG` (и `READ_PHONE_STATE` для самого broadcast).
   - Broadcast входит в список исключений для manifest-регистрации, поэтому может приниматься в фоне.
   - Нужен как fallback и как дополнительный канал для номеров из контактов, если `CallScreeningService` для них не вызывается.

3. **Жизненный цикл звонка** (ответ/завершение) — через `PhoneStateListener`/`PHONE_STATE`, потому что `CallScreeningService` не сообщает об окончании разговора.

4. **Карточка** — `TYPE_APPLICATION_OVERLAY` с `SYSTEM_ALERT_WINDOW`; fallback — высокоприоритетное уведомление. Полноэкранную Activity поверх звонка по умолчанию не использовать.

5. **Samsung-специфика требует проверки на физическом устройстве.** Документация Android и AOSP подтверждают API, но не гарантируют, что Samsung не перекроет overlay своим in-call UI и что роль не отключит встроенный Smart Call (Hiya).

**Официальное подтверждение реалистичности:** LiveSklad уже выпускает мобильное приложение с определителем номера. Справка LiveSklad прямо указывает: на Android 10 и новее нужно назначить LiveSklad приложением для определения номера, а также разрешить доступ к телефону, журналу звонков, контактам и показ поверх других окон. Это совпадает с выбранной архитектурой.

---

## 2. Задача и ограничения

Требуется:

- при входящем звонке получить номер;
- не блокировать, не отклонять, не заглушать и не отвечать на звонок;
- не задерживать начало звонка;
- показать карточку клиента;
- работать при закрытом UI, после закрытия из Recents и после перезагрузки (в пределах ограничений Android);
- иметь fallback, если overlay недоступен.

Нельзя:

- использовать Accessibility Service для чтения чужого UI;
- использовать root, скрытые API, перехват звонков;
- становиться default dialer без необходимости;
- запускать полноэкранную Activity поверх звонка без доказанной необходимости.

---

## 3. Вариант A — `CallScreeningService`

### 3.1. Что это

`android.telecom.CallScreeningService` — системный сервис, который Telecom привязывает для новых входящих и исходящих звонков. Он позволяет:

- блокировать/пропускать звонок;
- показывать caller ID UI.

Официальная документация: https://developer.android.com/reference/android/telecom/CallScreeningService

### 3.2. Роль и версия Android

- Класс существует с API 24.
- Роль `RoleManager.ROLE_CALL_SCREENING` добавлена в **API 29 (Android 10)**.
- На Android 10 пользователь назначает приложение через системный экран «Caller ID & spam app» / «Определение номера и защита от спама».
- Приложение запрашивает роль так:

```kotlin
val roleManager = getSystemService(RoleManager::class.java)
val intent = roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
startActivityForResult(intent, REQUEST_CODE)
```

Проверка: `roleManager.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)`.

Не назначать роль автоматически. Только показать объяснение и открыть системный экран.

### 3.3. Manifest

```xml
<service
    android:name=".calls.screening.LiveSkladCallScreeningService"
    android:exported="true"
    android:permission="android.permission.BIND_SCREENING_SERVICE">
    <intent-filter>
        <action android:name="android.telecom.CallScreeningService" />
    </intent-filter>
</service>
```

`android:permission` обязателен: система привязывается к сервису, а другие приложения не должны.

### 3.4. Что приходит в `onScreenCall`

`Call.Details` даёт:

| Метод | Что даёт | Использование |
|---|---|---|
| `getHandle()` | `Uri` вида `tel:+79991234567` | номер звонящего |
| `getHandlePresentation()` | `PRESENTATION_ALLOWED`, `RESTRICTED`, `UNKNOWN`, `PAYPHONE` | определить скрытый номер |
| `getCallDirection()` | `DIRECTION_INCOMING` / `OUTGOING` / `UNKNOWN` | обрабатывать только входящие |
| `getCreationTimeMillis()` | время создания звонка | уникальный ключ сессии/дедупликация |
| `getCallerDisplayName()` | имя от оператора/системы | может быть null; не заменяет CRM |
| `getAccountHandle()` | `PhoneAccountHandle` | SIM/аккаунт, если нужно |
| `getCallerNumberVerificationStatus()` | STIR/SHAKEN (API 30) | на API 29 недоступно |

Телефон приходит в `Uri`, обычно со схемой `tel:`. Нужно извлекать `schemeSpecificPart`, а не `toString()`.

### 3.5. Критично: таймаут и задержка звонка

Официальная документация:

> «For incoming calls, the `CallScreeningService` must call `respondToCall()` within 5 seconds of being bound… the user's device will not begin ringing until the response is received (or the timeout is hit).»

В AOSP Android 10 внутренний таймаут — `CALL_FILTERING_TIMED_OUT = 4500` мс. То есть практический бюджет — **менее 4,5 секунды**, а не «5 секунд на всё».

**Правило проектирования:**

1. В `onScreenCall` синхронно, без сети и без обращения к Room, вызвать:

```kotlin
val response = CallResponse.Builder()
    .setDisallowCall(false)
    .setRejectCall(false)
    .setSilenceCall(false)
    .setSkipCallLog(false)
    .setSkipNotification(false)
    .build()
respondToCall(callDetails, response)
```

2. Только после этого запускать lookup, overlay и уведомление.

**Нельзя** делать сетевой запрос до `respondToCall`: это задержит звонок на секунды и может привести к таймауту.

### 3.6. Ограничение: звонки из контактов

Это ключевой нюанс Android 10, который нужно проверить на Samsung.

В AOSP Android 10 (`CallScreeningServiceController`):

- если **carrier screening app не настроен** — Telecom сразу привязывает default dialer и **user-chosen** screening service для всех звонков;
- если **carrier screening app настроен** — сначала вызывается carrier-сервис; после того как он разрешил звонок, вызывается `checkContactExistsAndBindService()`, и user-chosen сервис привязывается **только если номера нет в контактах**.

Фрагмент AOSP:

```java
private void checkContactExistsAndBindService() {
    mCallerInfoLookupHelper.startLookup(mCall.getHandle(),
        new CallerInfoLookupHelper.OnQueryCompleteListener() {
            @Override
            public void onCallerInfoQueryComplete(Uri handle, CallerInfo info) {
                boolean contactExists = info != null && info.contactExists;
                if (!contactExists) {
                    bindDefaultDialerAndUserChosenService();
                } else {
                    finishCallScreening();
                }
            }
        });
}
```

Источник: https://android.googlesource.com/platform/packages/services/Telecomm/+/refs/heads/android10-dev/src/com/android/server/telecom/callfiltering/CallScreeningServiceController.java

**Вывод:**

- На большинстве устройств без carrier-специфичного screening-приложения user-chosen сервис получает **все** звонки, включая контакты.
- На устройстве/операторе, где настроен carrier screening app, звонки из контактов могут **не попадать** в наш сервис.
- Samsung может иметь собственную конфигурацию (Hiya/Smart Call), поэтому это нужно проверить на конкретном устройстве и SIM.
- Если звонки из контактов не приходят — это не блокер звонка, но функциональное ограничение. Fallback: `PHONE_STATE` broadcast (см. вариант B).
- **Для данного пользователя это ограничение почти не важно:** клиенты CRM не сохраняются в телефонной книге, поэтому нужные нам номера для Telecom — «не в контактах». Личные контакты могут не давать CRM-карточку, но там она и не нужна.

**Чего не делать:** запрашивать `READ_CONTACTS` «чтобы исправить» это. Проверка контактов выполняется внутри Telecom, а не в нашем приложении; наше разрешение на неё не влияет. `READ_CONTACTS` понадобится только если мы сами захотим показывать имена из телефонной книги, что для CRM-карточки не требуется.

### 3.7. Скрытые номера

При `getHandlePresentation() == PRESENTATION_RESTRICTED` или `UNKNOWN`, а также при `null`/пустом handle:

- показать «Номер скрыт»;
- **не вызывать LiveSklad API**;
- не пытаться восстановить номер из других источников.

### 3.8. Исходящие звонки

`CallScreeningService` может вызываться и для исходящих звонков (для caller ID). В нашей задаче:

- проверить `getCallDirection() == DIRECTION_INCOMING`;
- для исходящих не показывать карточку входящего;
- всё равно не блокировать/не менять звонок.

### 3.9. Второй звонок / call waiting

- `CallScreeningService` может вызываться для второго входящего звонка, даже если первый активен.
- `PHONE_STATE` при call waiting может не дать повторный `RINGING` (состояние остаётся `OFFHOOK`).
- Нужно проверить на Samsung: приходит ли `onScreenCall` для второго звонка.
- Если приходит — создать новую сессию и обновить карточку.
- Если не приходит — задокументировать ограничение; fallback только через `InCallService` (default dialer), что вне рамок.

### 3.10. Отзыв роли

Если пользователь снял роль:

- система больше не привязывает сервис;
- приложение должно показывать статус «Роль не назначена» и объяснение;
- не пытаться назначить роль автоматически;
- `PHONE_STATE` fallback может продолжать работать, если разрешения есть.

### 3.11. Плюсы и минусы

**Плюсы:**

- единственный штатный способ получить номер **до начала звонка**;
- не требует `READ_CALL_LOG` для caller ID;
- не требует default dialer;
- система сама запускает сервис, не нужен постоянный background-процесс;
- работает при закрытом UI и после перезагрузки (если роль назначена).

**Минусы:**

- роль эксклюзивна: может заменить Samsung Smart Call/Hiya;
- жёсткий таймаут 4,5–5 с;
- не сообщает об окончании звонка;
- на некоторых конфигурациях может не получать звонки из контактов;
- требует внимательного onboarding.

---

## 4. Вариант B — broadcast `PHONE_STATE`

### 4.1. Что это

`android.intent.action.PHONE_STATE` (`TelephonyManager.ACTION_PHONE_STATE_CHANGED`) — системный broadcast при изменении состояния вызова.

Официальная документация: https://developer.android.com/reference/android/telephony/TelephonyManager#ACTION_PHONE_STATE_CHANGED

### 4.2. Разрешения и extras

- Broadcast требует `READ_PHONE_STATE`.
- Если у приложения есть `READ_CALL_LOG`, приходит extra `EXTRA_INCOMING_NUMBER` с номером для входящих и исходящих.
- Если есть **и** `READ_CALL_LOG`, **и** `READ_PHONE_STATE`, broadcast приходит **дважды**: один с номером, второй с пустым номером. Порядок не гарантирован. Нужно игнорировать экземпляры без extra.
- `EXTRA_INCOMING_NUMBER` помечен deprecated в API 29; официальная рекомендация — использовать `CallScreeningService` для screening и `InCallService` для wearable. Но на Android 10 extra продолжает работать и остаётся публичным API.

### 4.3. Manifest-регистрация в фоне

`ACTION_PHONE_STATE_CHANGED` входит в список исключений из ограничений на implicit broadcasts. Manifest-регистрация разрешена; broadcast может быть получен, когда приложение не запущено.

Источник: https://developer.android.com/develop/background-work/background-tasks/broadcasts/broadcast-exceptions

### 4.4. Плюсы и минусы

**Плюсы:**

- работает без роли Call Screening;
- может покрывать звонки из контактов, если Samsung не привязывает screening-сервис;
- даёт состояние `RINGING`/`OFFHOOK`/`IDLE` для скрытия карточки;
- не требует default dialer.

**Минусы:**

- номер доступен только с `READ_CALL_LOG` (жёстко ограниченное разрешение для Google Play; для sideload — приемлемо);
- приходит в момент начала ringing, то есть позже, чем `CallScreeningService`;
- при dual-SIM/некоторых CDMA-случаях номер может быть пустым;
- при call waiting может не быть нового `RINGING`;
- deprecated extra (но рабочее на API 29);
- два broadcast'а на одно событие — нужна дедупликация.

---

## 5. Отклонённые варианты

### 5.1. `InCallService` / default dialer

`InCallService` даёт полный доступ к звонкам, но требует роли default dialer. Это:

- заменяет системное телефонное приложение;
- резко повышает риск сломать звонки;
- противоречит требованию «не менять системное приложение телефона».

**Не использовать.**

### 5.2. `CallLog` ContentObserver

Журнал звонков обновляется по факту завершения/пропуска звонка, а не в момент ringing. Для живой карточки не подходит. Можно использовать только для истории после звонка, но это не требуется.

**Не использовать для caller ID.**

### 5.3. Accessibility Service

Чтение UI телефонного приложения запрещено ТЗ и не является штатным API. **Не использовать.**

### 5.4. Полноэкранная Activity из background

Android 10 ограничивает запуск Activity из фона. Полноэкранная Activity:

- перекрывает системные кнопки ответа/отклонения;
- требует обходов BAL;
- ухудшает UX и повышает риск.

**По умолчанию не использовать.** Overlay — предпочтительный путь.

---

## 6. Сравнение вариантов

| Критерий | CallScreeningService | PHONE_STATE | InCallService | CallLog observer |
|---|---|---|---|---|
| Номер до начала звонка | ✅ | ❌ (в момент ringing) | ✅ | ❌ (после) |
| Нужна роль | ✅ ROLE_CALL_SCREENING | ❌ | ✅ default dialer | ❌ |
| Нужен READ_CALL_LOG | ❌ | ✅ для номера | ❌ | ✅ |
| Работает в фоне | ✅ система привязывает | ✅ manifest broadcast | ✅ | ⚠️ |
| Звонки из контактов | ⚠️ зависит от carrier screening | ✅ (если номер приходит) | ✅ | ✅ |
| Скрытые номера | ⚠️ handle null/RESTRICTED | ⚠️ extra пустой | ✅ | ⚠️ |
| Call waiting | ⚠️ проверить | ⚠️ часто не приходит | ✅ | ⚠️ |
| Риск сломать звонок | низкий (all-allowed) | низкий | высокий | низкий |
| Вердикт | **основной** | **fallback/страховка** | не использовать | не для live |

---

## 7. Выбранная архитектура

### 7.1. Гибридная схема

```
CallScreeningService (API 29+, роль)
        │  onScreenCall → сразу respondToCall(allow all)
        │  номер + creationTime
        ▼
   CallEventDeduplicator ◄──── PHONE_STATE receiver (READ_CALL_LOG + READ_PHONE_STATE)
        │                      номер + state + timestamp
        ▼
   CallSessionStore (in-memory, StateFlow)
        │
        ├──► Room cache (быстрый ответ)
        └──► LiveSklad API (обновление)
        │
        ▼
   CallCardService (foreground service)
        ├──► Overlay (TYPE_APPLICATION_OVERLAY)
        └──► Notification fallback (IMPORTANCE_HIGH)
```

### 7.2. Уровни разрешений и что работает

| Уровень | Что выдано | Что работает |
|---|---|---|
| 0 | только интернет | ручной поиск, без звонков |
| 1 | + роль Call Screening | карточка для звонков, которые система отдаёт сервису; без `READ_CALL_LOG` |
| 2 | + `READ_PHONE_STATE` | состояние звонка, скрытие карточки; broadcast без номера |
| 3 | + `READ_CALL_LOG` | номер в `PHONE_STATE`, покрытие контактов, дополнительный канал |
| 4 | + `SYSTEM_ALERT_WINDOW` | overlay-карточка; без него — уведомление |
| 5 | + отключение оптимизации батареи (рекомендация) | более стабильная работа в фоне, но не гарантия |

**Важно:** уровень 1 не требует `READ_CALL_LOG`. Это хороший «минимальный» режим: роль + overlay. `READ_CALL_LOG` предлагать как расширение для покрытия контактов, объясняя, зачем он нужен.

### 7.3. Дедупликация

Один звонок может дать:

- `onScreenCall`;
- `PHONE_STATE RINGING` (иногда дважды);
- повторный `onScreenCall` при перепривязке.

Алгоритм:

1. Ключ сессии — `normalizedNumber + creationTimeMillis` для screening.
2. Для broadcast — `normalizedNumber + state + elapsedRealtime`, склеивать с активной сессией, если она в состоянии `RINGING` и прошло < 2–3 секунд.
3. Не создавать новую карточку, если сессия уже активна для этого же звонка; обновлять существующую.
4. Новый звонок с тем же номером после `IDLE` — новая сессия.
5. Для повторного звонка с тем же номером в течение короткого времени использовать `creationTime`, а не только номер.

### 7.4. Тайминг

| Момент | Действие | Цель |
|---|---|---|
| 0 мс | `onScreenCall` | — |
| < 50 мс | `respondToCall(allow all)` | звонок не задерживается |
| < 100 мс | старт foreground service, нормализация, чтение кэша | — |
| < 300–500 мс | показать карточку из кэша или «Поиск клиента…» | быстрый отклик |
| 0,5–4 с | сетевой lookup, обновление карточки | онлайн-данные |
| ответ/завершение | скрыть через настроенную задержку (5–10 с) | не мешать звонку |

Карточка не должна ждать сеть. Сначала показываем номер и кэш/заглушку состояния, потом обновляем.

---

## 8. Отображение карточки

### 8.1. Overlay

**Разрешение:** `SYSTEM_ALERT_WINDOW` (special app access). Проверка — `Settings.canDrawOverlays(context)`. Запрос — `Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))`.

**Тип окна:** `WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY` (API 26+). Официально: «shown on top of all other apps», но **ниже** критических системных окон (status bar, IME и т.п.). In-call UI Samsung — это Activity, поэтому overlay должен быть выше неё, но это нужно проверить.

**Флаги:**

- `FLAG_NOT_FOCUSABLE` — не забирать фокус и клавиатуру;
- `FLAG_NOT_TOUCH_MODAL` — касания вне карточки проходят в телефонный UI;
- **не** `FLAG_NOT_TOUCHABLE`, иначе кнопки карточки не будут работать;
- `PixelFormat.TRANSLUCENT`;
- `gravity = TOP | CENTER_HORIZONTAL`;
- отступ сверху ниже status bar, боковые поля;
- ширина `MATCH_PARENT` с margins или фиксированная max-width;
- высота `WRAP_CONTENT`.

**Размещение:**

- верхняя часть экрана, чтобы не перекрывать кнопки «Ответить»/«Отклонить» (обычно внизу);
- не растягивать на весь экран;
- в landscape проверить, что кнопки звонка не вверху/сбоку;
- не использовать `FLAG_LAYOUT_NO_LIMITS`, чтобы не уехать под status bar.

**Touch:**

- карточка кликабельна в своих границах;
- вне карточки touch идёт в системный звонок;
- кнопки «Копировать номер заказа», «Скрыть» — внутри карточки; ссылки на CRM не используем;
- если карточка перекрывает кнопку звонка, пользователь не сможет ответить — это недопустимо. Безопаснее размещать сверху и ограничить высоту.

**Lock screen:**

- Проверить `KeyguardManager.isKeyguardLocked()` / `isDeviceLocked()`.
- По умолчанию **показываем** имя и заказы на lock screen (настройка скрытия выключена).
- Если пользователь включил настройку приватности — не показывать имя/заказы; максимум «Входящий звонок» и маскированный номер.
- `FLAG_SHOW_WHEN_LOCKED` устарел, но на Android 10 **работает для overlay**: проверено на S9 — карточка видна поверх lock screen.
- На новых версиях Android поведение флага нужно перепроверить; при необходимости использовать другой механизм.

**Экран выключен:** при входящем звонке система включает экран; overlay должен появиться. Проверить на устройстве.

**Другие полноэкранные приложения:** overlay должен быть выше; проверить в игре/видео.

**Overlay запрещён:** не пытаться обойти; показать fallback-уведомление.

### 8.2. Fallback-уведомление

- Отдельный канал `incoming_call` с `IMPORTANCE_HIGH`, звук/вибрация — по желанию пользователя.
- `NotificationCompat.Builder`:
  - `setSmallIcon(...)`;
  - `setContentTitle("Входящий звонок")`;
  - `setContentText("<Имя или номер>")`;
  - `setStyle(BigTextStyle)` с краткой строкой заказов;
  - `setCategory(CATEGORY_CALL)`;
  - `setPriority(PRIORITY_HIGH)`;
  - `setOnlyAlertOnce(true)`;
  - `setTimeoutAfter(...)`;
  - `setContentIntent(...)` → `CardActivity`;
  - `setDeleteIntent(...)` → скрыть.
- `POST_NOTIFICATIONS` на API 29 **не требуется**; канал обязателен.
- Полноэкранный intent по умолчанию **не использовать**. Если когда-то понадобится — с `USE_FULL_SCREEN_INTENT` (normal permission для target 29+) и после отдельного решения.
- Heads-up может быть подавлен системным in-call UI. Это нужно проверить; уведомление всё равно останется в шторке и будет доступно по тапу.

### 8.3. Почему не полноэкранная Activity

- Android 10 ограничивает background activity launches.
- Полноэкранная Activity перекрывает кнопки ответа/отклонения.
- Исключение для `SYSTEM_ALERT_WINDOW` позволяет запускать Activity из фона, но это не делает полноэкранную Activity хорошим решением.
- Если Activity понадобится для деталей, её открывает пользователь по тапу — это нормальный foreground-сценарий.

### 8.4. Жизненный цикл карточки

- Показать при `RINGING` входящего.
- Не показывать для исходящих.
- При ответе (`OFFHOOK`) — оставить на N секунд (по умолчанию 5–10) или скрыть сразу, настраиваемо.
- При завершении (`IDLE`) — скрыть сразу или через N секунд.
- При повторном событии того же звонка — обновить, не создавать вторую карточку.
- При втором входящем — обновить карточку на нового звонящего или показать вторую компактную строку (решение после теста).
- «Скрыть карточку» — убрать overlay, но не влиять на звонок.
- Если приложение убито — overlay исчезает; системный звонок продолжается.

---

## 9. Background, Samsung, автозапуск

### 9.1. Что не делать

- Не делать polling.
- Не держать постоянный foreground service «на всякий случай».
- Не использовать `BOOT_COMPLETED` без необходимости: screening-сервис система привяжет сама; manifest-receiver `PHONE_STATE` тоже работает после перезагрузки.
- Не просить отключить оптимизацию батареи «по умолчанию»; только рекомендация, если тесты покажут проблему.

### 9.2. Foreground service для карточки

- `CallScreeningService` живёт недолго; после `respondToCall` его могут отвязать.
- Чтобы lookup и overlay не умерли, сразу запустить `CallCardService` через `startForegroundService`.
- В `onStartCommand` — `startForeground` с **низкоприоритетным** постоянным уведомлением (отдельный канал `call_card_service`, `IMPORTANCE_LOW`), чтобы не дублировать heads-up.
- После скрытия карточки — `stopForeground(true)` и `stopSelf`.
- На API 29 ограничение на запуск FGS из фона ещё не такое строгое, как на Android 12+; целевое устройство — API 29. Для будущих версий Android это придётся пересмотреть.

### 9.3. Samsung battery optimization

- One UI может ограничивать фоновую активность («Адаптивная батарея», «Спящие приложения» — в зависимости от версии).
- `CallScreeningService` привязывается системой и имеет высокий приоритет, но FGS/receiver может пострадать.
- Проверить сценарии:
  - приложение в background;
  - закрыто из Recents;
  - после 30–60 минут бездействия;
  - после перезагрузки.
- Если есть проблема — показать экран рекомендаций: «Настройки → Приложения → LiveSklad Caller ID → Батарея → Не ограничивать» (путь зависит от One UI). Не требовать.
- Не обещать работу после Force Stop.

### 9.4. Recents vs Force Stop vs перезагрузка

| Сценарий | Ожидаемое поведение | Что проверить |
|---|---|---|
| Свайп из Recents | процесс может быть убит; система снова привяжет screening при звонке; manifest receiver работает | звонок, карточка |
| Force Stop в настройках | Android запрещает автозапуск до ручного открытия приложения; роль может остаться, но сервис не привяжется | честно задокументировать |
| Перезагрузка | роль сохраняется; screening привязывается системой; receiver работает | звонок после reboot |
| Обновление приложения | роль обычно сохраняется; проверить | звонок после update |

### 9.5. Samsung Smart Call / Hiya

- Samsung использует Hiya для «Caller ID and spam protection» (Smart Call): https://www.samsung.com/us/apps/smart-call/
- В Android 10 есть выбор «Caller ID & spam app»; роль эксклюзивна.
- Назначение нашего приложения **может отключить/заменить** встроенный Smart Call.
- Это нужно явно предупредить пользователя до назначения роли.
- Если Smart Call важен — предложить режим без роли (только `PHONE_STATE` fallback), объяснив, что карточка будет появляться позже и покрытие может быть хуже.
- Точное поведение на конкретной прошивке Samsung проверить.

Путь настроек (One UI 2, может отличаться):

```
Настройки → Приложения → Приложения по умолчанию → Определение номера и защита от спама
```

Справка LiveSklad подтверждает, что на Android 10+ приложение само открывает нужный экран настройки.

---

## 10. Матрица разрешений

| Разрешение | Тип | Зачем | Обязательно |
|---|---|---|---|
| `INTERNET` | normal | LiveSklad API | ✅ |
| `ACCESS_NETWORK_STATE` | normal | проверить сеть перед запросом (опционально) | ⚠️ только если используется |
| `READ_PHONE_STATE` | runtime | `PHONE_STATE` broadcast, `PhoneStateListener` | ✅ для fallback/жизненного цикла |
| `READ_CALL_LOG` | runtime, hard-restricted | номер в `PHONE_STATE`; покрытие контактов | ⚠️ опционально, объяснить |
| `SYSTEM_ALERT_WINDOW` | special | overlay | ⚠️ рекомендуется; есть fallback |
| `FOREGROUND_SERVICE` | normal | `CallCardService` | ✅ |
| `POST_NOTIFICATIONS` | runtime (API 33+) | уведомления на новых Android | ❌ не нужно на API 29 |
| `USE_FULL_SCREEN_INTENT` | normal | полноэкранный intent | ❌ не планируется |
| `READ_CONTACTS` | runtime | не нужно для CRM; не влияет на contact gate Telecom | ❌ |
| `READ_PHONE_NUMBERS` | runtime | не нужно; мы не читаем свой номер | ❌ |
| `ANSWER_PHONE_CALLS` | runtime | запрещено ТЗ | ❌ |
| `CALL_PHONE` | runtime | запрещено ТЗ | ❌ |
| `RECORD_AUDIO` | runtime | запрещено ТЗ | ❌ |
| `BOOT_COMPLETED` | normal | не требуется | ❌ |
| `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` | normal | не просить автоматически | ❌ |

**Про `READ_CALL_LOG`:** это «hard restricted» разрешение для Google Play. Для личного/sideload-приложения это допустимо, но пользователь должен понимать, зачем оно. Без него `CallScreeningService` всё равно даёт номер; `READ_CALL_LOG` нужен только для broadcast-канала и покрытия контактов.

---

## 11. Риски и что нужно проверить на устройстве

| ID | Риск | Вероятность | Проверка | Fallback |
|---|---|---|---|---|
| R1 | Overlay не виден поверх Samsung InCallUI | средняя | звонок при разблокированном экране | уведомление |
| R2 | Overlay виден, но перекрывает кнопки ответа | низкая при top-placement | визуальный тест | уменьшить высоту/сдвинуть |
| R3 | Heads-up не показывается во время звонка | высокая | overlay off + звонок | уведомление в шторке; карточка по тапу |
| R4 | Звонки из контактов не приходят в screening | зависит от carrier/Samsung | звонок с контакта | `PHONE_STATE` + `READ_CALL_LOG` |
| R5 | Роль отключает Samsung Smart Call | высокая | до/после назначения | предупреждение; режим без роли |
| R6 | Call waiting не даёт вторую карточку | средняя | второй звонок | документировать |
| R7 | Скрытый номер: handle null/пустой | средняя | звонок со скрытого номера | «Номер скрыт», без API |
| R8 | Dual-SIM: номер не тот/пустой | низкая | звонки на SIM1/SIM2 | тест |
| R9 | After Force Stop ничего не работает | высокая (по платформе) | Force Stop → звонок | документировать, не обещать |
| R10 | Samsung battery optimization убивает FGS | средняя | 30–60 мин в фоне | рекомендации по батарее |
| R11 | Канал уведомлений отключён пользователем | средняя | настройки канала | статус в UI |
| R12 | Overlay запрещён | частая | отозвать разрешение | уведомление |
| R13 | Роль недоступна/не открывается системный экран | низкая | `isRoleAvailable`, `ActivityNotFoundException` | открыть общие настройки + инструкция |
| R14 | Задержка звонка из-за lookup | критичная | замер до/после | respondToCall первым |

---

## 12. Протокол проверки на физическом Samsung (сокращённый)

Полный чек-лист будет в `docs/TEST_CHECKLIST.md` на Этапе 7. На Этапе 4–5 минимум:

1. Установить debug-сборку, назначить роль, выдать overlay/phone/call log.
2. Позвонить с незнакомого номера:
   - проверить, что звонок начинается без задержки;
   - в логах — `onScreenCall`, handle, direction, creationTime;
   - карточка появляется.
3. Позвонить с номера из контактов:
   - проверить, приходит ли `onScreenCall`;
   - если нет — приходит ли `PHONE_STATE` с номером;
   - карточка появляется.
4. Позвонить со скрытого номера:
   - `getHandlePresentation()`/handle;
   - карточка «Номер скрыт», API не вызывается.
5. Позвонить на SIM1 и SIM2 (если dual-SIM).
6. Экран заблокирован / выключен:
   - виден ли overlay;
   - не показываются ли CRM-данные при включённой приватности.
7. Overlay разрешён / запрещён:
   - overlay vs heads-up;
   - кнопки звонка работают.
8. Приложение в foreground / background / закрыто из Recents / после Force Stop / после перезагрузки.
9. Второй входящий во время разговора.
10. Повторный звонок с того же номера:
    - нет ли двух карточек/двух lookup.
11. Завершение звонка:
    - карточка скрывается через заданное время.
12. Samsung Smart Call:
    - работает ли встроенный определитель до/после назначения роли;
    - предупреждение пользователю.

Для логов использовать только технические события: `onScreenCall`, direction, presentation, длина номера (не сам номер), наличие handle, состояние, время. Не логировать имя/телефон/заказы.

---

## 13. Ссылки

- `CallScreeningService`: https://developer.android.com/reference/android/telecom/CallScreeningService
- Руководство по screening: https://developer.android.com/develop/connectivity/telecom/dialer-app/screen-calls
- `RoleManager.ROLE_CALL_SCREENING`: https://developer.android.com/reference/android/app/role/RoleManager#ROLE_CALL_SCREENING
- `Call.Details`: https://developer.android.com/reference/android/telecom/Call.Details
- `ACTION_PHONE_STATE_CHANGED`: https://developer.android.com/reference/android/telephony/TelephonyManager#ACTION_PHONE_STATE_CHANGED
- `EXTRA_INCOMING_NUMBER`: https://developer.android.com/reference/android/telephony/TelephonyManager#EXTRA_INCOMING_NUMBER
- Исключения implicit broadcasts: https://developer.android.com/develop/background-work/background-tasks/broadcasts/broadcast-exceptions
- Ограничения запуска Activity из фона: https://developer.android.com/guide/components/activities/background-starts
- Android 10 privacy changes: https://developer.android.com/about/versions/10/privacy/changes
- Android 10 behavior changes: https://developer.android.com/about/versions/10/behavior-changes-10
- `SYSTEM_ALERT_WINDOW`: https://developer.android.com/reference/android/Manifest.permission#SYSTEM_ALERT_WINDOW
- `TYPE_APPLICATION_OVERLAY`: https://developer.android.com/reference/android/view/WindowManager.LayoutParams#TYPE_APPLICATION_OVERLAY
- Time-sensitive notifications: https://developer.android.com/training/notify-user/time-sensitive
- AOSP `CallScreeningServiceController` (Android 10): https://android.googlesource.com/platform/packages/services/Telecomm/+/refs/heads/android10-dev/src/com/android/server/telecom/callfiltering/CallScreeningServiceController.java
- Samsung Smart Call (Hiya): https://www.samsung.com/us/apps/smart-call/
- Справка LiveSklad «Определитель номера на Android»: https://help.livesklad.com/ru/articles/2533

---

## 14. Итоговое решение

| Вопрос | Решение |
|---|---|
| Как получать номер? | `CallScreeningService` (основной) + `PHONE_STATE` (fallback/покрытие) |
| Когда отвечать на звонок? | Сразу, `allow all`, до любых lookup |
| Нужна ли роль? | Да, для основного режима; без неё — ограниченный fallback |
| Нужен ли `READ_CALL_LOG`? | Опционально, для broadcast-канала и контактов |
| Как показывать карточку? | Overlay `TYPE_APPLICATION_OVERLAY`; fallback — уведомление |
| Можно ли гарантировать overlay на Samsung? | ✅ проверено на S9: overlay виден поверх InCallUI и lock screen; fallback всё равно нужен |
| Можно ли гарантировать звонки из контактов? | Нет; зависит от carrier/Samsung; проверить |
| Можно ли гарантировать call waiting? | Нет; проверить |
| Что делать после Force Stop? | Ничего; честно задокументировать ограничение |
| Что делать без сети? | Показать номер + кэш, звонок не трогать |

---

## 15. Фактические результаты на Samsung S9 (30.11.2026)

- Роль `CALL_SCREENING` назначена (`dumpsys role`: holder `com.livesklad.callerid`).
- `READ_PHONE_STATE` и `READ_CALL_LOG` выданы.
- Samsung Dialer также привязывает свой `CallScreeningService`; в логах два `SCREENING_BOUND`:
  - `com.samsung.android.dialer`;
  - `com.livesklad.callerid`.
- Входящий звонок:
  - `on_screen_call direction=0`, `presentation=1` (это `PRESENTATION_ALLOWED` для `TelecomManager`);
  - номер получен, lookup выполнен;
  - звонок не блокировался.
- `PHONE_STATE` пришёл дважды: без номера и с номером; пустой проигнорирован, реальный дедуплицирован.
- Тёплый процесс: ringing через ~94 мс после `onScreenCall`.
- Холодный старт: ~1,1 с; процесс запускается системой для сервиса.
- После убийства процесса (`am kill`) система подняла процесс заново и привязала сервис; lookup вернул `fromCache=true`.
- Крашей нет.

**Вывод:** выбранная архитектура работает на Samsung S9 Android 10. Основное ограничение — задержка холодного старта и наличие второго screening-сервиса Samsung.

---

## 16. Фактические результаты Этапа 5 (01.12.2026)

### Overlay

- `TYPE_APPLICATION_OVERLAY` + `SYSTEM_ALERT_WINDOW` работает поверх Samsung InCallUI.
- Карточка размещается сверху, кнопки ответа/отклонения не перекрываются.
- На lock screen карточка видна благодаря `FLAG_SHOW_WHEN_LOCKED`.
- `FLAG_NOT_FOCUSABLE` не мешает нажимать «Копировать» и «×».
- Карточка скрывается при `ACTIVE`/`ENDED`.
- Первое появление: ~0,1 с из кэша, ~2,3 с без кэша.

### Приватность

- По умолчанию имя и заказы видны на lock screen.
- При включённой настройке карточка показывает «Входящий звонок» и «Данные скрыты на экране блокировки».
- Системный экран вызова Samsung может показывать имя из контактов/Smart Call — это не контролируется приложением.

### Fallback-уведомление

- Канал `call_card_high_v2`, `IMPORTANCE_HIGH`, беззвучный WAV, отдельный notification ID.
- Уведомление создаётся и содержит данные карточки.
- Samsung InCallUI подавляет heads-up и не даёт раскрыть шторку во время звонка.
- Практический вывод: overlay — основной путь; уведомление остаётся резервным и доступно в шторке после/во время звонка в зависимости от UI.

### Ограничения

- `FLAG_SHOW_WHEN_LOCKED` устарел; на Android 10 работает, на новых версиях требует проверки.
- Fallback-уведомление отменяется при завершении звонка.
- Копирование номера и кнопка закрытия проверены кодом, но не нажатием на реальном звонке.
