# TASK_STATE.md — Glass Nebula v1.0

Дата: 2026-12-02. Репозиторий: `Sango325/GLASS-NEBULA`, ветка `main`,
HEAD `6369ceb788fa59fcc3a336bb49e3763a1a8ae1d5` (совпадает с headSha прогона CI).
Рабочее дерево чистое (`git status --short` — 0 записей).

## Модель

- Субагенты (пакеты работ): **GLM-5.3-Flash**
- Главная сессия (оркестрация, интеграция): **GLM-5.4 High**

## Ограничения среды

- Локально нет JDK, Node и Rust: сборка и тесты — только в GitHub Actions.
- Все локальные проверки — по исходникам (grep, чтение, python-валидация).
- Git commit/push в этой задаче не выполнялись (по условию).

## Коммиты

| Хэш | Тема |
|---|---|
| `bf058c2` | Baseline: upstream Open Android DeX sources |
| `0e13bc1` | Glass Nebula v1.0: Android + Windows patch, CI build |
| `64aaf08` | Glass Nebula v1.0: fix CI build |
| `6369ceb` | Glass Nebula v1.0: fix CI build (HEAD, прогон CI #46934945032) |

## Задачи и статус

| # | Задача | Пакет | Статус | Примечание |
|---|---|---|---|---|
| 1 | Брендинг Android + строки RU/EN | android-branding | PARTIAL | Готово в исходниках; RU-файл создан; из CI не подтверждено |
| 2 | Тема Liquid Glass Android | android-themes, design | PARTIAL | Компиляция прошла в CI (compileDebugJavaWithJavac — UP-TO-DATE/успех), тесты упали в чужих файлах |
| 3 | Внешний дисплей, профили производительности, оверлей | android-gaming | PARTIAL | Компиляция прошла; оверлей/профили — DEVICE TEST REQUIRED |
| 4 | Редактор игровых профилей Android | android-editor | PARTIAL | Компиляция и 73/75 тестов прошли; 2 теста упали на координации плиток |
| 5 | Брендинг Windows | windows-branding | PARTIAL | tauri.conf.json/index.html/scrcpy.rs/desktop.yml правлены; Windows-сборка упала в чужом коде |
| 6 | Тема и настройки Windows (CSS-переменные) | windows-themes | IMPLEMENTED | Исходники готовы; tsc/сборка не прошли (Windows-сборка упала раньше) |
| 7 | Игровой маппер Windows + Genshin | windows-gaming | PARTIAL | Пресет и panic-мета есть; 4 ошибки компиляции Rust блокируют сборку |
| 8 | CI workflow | ci | PARTIAL | `glass-nebula.yml` исправлялся; прогон #46934945032: 2 jobs success, 2 failed |

## Тесты (GitHub Actions, прогон [#46934945032](https://github.com/Sango325/GLASS-NEBULA/actions/runs/46934945032))

Команда: `gh run view 46934945032 --json jobs` — статус прогона **failure**.

| Job | Заключение | Детали |
|---|---|---|
| `scrcpy-client` | ✅ success | Артефакт `scrcpy-client-win64`, 339 607 байт |
| `payloads` | ✅ success | Артефакт `phone-payloads`, 70 665 308 байт |
| `android` | ❌ failure | Шаг «Run the launcher's unit tests»: `:app:testDebugUnitTest` — 75 тестов, 2 упали: `DesktopWindowsTest > everyListedWindow_hasATaskManagerRow FAILED` (DesktopWindowsTest.java:253), `DesktopWindowsTest > everyListedWindow_hasATaskbarTile FAILED` (:196). `compileDebugJavaWithJavac` прошёл |
| `build-windows` | ❌ failure | `npx tauri build` exit 1: `could not compile open-android-dex-tauri (lib) due to 4 previous errors` |

Корни сбоев (сверены с исходниками в этой сессии):

- **Android (2 теста)**: `GameProfileEditorActivity` зарегистрирован в манифесте
  (`AndroidManifest.xml:285`) и исключён из `CaptionService.isDesktopTask`
  (`CaptionService.java:735`), но не добавлен в зашитые списки
  `LauncherActivity.addOwnWindowTiles` (grep — только javadoc-упоминание,
  `LauncherActivity.java:279`) и `TaskManagerActivity.ownRows` (grep — 0 вхождений).
  Известная координационная дыра из ревью пакета android-editor (пункты (b),(c)).
- **Windows (4 ошибки Rust)**:
  - `engine.rs:410:56` — E0614 `type Duration cannot be dereferenced`:
    `*up_at = Some((*d + *hold).max(now));`
  - `engine.rs:440:52` — та же ошибка, та же строка
  - `layout.rs:497:37` — E0308 `expected Input, found &Input`:
    `input(o, k).filter(|i| holdable(i))` при `fn holdable(i: Input)`
  - `layout.rs:643:49` — E0308 `expected &mut Map, found Map`:
    `let o = v.as_object_mut().unwrap_or_else(|| Map::new());`
  Все 4 строки подтверждены чтением файлов в этой сессии.

## Артефакты прогона

Проверка: `gh api repos/Sango325/GLASS-NEBULA/actions/runs/46934945032/artifacts`
→ `total_count = 2`:

| Артефакт | Размер |
|---|---|
| `scrcpy-client-win64` | 339 607 байт |
| `phone-payloads` | 70 665 308 байт |

Артефакты `GlassNebula-Android-v1.0` (APK) и `GlassNebula-Windows-v1.0`
(инсталлятор) **не загружены** — их задачи упали до шагов upload-artifact.
(Замечание: статус «Артефактов нет» в постановке задачи противоречит API —
артефакты есть; условие задач 2–3 выполняется, поэтому `dist/README.md` и
`dist/COMPATIBILITY.md` созданы.)

## Файлы, созданные в этой задаче

- `dist/README.md` — установка Windows/Android, 3 режима, RU+EN, пометка о тестовой подписи APK
- `dist/COMPATIBILITY.md` — матрица совместимости, статусы «требуется проверка на устройстве»
- `TASK_STATE.md` (этот файл)
- `GLASS_NEBULA_REPORT.md` — итоговый отчёт

## Блокеры

1. **Windows-сборка**: 4 ошибки компиляции Rust (см. выше) — `engine.rs:410,440`,
   `layout.rs:497,643`. Файлы пакета windows-gaming. Без исправления нет
   инсталлятора и нет VERIFIED-статусов Windows-функций.
2. **Android-тесты**: не выполнена координация плиток/строк для
   `GameProfileEditorActivity` в `LauncherActivity.addOwnWindowTiles` и
   `TaskManagerActivity.ownRows` — падают `DesktopWindowsTest` (2 теста).
3. **Ручные проверки на устройстве**: ни OnePlus 9 Pro, ни OnePlus 15,
   ни мониторы в среде недоступны — все device-зависимые функции имеют статус
   DEVICE TEST REQUIRED.
4. **Расход API**: инструментально в этой среде не измеряется. Фактические
   цифры — в кабинете Z.ai, отдельно по GLM-5.4 (главная сессия) и
   GLM-5.3-Flash (субагенты).
