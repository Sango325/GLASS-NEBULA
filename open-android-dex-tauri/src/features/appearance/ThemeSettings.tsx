import { useCallback, useEffect, useRef, useState } from "react";
import { error as logError } from "@tauri-apps/plugin-log";
import { load, type Store } from "@tauri-apps/plugin-store";
import { Icon } from "../../ui/Icon";
import { Segmented } from "../../ui/kit";
import { useLang, useT } from "../../lib/i18n";

/**
 * The settings surface for the design system in index.css.
 *
 * It writes the four driven variables — --accent, --item-radius, --glass-blur
 * and --surface-alpha — inline on :root, and sets `data-theme` / `data-palette`
 * there for the theme and palette blocks in the stylesheet. Nothing here
 * reaches past those five: every surface, radius and tint in the app is
 * computed from them, so a change lands everywhere at once.
 *
 * The choices persist through tauri-plugin-store (registered in lib.rs; the
 * main window's capability already grants store:default), in the same manner
 * as the clipboard switch in DesktopRouter: load once, set + save per change.
 *
 * Blur is honest: if the webview draws no backdrop-filter, the setting keeps
 * its stored value but applies as 0px — glass keeps its tint and translucency
 * — and the panel says so rather than pretending.
 */

export type ThemeName = "dark" | "light";
export type PaletteName = "nebula" | "graphite" | "twilight";

export interface Appearance {
  theme: ThemeName;
  palette: PaletteName;
  /** One of ACCENTS — a color the accent-ink/accent-soft mixes compute from. */
  accent: string;
  /** px. The radii ladder in index.css steps from this. */
  itemRadius: number;
  /** px of backdrop blur; 0 turns it off. */
  glassBlur: number;
  /** 0..1, the base of the surface ladder. */
  surfaceAlpha: number;
}

export const APPEARANCE_DEFAULTS: Appearance = {
  theme: "dark",
  palette: "nebula",
  accent: "#8b5cf6",
  itemRadius: 14,
  glassBlur: 24,
  surfaceAlpha: 0.06,
};

/** The accent choices, violet and blue first: what the reference asks for. */
export const ACCENTS: { label: string; color: string }[] = [
  { label: "Nebula violet", color: "#8b5cf6" },
  { label: "Iris blue", color: "#6d5bff" },
  { label: "Ice cyan", color: "#3ec8e0" },
  { label: "Comet rose", color: "#e07ba9" },
  { label: "Graphite", color: "#93a2b5" },
];

/** The palettes index.css roots under data-palette, with a swatch each. */
export const PALETTES: { id: PaletteName; label: string; hint: string; swatch: string }[] = [
  { id: "nebula", label: "Nebula", hint: "Deep indigo to violet", swatch: "#0f0b2b" },
  { id: "graphite", label: "Graphite", hint: "Neutral, no cast", swatch: "#0c0d10" },
  { id: "twilight", label: "Twilight", hint: "The plum end of space", swatch: "#150a26" },
];

const RADIUS_RANGE = [6, 22] as const;
const BLUR_RANGE = [0, 40] as const;
const ALPHA_RANGE = [0.005, 0.12] as const;

const STORE_FILE = "appearance.json";
const STORE_KEY = "appearance";

/** Whether this webview draws backdrop-filter at all. Computed once. */
export const BLUR_SUPPORTED =
  typeof CSS !== "undefined" &&
  (CSS.supports("backdrop-filter", "blur(1px)") || CSS.supports("-webkit-backdrop-filter", "blur(1px)"));

function clamp(v: number, lo: number, hi: number): number {
  return Math.min(hi, Math.max(lo, v));
}

/** Anything out of range or of the wrong shape falls back to the defaults. */
export function sanitizeAppearance(saved: unknown): Appearance {
  const d = APPEARANCE_DEFAULTS;
  if (typeof saved !== "object" || saved === null) return { ...d };
  const s = saved as Record<string, unknown>;
  const alpha =
    typeof s.surfaceAlpha === "number"
      ? Math.round(clamp(s.surfaceAlpha, ALPHA_RANGE[0], ALPHA_RANGE[1]) * 1000) / 1000
      : d.surfaceAlpha;
  return {
    theme: s.theme === "light" || s.theme === "dark" ? s.theme : d.theme,
    palette: PALETTES.some((p) => p.id === s.palette) ? (s.palette as PaletteName) : d.palette,
    accent: ACCENTS.some((a) => a.color === s.accent) ? (s.accent as string) : d.accent,
    itemRadius:
      typeof s.itemRadius === "number"
        ? clamp(Math.round(s.itemRadius), RADIUS_RANGE[0], RADIUS_RANGE[1])
        : d.itemRadius,
    glassBlur: typeof s.glassBlur === "number" ? clamp(Math.round(s.glassBlur), BLUR_RANGE[0], BLUR_RANGE[1]) : d.glassBlur,
    surfaceAlpha: alpha,
  };
}

