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

/** A `t("...")` bound to the current language, for components. */
export function useT(): (s: string) => string {
  const [lang] = useContext(LangContext);
  return (s: string) => tr(lang, s);
}
