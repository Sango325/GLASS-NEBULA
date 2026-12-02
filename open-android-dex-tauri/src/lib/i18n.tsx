import { createContext, useContext, useEffect, useState, type ReactNode } from "react";

/**
 * RU/EN for the shell's own UI. English strings double as dictionary keys: a
 * string with no Russian entry renders as itself, so the interface stays
 * readable while the dictionary grows. The phone mirrors its own screen and
 * its pages keep the phone's language — this covers only what we render.
 */
export type Lang = "en" | "ru";

const RU: Record<string, string> = {
  // Title bar
  "Sections": "Разделы",
  "Desktop": "Рабочий стол",
  "Apps": "Приложения",
  "Linux": "Linux",
  "Photos": "Фото",
  "Minimize": "Свернуть",
  "Close": "Закрыть",
  // Desktop page: the phone-screen toggle
  "Turn the phone's screen back on": "Включить экран телефона обратно",
  "Turn the phone's screen off": "Выключить экран телефона",
  "The phone's own panel wakes; the desktop here is untouched": "Панель телефона просыпается; рабочий стол здесь не затронут",
  "The desktop keeps running here if the phone allows a display with the panel off": "Рабочий стол продолжает работать здесь, если телефон позволяет работать дисплею с выключенной панелью",
  // Desktop page
  "Glass Nebula couldn't start": "Glass Nebula не запустился",
  "The part of the app that talks to your phone didn't start. Try again — and if it keeps happening, restart the app.": "Часть приложения, которая общается с телефоном, не запустилась. Попробуйте снова, а если не поможет — перезапустите приложение.",
  "Welcome back": "С возвращением",
  "The desktop didn't open": "Рабочий стол не открылся",
  "Tap “Allow” on your phone": "Нажмите «Разрешить» на телефоне",
  "Connect your phone": "Подключите телефон",
  "Connect over Wi‑Fi": "Подключение по Wi‑Fi",
  "Moving to Wi‑Fi": "Переключение на Wi‑Fi",
  "Keep the cable plugged in for a moment — the desktop comes back over Wi‑Fi in a few seconds.": "Не вытягивайте кабель — рабочий стол вернётся по Wi‑Fi через несколько секунд.",
  "Your phone is back to normal.": "Телефон вернулся в обычный режим.",
  "Opening your desktop": "Открываем рабочий стол",
  "Your desktop is running": "Рабочий стол работает",
  "The desktop was closed": "Рабочий стол был закрыт",
  "Turn on SSH on your phone": "Включите SSH на телефоне",
  "A postmarketOS phone is plugged in, but it isn't letting computers in. Turn on its SSH, and its desktop opens here.": "Подключён телефон с postmarketOS, но он не пускает компьютеры. Включите на нём SSH — и его рабочий стол откроется здесь.",
  "Sign in to your phone": "Вход на телефон",
  "A postmarketOS phone is plugged in. Sign in with the username and the password or PIN you use on it, just this once, and its desktop opens here.": "Подключён телефон с postmarketOS. Один раз войдите с теми же именем и паролем или PIN, что и на нём, — и его рабочий стол откроется здесь.",
  "postmarketOS, connected with a USB cable.": "postmarketOS, подключён по USB-кабелю.",
  "Connecting to your phone": "Подключение к телефону",
  "Making room for the desktop": "Освобождаем место для рабочего стола",
  "A screen of its own, the size of this one": "Отдельный экран размером с этот",
  "Starting the desktop": "Запускаем рабочий стол",
  "Close the desktop and put the phone back to normal": "Закрыть рабочий стол и вернуть телефон в обычный режим",
  "Go wireless": "Перейти на Wi‑Fi",
  "Move to Wi‑Fi, then unplug the cable": "Перейти на Wi‑Fi, затем отсоединить кабель",
  "Home screen": "Главный экран",
  "Bring the desktop back in front of a full-screen app": "Вернуть рабочий стол поверх полноэкранного приложения",
  "Close the front app": "Закрыть переднее приложение",
  "For an app that has no close button": "Для приложения без кнопки закрытия",
  "Close its desktop": "Закрыть его рабочий стол",
  "Show desktop": "Показать рабочий стол",
  "Disconnect": "Отключить",
  "Open desktop again": "Открыть рабочий стол снова",
  "Use another phone": "Выбрать другой телефон",
  "What to do": "Что делать",
  "Don't see the question? Unlock your phone, or unplug it and plug it back in.": "Не видите вопроса? Разблокируйте телефон или переподключите кабель.",
  "In a terminal on the phone": "В терминале на телефоне",
  "Turn on USB debugging": "Включите отладку по USB",
  "A one-time switch in your phone's settings.": "Разовый переключатель в настройках телефона.",
  "Plug your phone in": "Подключите телефон кабелем",
  "Use a cable that carries data — some charging-only cables don't.": "Используйте кабель с передачей данных — некоторые кабели только для зарядки не подходят.",
  "Tick “Always allow from this computer” and you won't be asked again.": "Отметьте «Всегда разрешать этому компьютеру» — больше не спросит.",
  "What went wrong": "Что пошло не так",
  "Switching": "Переключаем",
  "to Wi‑Fi…": "на Wi‑Fi…",
  "The apps you open there stay open on the phone when you disconnect.": "Приложения, открытые там, остаются работать на телефоне после отключения.",
  // Notifications bell
  "Phone notifications": "Уведомления телефона",
  "Show the message": "Показать сообщение",
  "Ring when someone calls": "Звонить при входящем вызове",
  "Play a sound": "Проигрывать звук",
  "Clear on my phone too": "Убирать и на телефоне",
  "Apps": "Приложения",
  "Find an app": "Найти приложение",
  "Apps that notify you": "Приложения, присылающие уведомления",
  // Game editor
  "Loading": "Загрузка",
  "Drag a control onto the game's button, then click it to pick a key.": "Перетащите элемент на кнопку игры, затем нажмите его, чтобы назначить клавишу.",
  "Hold Ctrl + 5 to turn them off and let go of everything.": "Удерживайте Ctrl + 5, чтобы выключить управление и отпустить всё зажатое.",
  "Can't show the game here. Place the controls by eye, then test them in the game.": "Игру здесь показать нельзя. Расставьте элементы на глаз, затем проверьте их в игре.",
  "No controls yet. Add one above.": "Элементов пока нет. Добавьте сверху.",
  "Check the game's rules first": "Сначала проверьте правила игры",
  "Some online games don't allow a keyboard and mouse. Your account could be banned.": "Некоторые онлайн-игры не допускают клавиатуру и мышь. Аккаунт могут заблокировать.",
  "Use these controls here?": "Использовать эти элементы здесь?",
  "Dismiss": "Скрыть",
  "A starting point, not a promise: the game's buttons move between versions and devices, and an online game may not allow a keyboard and mouse. Your account could be banned.": "Отправная точка, а не гарантия: кнопки игры меняются между версиями и устройствами, и онлайн-игра может не допускать клавиатуру и мышь. Аккаунт могут заблокировать.",
  // Right-click menu
  "Actions here": "Действия здесь",
  // Phone switcher
  "postmarketOS phone": "телефон с postmarketOS",
  "Phone in use": "Используемый телефон",
  "Phones": "Телефоны",
  "Use this phone": "Выбрать этот телефон",
  // Close prompt
  "your phone": "ваш телефон",
  "DeX on": "Рабочий стол на",
  "and": "и",
  "more": "ещё",
  "Linux's desktop": "Рабочий стол Linux",
  "Linux desktops": "рабочих столов Linux",
  "Close Glass Nebula?": "Закрыть Glass Nebula?",
  "Cancel": "Отмена",
  "Closing…": "Закрытие…",
  "These close with it:": "Вместе с ним закроются:",
  "This closes with it:": "Вместе с ним закроется:",
  "To keep them running,": "Чтобы оставить их работать,",
  "To keep it running,": "Чтобы оставить его работать,",
  "minimize this window.": "сверните это окно.",
  // USB guide
  "Open": "Откройте",
  "Tap": "Нажмите",
  "seven times, and enter your PIN if asked. You'll see “Developer mode has been turned on”.": "семь раз и введите PIN-код, если спросит. Появится сообщение «Режим разработчика включён».",
  "Go back to": "Вернитесь в",
  "open": "откройте",
  "at the very bottom, and turn on": "в самом низу и включите",
  "Scroll to the bottom and tap": "Прокрутите вниз и нажмите",
  "seven times. Enter your PIN if asked.": "семь раз. Введите PIN-код, если спросит.",
  "Go to": "Перейдите в",
  "or": "или",
  "and search for": "и найдите там",
  "Search": "В",
  "for": "найдите",
  "and turn it on.": "и включите.",
  "Tap it seven times, and enter your PIN if asked.": "Нажмите на него семь раз и введите PIN-код, если спросит.",
  "Your phone's maker": "Марка вашего телефона",
  "Other": "Другая",
  "You only do this once. It can be turned off again in Developer options.": "Это делается один раз. Отключить можно там же, в пункте «Для разработчиков».",
  // Appearance settings
  "Language": "Язык",
  "Theme": "Тема",
  "Dark": "Тёмная",
  "Light": "Светлая",
  "Palette": "Палитра",
  "Nebula": "Туманность",
  "Graphite": "Графит",
  "Twilight": "Сумерки",
  "Deep indigo to violet": "Глубокий индиго к фиолетовому",
  "Neutral, no cast": "Нейтральная, без оттенка",
  "The plum end of space": "Сливовый край космоса",
  "Accent": "Акцент",
  "Nebula violet": "Туманная фиолет",
  "Iris blue": "Ирисовый синий",
  "Ice cyan": "Ледяной циан",
  "Comet rose": "Кометная роза",
  "Corner radius": "Скругление углов",
  "Glass blur": "Размытие стекла",
  "This webview draws no backdrop blur, so the glass keeps only its tint and translucency. The value is kept for a webview that can.": "Этот webview не рисует фоновое размытие, поэтому стекло сохраняет лишь оттенок и полупрозрачность. Значение сохранится для webview с поддержкой.",
  "0 turns the blur off — glass without it, on weak machines.": "0 отключает размытие — стекло без него, на слабых машинах.",
  "Surface translucency": "Полупрозрачность поверхностей",
  // Apps panel
  "couldn't open": "не открылось",
  "Connect your phone to open": "Подключите телефон, чтобы открыть",
  "Connect your phone to see its apps": "Подключите телефон, чтобы увидеть его приложения",
  "Plug it into": "Подключите его к",
  "or connect over Wi‑Fi on the Desktop tab.": "или соединитесь по Wi‑Fi на вкладке «Рабочий стол».",
  "opens in a window of its own as soon as your phone is here.": "откроется в отдельном окне, как только телефон подключится.",
  "They open in windows of their own as soon as your phone is here.": "Они откроются в отдельных окнах, как только телефон подключится.",
  "Its apps appear here, and each one opens in a window of its own.": "Его приложения появятся здесь, и каждое откроется в отдельном окне.",
  "Apps on": "Приложения",
  "Each app opens in a window of its own. Close it and the app is back on your phone.": "Каждое приложение открывается в отдельном окне. Закройте окно — приложение вернётся на телефон.",
  "Search apps": "Поиск приложений",
  "Search your phone's apps": "Поиск по приложениям телефона",
  "Getting your apps…": "Получаем приложения…",
  "The first time takes a moment while your phone gets ready.": "В первый раз это займёт немного времени: телефон готовится.",
  "Your phone's apps didn't load": "Приложения телефона не загрузились",
  "Try again": "Попробовать снова",
  "Nothing called “": "Ничего с названием «",
  "Try another name.": "Попробуйте другое название.",
  "notification": "уведомление",
  "notifications": "уведомлений",
  "Linux app": "Приложение Linux",
  "Open my apps here when my phone connects": "Открывать приложения здесь при подключении телефона",
  "Instead of the desktop. You can still open the desktop from the Desktop tab.": "Вместо рабочего стола. Сам рабочий стол по-прежнему доступен на вкладке «Рабочий стол».",
};