/** The design system's whole state, written where index.css reads it. */
export function applyAppearance(a: Appearance): void {
  const root = document.documentElement;
  root.dataset.theme = a.theme;
  root.dataset.palette = a.palette;
  // 0 = off, in the stylesheet's own terms; an unsupported blur is off too,
  // however the setting is stored.
  const blurOn = BLUR_SUPPORTED && a.glassBlur > 0;
  root.style.setProperty("--accent", a.accent);
  root.style.setProperty("--item-radius", `${a.itemRadius}px`);
  root.style.setProperty("--glass-blur", blurOn ? `${a.glassBlur}px` : "0px");
  root.style.setProperty("--surface-alpha", String(a.surfaceAlpha));
}

export interface AppearanceApi {
  appearance: Appearance;
  update: (patch: Partial<Appearance>) => void;
  reset: () => void;
  blurSupported: boolean;
}

/**
 * Loads the saved appearance at boot and applies every change as it is made.
 * Lives in App, not in the panel, so the theme is on from the first paint and
 * stays on whether or not the panel is ever opened.
 */
export function useAppearance(): AppearanceApi {
  const [appearance, setAppearance] = useState<Appearance>(APPEARANCE_DEFAULTS);
  const current = useRef(appearance);
  current.current = appearance;
  const store = useRef<Store | null>(null);

  const commit = useCallback((next: Appearance) => {
    setAppearance(next);
    applyAppearance(next);
    const s = store.current;
    if (!s) return;
    const saving = s;
    saving
      .set(STORE_KEY, next)
      .then(() => saving.save())
      .catch((e) => logError(`appearance: cannot save: ${String(e)}`));
  }, []);

  const update = useCallback(
    (patch: Partial<Appearance>) => {
      commit(sanitizeAppearance({ ...current.current, ...patch }));
    },
    [commit],
  );

  const reset = useCallback(() => commit({ ...APPEARANCE_DEFAULTS }), [commit]);

  useEffect(() => {
    let live = true;
    // The defaults are the stylesheet's own values; put them on anyway so
    // data-theme / data-palette exist from the first paint.
    applyAppearance(APPEARANCE_DEFAULTS);
    load(STORE_FILE, { autoSave: false })
      .then(async (s) => {
        if (!live) return;
        store.current = s;
        const saved = await s.get<unknown>(STORE_KEY).catch(() => undefined);
        if (live && saved !== undefined) commit(sanitizeAppearance(saved));
      })
      .catch((e) => logError(`appearance: cannot read the saved appearance: ${String(e)}`));
    return () => {
      live = false;
    };
  }, [commit]);

  return { appearance, update, reset, blurSupported: BLUR_SUPPORTED };
}

// ── The panel ────────────────────────────────────────────────────────

function Slider({
  label,
  value,
  range,
  step = 1,
  suffix,
  onChange,
  disabled,
}: {
  label: string;
  value: number;
  range: readonly [number, number];
  step?: number;
  suffix: string;
  onChange: (v: number) => void;
  disabled?: boolean;
}) {
  return (
    <div>
      <div className="flex items-baseline justify-between gap-2">
        <p className="section-label">{label}</p>
        <span className={`mono text-[11.5px] ${disabled ? "text-[var(--ink-4)]" : "text-[var(--ink-2)]"}`}>
          {value}
          {suffix}
        </span>
      </div>
      <input
        type="range"
        min={range[0]}
        max={range[1]}
        step={step}
        value={value}
        disabled={disabled}
        aria-label={label}
        onChange={(e) => onChange(Number(e.target.value))}
        className="mt-1.5 w-full disabled:opacity-45"
        style={{ accentColor: "var(--accent)" }}
      />
    </div>
  );
}

/**
 * The controls themselves. Presentational — state lives in useAppearance, so
 * a change applies before this panel could even re-render.
 */
