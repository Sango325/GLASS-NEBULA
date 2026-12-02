/**
 * Built-in profiles, as starting points in the editor (apps/game/presets.rs
 * carries the same file for the computer's side and its tests). The editor's
 * "Genshin Impact" button reads this file with parseProfile (model.ts) for
 * the shape the editor opened on.
 *
 * A preset is a Glass Nebula controls file: what Import reads, without the
 * computer's own part. It is a beginning, not the truth — a game's buttons
 * move between versions, devices and languages, and an online game may not
 * allow a keyboard and mouse at all. Esc is nobody's control here: the engine
 * keeps it, and it gives the mouse back, which is how the game's own menu is
 * reached.
 */

/** The notice a preset carries with it, wherever it is shown. */
export const NOTE: string =
  "A starting point, not a promise: the game's buttons move between versions and devices, and an online game may not allow a keyboard and mouse. Your account could be banned.";

/** Genshin Impact, wide and tall (apps/game/presets.rs, GENSHIN). */
export const GENSHIN: string = String.raw`{
  "format": "glass-nebula.game-controls",
  "v": 1,
  "basedOn": "open-android-dex.game-controls@1",
  "meta": {
    "name": "Genshin Impact",
    "game": "com.miHoYo.GenshinImpact",
    "screen": { "bind": "shape", "reference": { "w": 1600, "h": 900 } }
  },
  "panic": { "keys": ["ControlRight", "Digit5"], "releaseHeld": true },
  "shapes": {
    "wide": {
      "stick": [
        { "id": "move", "at": { "from": "bottom-left", "dx": 0.30, "dy": -0.32 }, "size": 0.14,
          "keys": { "up": "KeyW", "left": "KeyA", "down": "KeyS", "right": "KeyD" } }
      ],
      "look": [
        { "id": "camera", "at": { "from": "right", "dx": -0.40, "dy": -0.12 }, "w": 0.76, "h": 0.60,
          "by": "always", "key": "MouseRight", "speed": 1.0, "deadzone": 0.05 }
      ],
      "button": [
        { "id": "attack", "at": { "from": "bottom-right", "dx": -0.22, "dy": -0.30 }, "key": "MouseLeft", "press": "hold" },
        { "id": "sprint", "at": { "from": "bottom-right", "dx": -0.10, "dy": -0.44 }, "key": "ShiftLeft", "press": "hold" },
        { "id": "jump", "at": { "from": "bottom-right", "dx": -0.34, "dy": -0.18 }, "key": "Space", "press": "hold" },
        { "id": "skill", "at": { "from": "bottom-right", "dx": -0.36, "dy": -0.38 }, "key": "KeyE", "press": "tap" },
        { "id": "burst", "at": { "from": "bottom-right", "dx": -0.48, "dy": -0.30 }, "key": "KeyQ", "press": "tap" },
        { "id": "interact", "at": { "from": "bottom-right", "dx": -0.22, "dy": -0.46 }, "key": "KeyF", "press": "tap" },
        { "id": "party-1", "at": { "from": "right", "dx": -0.07, "dy": -0.10 }, "key": "Digit1", "press": "tap" },
        { "id": "party-2", "at": { "from": "right", "dx": -0.07, "dy": -0.20 }, "key": "Digit2", "press": "tap" },
        { "id": "party-3", "at": { "from": "right", "dx": -0.07, "dy": -0.30 }, "key": "Digit3", "press": "tap" },
        { "id": "party-4", "at": { "from": "right", "dx": -0.07, "dy": -0.40 }, "key": "Digit4", "press": "tap" },
        { "id": "map", "at": { "from": "top-left", "dx": 0.08, "dy": 0.08 }, "key": "KeyM", "press": "tap" }
      ]
    },
    "tall": {
      "stick": [
        { "id": "move", "at": { "from": "bottom-left", "dx": 0.25, "dy": -0.30 }, "size": 0.14,
          "keys": { "up": "KeyW", "left": "KeyA", "down": "KeyS", "right": "KeyD" } }
      ],
      "look": [
        { "id": "camera", "at": { "from": "right", "dx": -0.35, "dy": -0.10 }, "w": 0.70, "h": 0.50,
          "by": "always", "key": "MouseRight", "speed": 1.0, "deadzone": 0.05 }
      ],
      "button": [
        { "id": "attack", "at": { "from": "bottom-right", "dx": -0.20, "dy": -0.26 }, "key": "MouseLeft", "press": "hold" },
        { "id": "sprint", "at": { "from": "bottom-right", "dx": -0.10, "dy": -0.40 }, "key": "ShiftLeft", "press": "hold" },
        { "id": "jump", "at": { "from": "bottom-right", "dx": -0.32, "dy": -0.16 }, "key": "Space", "press": "hold" },
        { "id": "skill", "at": { "from": "bottom-right", "dx": -0.34, "dy": -0.34 }, "key": "KeyE", "press": "tap" },
        { "id": "burst", "at": { "from": "bottom-right", "dx": -0.44, "dy": -0.26 }, "key": "KeyQ", "press": "tap" },
        { "id": "interact", "at": { "from": "bottom-right", "dx": -0.20, "dy": -0.42 }, "key": "KeyF", "press": "tap" }
      ]
    }
  }
}`;
