# Piece 12: FLOWER intake servo

Branch `feat/flower-intake`, from `master` (2026-11-28). Piece 11 is saved as a WIP commit on `feat/shot-safety`.

## Goal

The `flowerIntake` servo has two positions: stowed (put away) and FLOWER (taking balls out of a FLOWER). In TeleOp,
each press of Square on gamepad 2 moves it to the other position. It goes to stowed during INIT. The Auto can call
`stow()` and `toFlower()` (used at the FLOWER in piece 10). Both positions are settings, placeholders until tuned on
the robot.

## In scope

1. `HardwareNames.FLOWER_INTAKE = "flowerIntake"` (a servo), and a row in the README "Wiring" table.
2. `subsystems/FlowerIntake.java` (`@Configurable`): `STOWED_POS` 0.52 and `FLOWER_POS` 0.39 (tuned on the robot 2026-11-28; started both at 0.5, since a far value could swing the servo hard and break something);
   `stow()`, `toFlower()`, `cycle()`, `position()`, `status()`. A value changed in Panels is applied at once.
   **Optional device**: without `flowerIntake` in the configuration everything still starts and the telemetry says
   "servo not configured".
3. In `Robot` (field `flower`, registered). Stowed in `initialize()` of A. TeleOp, A. Auto: far start and the Old Auto.
4. `MainTeleOp`: press Square (gamepad 2) = `cycle()`, on press. Telemetry line "Flower intake: STOWED / FLOWER".
5. Docs: README controls and wiring tables, CLAUDE.md file map and INIT rule, PLAN.md decision.

## Not in scope

- Using it in the far-start Auto's FLOWER stop (piece 10, branch `feat/auto1-flower`).
- Tuning the two positions (on the robot, with Panels).

## Decisions (user, 2026-11-28)

- Two positions only, stowed and FLOWER; one press = the next position; acts on press.
- Servos move to their start position during INIT ("that's the point of INIT").
- The intake motor is not part of this. Intake buttons stay hold-to-run: hold Cross forward, hold Circle backward,
  let go to stop (that is what the user calls a "toggle").
- Set aside the same day: the slow intake speed, and the servo twitching between two positions near 0.5.

## How the user tests it (robot with the `flowerIntake` servo in the config)

1. Full install. INIT "A. TeleOp": the servo goes to stowed.
2. START, press Square on gamepad 2: FLOWER position. Press again: stowed. The Driver Hub line follows.
3. In Panels, `FlowerIntake`: tune `STOWED_POS` and `FLOWER_POS` (press Square to see each). Write down the good
   values so they get copied into the code (Panels values are lost on the next deploy).
4. INIT "A. Auto: far start": the servo goes to stowed.
5. Remove `flowerIntake` from the config: the TeleOp still starts and shows "servo not configured".

## Self-check

- [x] Compiles (`./gradlew :TeamCode:assembleDebug`), button-name check passes.
- [x] No `hardwareMap` in an OpMode, name only in `HardwareNames`, settings `public static` non-final, `@Configurable`.
- [x] Command passes the subsystem as its requirement; Java 8 only.
- [x] README controls and wiring tables updated.