export function ThemeSettings({
  appearance,
  onChange,
  blurSupported,
}: {
  appearance: Appearance;
  onChange: (patch: Partial<Appearance>) => void;
  blurSupported: boolean;
}) {
  const t = useT();
  const [lang, setLang] = useLang();
  return (
    <div className="flex flex-col gap-5">
      {/* The interface language: EN or RU, remembered for the whole app. */}
      <section className="flex flex-col gap-2">
        <p className="section-label">{t("Language")}</p>
        <Segmented
          role="radiogroup"
          label={t("Language")}
          value={lang}
          onChange={setLang}
          options={[
            { value: "en" as const, label: "English" },
            { value: "ru" as const, label: "Русский" },
          ]}
        />
      </section>

      {/* Light and dark, through color-scheme and the root blocks. */}
      <section className="flex flex-col gap-2">
        <p className="section-label">{t("Theme")}</p>
        <Segmented
          role="radiogroup"
          label={t("Theme")}
          value={appearance.theme}
          onChange={(theme) => onChange({ theme })}
          options={[
            { value: "dark", label: t("Dark") },
            { value: "light", label: t("Light") },
          ]}
        />
      </section>

      {/* Canvas palettes, rooted in index.css under data-palette. */}
      <section className="flex flex-col gap-2">
        <p className="section-label">{t("Palette")}</p>
        <div className="grid grid-cols-3 gap-2" role="radiogroup" aria-label={t("Palette")}>
          {PALETTES.map((p) => {
            const on = appearance.palette === p.id;
            return (
              <button
                key={p.id}
                type="button"
                role="radio"
                aria-checked={on}
                className="choice items-stretch"
                onClick={() => onChange({ palette: p.id })}
              >
                <span
                  aria-hidden="true"
                  className="h-7 w-full rounded-[var(--r-sm)] shadow-[inset_0_0_0_1px_var(--line-2)]"
                  style={{ background: p.swatch }}
                />
                <span className="choice-title">{t(p.label)}</span>
                <span className="choice-hint">{t(p.hint)}</span>
              </button>
            );
          })}
        </div>
      </section>

      {/* The one accent the whole app mixes down from. */}
      <section className="flex flex-col gap-2">
        <p className="section-label">{t("Accent")}</p>
        <div className="flex items-center gap-2.5" role="radiogroup" aria-label={t("Accent")}>
          {ACCENTS.map((a) => {
            const on = appearance.accent === a.color;
            return (
              <button
                key={a.color}
                type="button"
                role="radio"
                aria-checked={on}
                aria-label={t(a.label)}
                title={t(a.label)}
                onClick={() => onChange({ accent: a.color })}
                className="flex h-8 w-8 items-center justify-center rounded-[var(--r-md)] transition-transform duration-150 hover:scale-105"
                style={{
                  background: a.color,
                  boxShadow: on
                    ? "0 0 0 2px var(--bg), 0 0 0 3.5px var(--accent)"
                    : "inset 0 0 0 1px rgba(22, 28, 42, 0.18)",
                }}
              >
                {on && <Icon name="check" size={14} className="text-white" />}
              </button>
            );
          })}
        </div>
      </section>

      {/* The radius the whole ladder steps from. */}
      <Slider
        label={t("Corner radius")}
        value={appearance.itemRadius}
        range={RADIUS_RANGE}
        suffix="px"
        onChange={(itemRadius) => onChange({ itemRadius })}
      />

      {/* The glass. 0 is off; a webview that cannot blur is off regardless. */}
      <section className="flex flex-col gap-2.5">
        <Slider
          label={t("Glass blur")}
          value={appearance.glassBlur}
          range={BLUR_RANGE}
          suffix="px"
          disabled={!blurSupported}
          onChange={(glassBlur) => onChange({ glassBlur })}
        />
        {!blurSupported ? (
          <div className="callout">
            <Icon name="info" size={14} />
            <span>{t("This webview draws no backdrop blur, so the glass keeps only its tint and translucency. The value is kept for a webview that can.")}</span>
          </div>
        ) : (
          <p className="caption">{t("0 turns the blur off — glass without it, on weak machines.")}</p>
        )}
        <Slider
          label={t("Surface translucency")}
          value={appearance.surfaceAlpha}
          range={ALPHA_RANGE}
          step={0.005}
          suffix=""
          onChange={(surfaceAlpha) => onChange({ surfaceAlpha })}
        />
      </section>
    </div>
  );
}