const LangContext = createContext<[Lang, (lang: Lang) => void]>(["en", () => {}]);
const STORE_KEY = "gn.lang";

function detect(): Lang {
  try {
    const saved = localStorage.getItem(STORE_KEY);
    if (saved === "ru" || saved === "en") return saved;
  } catch {
    // Private browsing may refuse storage; detection below still works.
  }
  return navigator.language.toLowerCase().startsWith("ru") ? "ru" : "en";
}

export function LangProvider({ children }: { children: ReactNode }) {
  const [lang, setLang] = useState<Lang>(detect);
  useEffect(() => {
    currentLang = lang;
    document.documentElement.lang = lang;
    try {
      localStorage.setItem(STORE_KEY, lang);
    } catch {
      // Same as above: the choice just does not survive a reload.
    }
  }, [lang]);
  return <LangContext.Provider value={[lang, setLang]}>{children}</LangContext.Provider>;
}

/** The current language and a way to change it (the settings switch). */
export function useLang(): [Lang, (lang: Lang) => void] {
  return useContext(LangContext);
}

/** Translate one UI string for the language. */
export function tr(lang: Lang, s: string): string {
  return lang === "ru" ? RU[s] ?? s : s;
}

/**
 * The language as it stands — the provider keeps this current — and a `tt()`
 * for places that are plain functions rather than components and so cannot
 * hold the hook: state cards, menu builders, dialogs assembled outside render.
 */
let currentLang: Lang = "en";
export function currentLanguage(): Lang {
  return currentLang;
}
export function tt(s: string): string {
  return tr(currentLang, s);
}

/** A `t("...")` bound to the current language, for components. */
export function useT(): (s: string) => string {
  const [lang] = useContext(LangContext);
  return (s: string) => tr(lang, s);
}
