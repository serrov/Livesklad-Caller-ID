# Этап 4 — определение входящего звонка

**Дата:** 30.11.2026  
**Статус:** завершён, проверен на Samsung S9 (Android 10, API 29).

---

## 1. Что реализовано

### CallScreeningService

- `LiveSkladCallScreeningService` с `android.permission.BIND_SCREENING_SERVICE`.
- Intent filter `android.telecom.CallScreeningService`.
- Роль `RoleManager.ROLE_CALL_SCREENING` (API 29).
- **Сначала** `respondToCall` с `allow all`, затем обработка номера.
- Не блокирует, не отклоняет, не заглушает звонок.
- Исходящие звонки игнорируются для lookup.
- Скрытые номера: `PRESENTATION_RESTRICTED`/`UNKNOWN` или пустой handle.

### PHONE_STATE fallback

- Manifest-receiver `android.intent.action.PHONE_STATE`.
- `READ_PHONE_STATE` + `READ_CALL_LOG`.
- Игнорирует broadcast без номера (второй дубль).
- Обновляет состояние звонка `RINGING` / `OFFHOOK` / `IDLE`.

### Обработка события

`CallDetectionCoordinator`:

- нормализация номера в E.164;
- дедупликация `SCREENING` + `PHONE_STATE` (окно 3 секунды);
- фоновый lookup через `LiveSkladRepository`;
- состояние `CallDetectionState` для будущего overlay;
- технические логи без номеров/имён:
  - `event=on_screen_call`;
  - `event=incoming`;
  - `event=lookup result=...`;
  - `event=call_state`;
  - `event=incoming_duplicate`.

### Onboarding

Экран «Определение звонков»:

- статус роли;
- кнопка назначения роли через системный экран;
- `READ_PHONE_STATE`;
- `READ_CALL_LOG`;
- кнопка «Открыть настройки приложения»;
- предупреждение о Samsung Smart Call.

Главный экран:

- статус «Определение звонков»;
- карточка кликабельна, есть кнопка «Настроить»;
- статус обновляется по `ON_RESUME`.

---

## 2. Проверка на устройстве

### Звонок 1 — неизвестный номер, приложение в памяти

- `Telecom` привязал `LiveSkladCallScreeningService`.
- `on_screen_call direction=0`, presentation allowed, номер получен.
- `PHONE_STATE RINGING` пришёл дважды: без номера и с номером.
- Пустой broadcast проигнорирован, реальный дедуплицирован.
- Lookup: `not_found`.
- Звонок не блокировался, завершился нормально.

### Звонок 2 — клиент из CRM, приложение в памяти

- Lookup: `found orders=1`, `fromCache=false`.
- Звонок зазвонил через ~94 мс после `onScreenCall`.
- Крашей нет.

### Звонок 3 — процесс убит, звонок от клиента

- Процесс приложения убит (`pidof` пуст).
- `ActivityManager` запустил процесс заново:
  ```
  Start proc ... for service { ...LiveSkladCallScreeningService }
  ```
- `SCREENING_BOUND` для нашего сервиса.
- Lookup: `found orders=1`, `fromCache=true`.
- Звонок не блокировался, крашей нет.

### Звонок 4 — холодный старт после оптимизации

- Процесс запущен заново.
- `respondToCall` вызывается до фоновой инициализации.
- Ringing через ~1,1 с после `onScreenCall`.
- Тёплый процесс: ~94 мс.
- Lookup: `found orders=1`, `fromCache=true`.

---

## 3. Важные наблюдения

1. **Samsung Dialer также привязывает свой CallScreeningService.**
   В логах `SCREENING_BOUND` есть и `com.samsung.android.dialer`, и наше приложение.
   Samsung-сервис привязывается первым; это может влиять на общую задержку.
2. **`presentation=1` — это `PRESENTATION_ALLOWED`** для `TelecomManager`.
   Скрытые номера: `PRESENTATION_RESTRICTED=2`, `UNKNOWN=3`.
3. **PHONE_STATE приходит дважды** при наличии `READ_CALL_LOG` + `READ_PHONE_STATE`.
   Один broadcast без номера, один с номером; порядок не гарантирован.
4. **Холодный старт** процесса добавляет ~1 секунду к ringing.
   Тёплый процесс — ~94 мс.
5. **Кэш работает в звонковом сценарии:** после убийства процесса lookup вернул `fromCache=true`.

---

## 4. Тесты

| Набор | Результат |
|---|---|
| Unit/API tests | ✅ 30 тестов, 0 ошибок |
| Room tests | ✅ 3 теста на SM-G960F |

Новый набор:

- `CallEventDeduplicatorTest` — 4 теста:
  - одинаковый номер в окне;
  - разные номера;
  - истечение окна;
  - reset.

---

## 5. Ограничения

1. **Холодный старт** ~1,1 с до ringing. Тёплый — ~94 мс.
   Причина: запуск процесса + инициализация + Samsung dialer screening.
2. **Samsung Dialer** имеет собственный screening-сервис, который привязывается первым.
3. **`READ_CALL_LOG`** — hard-restricted для Google Play; приложение sideload.
4. **Call waiting** и **скрытый номер** не проверены на реальном звонке.
5. **Нет overlay/уведомления** — Этап 5.
6. **Force Stop** — известное ограничение Android: приложение не запускается до ручного старта.
7. **Нет foreground service** для длительного lookup; на холодном старте процесс может быть убит после unbind, но текущие проверки прошли.

---

## 6. Следующий этап

**Этап 5 — overlay-карточка и fallback-уведомление:**

- `TYPE_APPLICATION_OVERLAY` + `SYSTEM_ALERT_WINDOW`;
- foreground service для карточки;
- компактная карточка клиента/заказов;
- скрытие после звонка;
- lock screen privacy;
- fallback heads-up notification;
- проверка на реальном звонке S9.
