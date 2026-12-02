//! Built-in profiles, as starting points in the editor (the "Genshin
//! Impact" button; the editor's page carries the same file in
//! src/features/game/presets.ts).
//!
//! A preset is a Glass Nebula controls file ([`layout::GLASS_FORMAT`]) — what
//! Import reads, without the computer's own part. It is a beginning, not the
//! truth: a game's buttons move between versions, devices and languages, and
//! an online game may not allow a keyboard and mouse at all. The editor says
//! so again before controls are saved ([`layout::Layout::warned`]), and
//! [`NOTE`] carries the same notice for whoever reads the file.
//!
//! Esc is nobody's control: the engine keeps it — it gives the mouse back
//! (engine.rs, `input`), which is how a game's own menu is reached.

/// The notice a preset carries with it, wherever it is shown.
pub const NOTE: &str = "A starting point, not a promise: the game's buttons move between versions and devices, and an online game may not allow a keyboard and mouse. Your account could be banned.";

/// Genshin Impact, for a wide window and a tall one: WASD walk, the mouse on
/// the right for the camera (taken with the right button, given back with
/// Esc), the left button attacks, left Shift sprints, Space jumps, E and Q
/// are the skill and the burst, F interacts, 1–4 change characters, M opens
/// the map. Ctrl + 5 is the panic combination: everything let go, controls
/// off — what losing the window's keyboard does by itself.
pub const GENSHIN: &str = r#"{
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
}"#;

#[cfg(test)]
mod tests {
    use super::super::engine::Input;
    use super::super::layout::{Control, Layout, LookBy, MAX_CONTROLS};
    use super::*;

    /// Every key name a preset uses, one the table knows and a control may have.
    fn named(name: &str) -> Input {
        let i = Input::named(name).unwrap_or_else(|| panic!("no such input: {name}"));
        assert!(i.bindable() && i.here(), "{name} is not a control's");
        i
    }

    #[test]
    fn the_genshin_preset_reads_and_keeps_its_shape() {
        let l = Layout::parse(GENSHIN).expect("the preset reads");
        assert_eq!(l.pkg, "com.miHoYo.GenshinImpact");
        assert_eq!(l.name, "Genshin Impact");
        assert_eq!(l.reference, Some((1600, 900)));
        let panic = l.panic.expect("a panic combination");
        assert_eq!(panic.keys, [named("ControlRight"), named("Digit5")]);
        assert!(panic.release_held);
        let wide = l.wide.expect("a wide set");
        let tall = l.tall.expect("a tall set");
        assert!(wide.len() <= MAX_CONTROLS && tall.len() <= MAX_CONTROLS);
        assert!(matches!(wide[0], Control::Stick { .. }));
        // The camera: the right button takes the mouse and gives it back with Esc.
        assert!(wide.iter().any(|c| matches!(c, Control::Look { by: LookBy::Always, key: Some(k), .. } if *k == named("MouseRight"))));
        // Every key of the wide set is one of the ask's: WASD, the mouse, Shift, Space, E, Q, F, 1–4, M.
        let mut keys: Vec<&str> = wide.iter().flat_map(|c| c.inputs()).map(|i| i.name()).collect();
        keys.sort_unstable();
        keys.dedup();
        for name in ["KeyA", "KeyD", "KeyE", "KeyF", "KeyM", "KeyQ", "KeyS", "KeyW", "Digit1", "Digit2", "Digit3", "Digit4", "MouseLeft", "MouseRight", "ShiftLeft", "Space"] {
            assert!(keys.contains(&name), "{name} missing from the wide set");
        }
        // WASD on the stick, in its keys.
        assert!(wide.iter().any(|c| matches!(c, Control::Stick { up: Some(_), left: Some(_), down: Some(_), right: Some(_), .. })));
        // Export strips the local part and reads back the same.
        let back = Layout::from_value(&l.to_value(false)).unwrap();
        assert_eq!(back.wide, l.wide);
        assert_eq!(back.tall, l.tall);
        assert!(!back.on && !back.warned);
    }
}
