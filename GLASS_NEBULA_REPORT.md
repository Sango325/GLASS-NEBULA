# GLASS_NEBULA_REPORT.md — итоги Glass Nebula v1.0

Дата: 2026-12-02. Репозиторий: `Sango325/GLASS-NEBULA`, ветка `main`, HEAD `6369ceb`.
Базовый проект: Open Android DeX (GPL-3.0), лицензия и уведомления об авторах
сохранены (`LICENSE`, `COPYRIGHT` — не изменялись).

## Правило статусов

- **VERIFIED** — подтверждено прошедшим тестом или сборкой в CI.
- **IMPLEMENTED** — сделано в исходниках, но сборка/тест не прошли или не добрались.
- **DEVICE TEST REQUIRED** — требует ручной проверки на телефоне/ПК.
- **PARTIAL** — часть подтверждена, часть нет.
- **BLOCKED** — не выполнимо из-за сбоя.

## Результаты GitHub Actions

Прогон [#46934945032](https://github.com/Sango325/GLASS-NEBULA/actions/runs/46934945032),
workflow «Glass Nebula v1.0», workflow_dispatch, коммит `6369ceb` — **failure**.
Получено командами `gh run view 46934945032 --json jobs` и `gh run view 46934945032 --log-failed`:

| Job | Заключение | Что упало |
|---|---|---|
| `scrcpy-client` | success | — |
| `payloads` | success | — |
| `android` | failure | Шаг «Run the launcher's unit tests»: `:app:testDebugUnitTest`, 75 тестов, 2 упали (`DesktopWindowsTest.java:196` — taskbar tile, `:253` — Task Manager row) |
| `build-windows` | failure | `npx tauri build` exit 1 — 4 ошибки компиляции Rust |

Локально предупреждения вида «Node.js 20 is deprecated» и «setup-java v4 is deprecated»
в логе — некритичные deprecation-замечания, на результат не влияли.

### Корни сбоев (сверены с исходниками в этой сессии)

**Android — 2 упавших теста `DesktopWindowsTest`:**
`GameProfileEditorActivity` зарегистрирован в манифесте (`AndroidManifest.xml:285`)
и исключён из `CaptionService.isDesktopTask` (`CaptionService.java:735`), но не
добавлен в списки `LauncherActivity.addOwnWindowTiles` и `TaskManagerActivity.ownRows`
(grep: в LauncherActivity — только javadoc на `LauncherActivity.java:279`,
в TaskManagerActivity — 0 вхождений). Известная координационная дыра пакета
android-editor (не выполненные пункты (b),(c)).

**Windows — 4 ошибки Rust (`could not compile open-android-dex-tauri (lib)`):**
- `engine.rs:410:56` и `engine.rs:440:52` — E0614 `type Duration cannot be dereferenced`:
  `*up_at = Some((*d + *hold).max(now));`
- `layout.rs:497:37` — E0308 `expected Input, found &Input`:
  `input(o, k).filter(|i| holdable(i))` при `fn holdable(i: Input)` (layout.rs:521)
- `layout.rs:643:49` — E0308 `expected &mut Map, found Map`:
  `let o = v.as_object_mut().unwrap_or_else(|| Map::new());`

## Артефакты

`gh api repos/Sango325/GLASS-NEBULA/actions/runs/46934945032/artifacts` → 2 шт.:

| Артефакт | Размер | Путь/как получить |
|---|---|---|
| `scrcpy-client-win64` | 339 607 байт | страница прогона → Artifacts (URL: https://github.com/Sango325/GLASS-NEBULA/actions/runs/46934945032/artifacts) |
| `phone-payloads` | 70 665 308 байт | там же |

Не загружены (задачи упали до upload-artifact): `GlassNebula-Android-v1.0` (APK)
и `GlassNebula-Windows-v1.0` (NSIS-инсталлятор + portable zip). Имена файлов
внутри будущих артефактов заданы в `.github/workflows/glass-nebula.yml`
(APK → `dist/GlassNebula-Android-v1.0.apk`, :119; Windows →
`GlassNebula-Windows-v1.0-Setup.exe` / `-Portable.zip`, :495-497).

Локальная папка `dist/` в репозитории содержит только документацию
(`dist/README.md`, `dist/COMPATIBILITY.md`) — бинарных артефактов в ней нет.

## Что изменено в Android (openandroiddex-launcher)

Проверка ключевых фактов этой сессией: grep/чтение файлов.

1. **Брендинг и строки (android-branding)** — IMPLEMENTED (пакет ресурсов в CI
   прошёл компиляцию; сами строки в старых локалях заменились без правки кода):
   видимое имя → «Glass Nebula»; в `values/strings.xml` и 8 старых локалях имя
   заменено, создан полный `res/values-ru/strings.xml` (перевод RU, 25 упоминаний
   «Glass Nebula» — grep подтверждён). `applicationId com.ccrstech.openandroiddex.launcher`
   (`app/build.gradle`) и namespace не тронуты; `@string/app_name` в манифесте
   сохранён. Добавлены строки `gn_layout_*`, `gn_panic_*`, `gn_status_*`,
   `st_perf_profile_*`, `st_game_overlay_*`.
2. **Тема Liquid Glass (android-themes, design)** — PARTIAL: режим `nebula` в
   `DexTheme` (MODE_NEBULA, палитра, акценты #6d5bff/#8b5cf6), обои
   `wallpaper_nebula_blue/violet` (Spec в `Wallpapers.java` + vector drawables),
   честный fallback размытия через `Glass.radiusPx` (blurSupported), графитовый
   splash `dex_chrome`. Компиляция Java в CI прошла; точка входа темы из UI
   (пункт пикера `st_theme_nebula*`) не добавлена — режим достижим только
   значением pref `theme=nebula` (задокументировано ревью).
3. **Внешний дисплей и профили (android-gaming)** — PARTIAL: обнаружение внешнего
   монитора и запуск приложений на доступном дисплее поверх существующего
   механизма (`LauncherActivity.displayId/desktopWindowRect`); профили
   Eco/Balanced/Performance/Gaming (`PerfProfile.java`) управляют только
   реально доступными параметрами оболочки (reduce quality, анимации, размытие,
   герцовка панели — `preferredDisplayModeId`); игровой оверлей
   (`GameOverlay.java`) показывает реальные FPS/CPU/RAM и честный N/A для
   GPU/температуры/питания без root; восстановление оверлея на новой сессии
   исправлено (`LauncherActivity.java:969`). Компиляция в CI прошла, тестов
   на устройство нет.
4. **Редактор игровых профилей (android-editor)** — PARTIAL:
   `GameProfileEditorActivity` + `GameProfile.java` + `GameProfileStore.java`
   (формат `glass-nebula.game-controls`, импорт/экспорт, panic-комбинация,
   синхронизация правил парсинга с Windows-движком layout.rs, лимиты,
   KEPT-клавиши). Зарегистрирован в манифесте (`AndroidManifest.xml:285`),
   запускается из настроек (`SettingsActivity.java:2872`), исключён из
   isDesktopTask (`CaptionService.java:735`). Упавшие 2 теста — про отсутствие
   веток в `addOwnWindowTiles`/`ownRows`. Применение раскладки в чужой игре —
   только через Accessibility с согласием пользователя, при выключенном
   сервисе честно отключено.
5. **Запреты** — соблюдены в прочитанных файлах: телеметрии/рекламы/облака/
   секретов/макросов нет; GPU/температура/питание без root показываются как
   N/A, не имитируются; разгон и bypass charging не реализованы.

## Что изменено в Windows (open-android-dex-tauri)

1. **Брендинг (windows-branding)** — IMPLEMENTED в исходниках: `tauri.conf.json`
   (productName/title «Glass Nebula», identifier `com.ccrstech.openandroiddex`
   сохранён, GPL-3.0-or-later, licenseFile `../../LICENSE`), `index.html`,
   `src/scrcpy.rs:407` PROCESS_NAME, `desktop.yml:888` (macOS-путь бандла).
2. **Тема и настройки (windows-themes, design)** — IMPLEMENTED: `src/index.css`
   — темы light/dark, палитры nebula/graphite/twilight через CSS-переменные
   (`--glass-blur`, `--surface-alpha`, `--item-radius`, `--accent`), космические
   обои-градиенты, светлая лавандовая тема; `src/features/appearance/ThemeSettings.tsx`
   — панель настроек с честным отключением размытия при отсутствии
   `backdrop-filter` (CSS.supports); подключено в `App.tsx` (меню Help →
   Appearance…). Строки панели — EN (механизма i18n в src/ нет).
3. **Игровой маппер (windows-gaming)** — PARTIAL/BLOCKED: общий формат профиля
   `glass-nebula.game-controls` (`apps/game/layout.rs`), готовый редактируемый
   пресет Genshin Impact (`apps/game/presets.rs:24`, `GENSHIN`): WASD —
   движение (stick), MouseRight — камера (look, always), MouseLeft — атака
   (hold), ShiftLeft — рывок (hold), Space — прыжок, E/Q — способности (tap),
   F — взаимодействие, 1–4 — персонажи, M — карта; panic
   `{"keys":["ControlRight","Digit5"],"releaseHeld":true}`; отдельной привязки
   «ПКМ — рывок» в пресете нет — ПКМ занят камерой (as coded in presets.rs).
   Panic/reference сохраняются через редактор (editor.rs `game_save` с meta,
   тест `done_keeps_the_meta_the_editor_page_sent`). **Сборка BLOCKED** —
   4 ошибки Rust (см. выше); cargo-тесты локально не запускались.
   Импорт/экспорт и сброс удерживаемых клавиш при потере фокуса — в исходниках,
   не подтверждены сборкой.
4. **Настройки разрешения/FPS/битрейта и профили устройств** — IMPLEMENTED в
   исходниках на основе существующих механизмов, VERIFIED-статуса нет (сборка
   Windows упала).

## Статусы функций (по правилу VERIFIED)

| Функция | Статус |
|---|---|
| Сборка Android-payloads (launcher APK + wmd dex + scrcpy server) | VERIFIED (job `payloads` success) |
| Сборка scrcpy-клиента win64 | VERIFIED (job `scrcpy-client` success) |
| Компиляция Java-лаунчера | VERIFIED (`compileDebugJavaWithJavac` прошёл до упавшего шага тестов) |
| Юнит-тесты лаунчера (75) | PARTIAL — 73 прошли, 2 упали |
| Брендинг Android (имя, RU/EN) | PARTIAL — компиляция прошла, APK-артефакт не загружен |
| Тема nebula на Android | PARTIAL — компилируется, точка входа в UI не подключена |
| Внешний дисплей Android | DEVICE TEST REQUIRED (механизм поверх существующего; в CI не проверяется) |
| Профили Eco/Balanced/Performance/Gaming | PARTIAL — компилируются; поведение (LTPO-панель, reduce quality) — DEVICE TEST REQUIRED |
| Игровой оверлей (реальные FPS/CPU/RAM, N/A для GPU/темп.) | PARTIAL — компилируется; на устройстве не проверялся |
| Редактор игровых раскладок + импорт/экспорт + panic | PARTIAL — компилируется, 2 теста координации плиток упали |
| Применение раскладки в игре (Accessibility) | DEVICE TEST REQUIRED — честно отключено при выключенном сервисе |
| Брендинг Windows | IMPLEMENTED (сборка не прошла в другом модуле) |
| Тема Liquid Glass Windows (CSS-переменные) | IMPLEMENTED — tsc/сборка не прошли |
| Игровой маппер Windows | BLOCKED — 4 ошибки компиляции Rust |
| Пресет Genshin Impact | IMPLEMENTED (presets.rs:24, значения как в коде; см. выше про ПКМ) — DEVICE TEST REQUIRED по координатам |
| Настройки разрешения/FPS/битрейта, профили устройств Windows | IMPLEMENTED — DEVICE TEST REQUIRED |
| Запреты (телеметрия/реклама/облако/имитация/античит/макросы) | IMPLEMENTED — проверено чтением прочитанных файлов пакетов |

## Genshin-профиль — статус

- Пресет существует и парсится тестом Layout::parse (presets.rs:94), формат
  `glass-nebula.game-controls` v1, shape reference 1600×900; panic
  Ctrl(Right)+5; привязки перечислены выше — все сверены с
  `presets.rs:24-60` в этой сессии.
- **Координаты anchor/offset не проверены на устройстве** — DEVICE TEST
  REQUIRED; значения — стартовая точка от layout.rs starter(), редактируемые
  пользователем. Это ограничение среды (нет телефона), задокументировано в
  плане.

## Внешний дисплей — статус

- Механизм запуска на доступном дисплее реализован поверх существующего
  (`LauncherActivity.displayId():7428`, `desktopWindowRect(int,int):7308`,
  `shapeForDesktop:7379` — определения сверены grep'ом в этой сессии).
- Требуется проверка на устройстве: OnePlus 9 Pro / OnePlus 15 + адаптер
  USB-C DP/HDMI, мониторы FHD/QHD/4K. В CI не проверяется.

## Ручные проверки (план для OnePlus 9 Pro / OnePlus 15)

Ни одна не выполнена — устройства в среде нет. Список из notDone-пунктов пакетов:

1. Установка APK (`adb install -r`) поверх Open Android DeX; обновление без потери данных.
2. Смена языка → русский UI (mode Automatic; принудительный выбор ru в
   переключателе лаунчера требует 1 строки в DexLocale.LANGUAGES — известное
   консультативное замечание).
3. Тема nebula: обои в пикере, рабочий стол, честный fallback размытия, splash.
4. Внешний монитор: обнаружение, запуск приложений на дисплее, FHD/QHD/4K.
5. LTPO-панель: герцовка профилями (preferredDisplayModeId), нагрев/троттлинг.
6. Оверлей: FPS/CPU/RAM на реальной игре, GPU/температура → N/A, отказ
   SYSTEM_ALERT_WINDOW.
7. Профили Eco/Balanced/Performance/Gaming: переключение, сохранение ручных
   тумблеров между сессиями.
8. Редактор раскладок: создание/импорт/экспорт профиля, panic-комбинация,
   dispatchGesture в конкретной игре при включённом Accessibility.
9. Windows: инсталлятор/portable (после исправления сборки), стрим USB→Wi-Fi,
   Genshin-профиль в реальной игре, потеря фокуса → сброс удерживаемых клавиш,
   panic Ctrl+5, светлая/тёмная тема, размытие на слабом GPU.

## Расход API

Инструментально в этой среде не измеряется. Фактические цифры нужно взять в
кабинете Z.ai **отдельно** по моделям: **GLM-5.4** (главная сессия) и
**GLM-5.3-Flash** (субагенты).

## Блокеры (кратко)

1. Windows-сборка: `engine.rs:410,440`, `layout.rs:497,643` (детали выше).
2. Android: ветки для `GameProfileEditorActivity` в
   `LauncherActivity.addOwnWindowTiles` и `TaskManagerActivity.ownRows`.
3. Все device-проверки (OnePlus 9 Pro/15, мониторы) — недоступны в среде.
