import { useState, type ReactNode } from "react";
import { useT } from "../../lib/i18n";
import { Segmented } from "../../ui/kit";

/**
 * How to turn on USB debugging, for the phone in the person's hand.
 *
 * The one generic recipe that used to be here was Samsung's ("Software
 * information"), and on a Pixel or a Xiaomi that menu does not exist — which
 * is the moment a non-technical person gives up. So the three makers most
 * people own get their own exact path, and every other phone gets the recipe
 * that works on all of them: search Settings for the item by name.
 *
 * The menu names inside <P> are the phone's own Android strings and stay in
 * English on purpose: that is what the person sees on the phone screen.
 */

type Maker = "samsung" | "pixel" | "xiaomi" | "other";

const P = ({ children }: { children: ReactNode }) => <span className="ui-path">{children}</span>;

const GUIDES: Record<Maker, (t: (s: string) => string) => ReactNode[]> = {
  samsung: (t) => [
    <>
      {t("Open")} <P>Settings</P> → <P>About phone</P> → <P>Software information</P>.
    </>,
    <>
      {t("Tap")} <P>Build number</P> {t("seven times, and enter your PIN if asked. You'll see “Developer mode has been turned on”.")}
    </>,
    <>
      {t("Go back to")} <P>Settings</P>, {t("open")} <P>Developer options</P> {t("at the very bottom, and turn on")} <P>USB debugging</P>.
    </>,
  ],
  pixel: (t) => [
    <>
      {t("Open")} <P>Settings</P> → <P>About phone</P>.
    </>,
    <>
      {t("Scroll to the bottom and tap")} <P>Build number</P> {t("seven times. Enter your PIN if asked.")}
    </>,
    <>
      {t("Go to")} <P>Settings</P> → <P>System</P> → <P>Developer options</P> {t("and turn on")} <P>USB debugging</P>.
    </>,
  ],
  xiaomi: (t) => [
    <>
      {t("Open")} <P>Settings</P> → <P>About phone</P>.
    </>,
    <>
      {t("Tap")} <P>OS version</P> ({t("or")} <P>MIUI version</P>) {t("seven times.")}
    </>,
    <>
      {t("Go to")} <P>Settings</P> → <P>Additional settings</P> → <P>Developer options</P> {t("and turn on")} <P>USB debugging</P>,{" "}
      <P>USB debugging (Security settings)</P> {t("and")} <P>Install via USB</P>.{" "}
      {t("The last two need a Xiaomi account signed in.")}
    </>,
  ],
  other: (t) => [
    <>
      {t("Open")} <P>Settings</P> {t("and search for")} <P>Build number</P>. {t("Tap it seven times, and enter your PIN if asked.")}
    </>,
    <>
      {t("Search")} <P>Settings</P> {t("for")} <P>USB debugging</P> {t("and turn it on.")}
    </>,
  ],
};

export function UsbGuide() {
  const [maker, setMaker] = useState<Maker>("samsung");
  const t = useT();
  return (
    <div className="flex flex-col gap-3.5">
      <Segmented
        label={t("Your phone's maker")}
        role="radiogroup"
        value={maker}
        onChange={setMaker}
        className="w-full"
        options={[
          { value: "samsung", label: "Samsung" },
          { value: "pixel", label: "Pixel" },
          { value: "xiaomi", label: "Xiaomi" },
          { value: "other", label: t("Other") },
        ]}
      />
      <ol key={maker} className="howto fade-in">
        {GUIDES[maker](t).map((step, i) => (
          <li key={i}>{step}</li>
        ))}
      </ol>
      <p className="caption">{t("You only do this once. It can be turned off again in Developer options.")}</p>
    </div>
  );
}
