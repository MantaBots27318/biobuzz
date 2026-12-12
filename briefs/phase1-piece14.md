# Piece 14: the catapult in A. TeleOp

Branch `shooting-test` (it has pieces 11, 12, 13 from master and the teammate's catapult). 2026-12-01.

## Goal

The teammate's catapult (`subsystems/Shooting.java`) becomes part of the robot. In A. TeleOp it homes during INIT and
holds the arm at rest. Pressing R1 on gamepad 2 fires it, but only when the wall safety says OK (or the bypass, hold
L1, is held) and the catapult is ready (homed and holding at rest). Otherwise the shot is refused with a rumble and a
line on the Driver Hub saying why. This replaces the "SHOT (placeholder)" line.

## In scope

1. `Robot`: a `shooting` field (`new Shooting(hardwareMap)`), registered with the scheduler. Required: a missing
   motor or switch in the configuration stops the OpMode at INIT with the SDK's normal error.
2. A. TeleOp INIT: start homing in `initialize()` and keep the catapult running in `initialize_loop()` so it can find
   the switches and hold (see "Facts": the scheduler does not run during INIT). Driving and the intake stay still.
3. A. TeleOp START (`preRun()`): if the catapult is still not homed (switches not found within `HOME_TIMEOUT_MS`),
   try `home()` once more.
4. R1 (gamepad 2), on press: 
   - catapult not ready (not homed, homing, shooting or coming back) → refused, short rumble on both gamepads,
     Driver Hub "CATAPULT NOT READY: <state>" for 1 s;
   - else wall safety as today (bypass held or safe → `shoot()`; too close → short rumble; position unknown → long
     rumble).
5. Driver Hub: a "Catapult" line (holding / homing / shooting / returning / OFF, and "NOT HOMED: check the rest
   switches" when homing gave up). The old "SHOT (placeholder)" line becomes "SHOT" when a shot really starts.
6. One small method in `Shooting` if needed: `isReady()` (= homed and holding). Nothing else in the teammate's
   catapult logic changes.
7. Docs: README controls table (R1 and L1 no longer placeholders, R1 now fires the catapult) and wiring table
   (`shooterLeft`, `shooterRight`, `restSwitchLeft`, `restSwitchRight` if missing); CLAUDE.md file map
   (`Shooting.java`, `ShootingPidTuner.java`), section 5 INIT rule (the catapult may home and hold in INIT), section 9
   list of required devices.

8. Added 2026-12-01 (user): Cross (gamepad 2) also calls `home()` on press (skipped while shooting); new values
   `HOME_POWER` 0.85, `SHOOT_TIME_MS` 180, `RETURN_MAX_POWER` 0, intake `COLLECT_POWER` 0.5.

## Out of scope

- The Autos. The far-start Auto keeps its placeholder shot; the teammate's new Auto will call `robot.shooting`.
  (`MainAuto` uses `Robot`, so it will also need the catapult in the configuration; it does not home or shoot.)
- Shot force by distance (BACKLOG, Later). Requiring the HIVE cell to be up before a shot.
- Changing the catapult's PID, powers or timing (the teammate's, tuned 2026-12-01).
- An emergency-stop button for the catapult.

## Decisions (user, 2026-12-01; see PLAN.md "Piece 14")

- Homing at INIT (the team checked the rule); the catapult only. Driving and other motors still do not move in INIT.
- Shot rule: wall safety only (plus "catapult ready"). The HIVE cell is the operator's call.
- Gamepad 2: R1 = shoot, hold L1 = bypass. Final.
- The catapult is required in the configuration.
- Values: `POWER` 1, `SHOOT_TIME_MS` 140, `HOME_POWER` 0.55 (copied from Panels 2026-12-01).

## Facts the builder needs

- **SolversLib 0.3.6 `CommandOpMode` does not run the scheduler during INIT** (checked in the library's bytecode
  2026-12-01: `initialize()`, then only `initialize_loop()` until START). So `Shooting.periodic()` must be called by
  hand in `initialize_loop()`. Only during INIT: after START the scheduler calls it (calling it as well would run it
  twice).
- **Bulk reads are MANUAL** (`Robot` sets them; the scheduler clears the cache at the end of each `run()`). In INIT
  nobody clears it, so the encoder and switch readings would freeze: clear the hubs' bulk cache each INIT loop (for
  example a `Robot` method that clears every `LynxModule` cache, then runs the catapult).
- `Shooting.home()`: if a switch is already pressed it zeroes at once (no movement); else it drives down at
  `HOME_POWER` and gives up (motors off) after `HOME_TIMEOUT_MS` (4 s). `shoot()` is ignored until homed.
- Names in `HardwareNames`: `SHOOTER_LEFT`, `SHOOTER_RIGHT`, `REST_SWITCH_LEFT`, `REST_SWITCH_RIGHT`; all in
  `res/xml/biobuzz_robot.xml` on this branch.
- `MainTeleOp`: `shoot()`, `SHOOT_BUTTON`, `BYPASS_BUTTON`, `rumbleBoth()`, `SHOT_SHOWN_MS`, the "SHOT (placeholder)"
  telemetry line.
- Java 8, PlayStation button names, settings `public static` with `@Configurable`.

## Rework 2026-12-01 (after the first robot test)

The user, after testing: "get rid of the 4000 timeout, and get rid of the hold, we dont need it. What we need is we shoot, the catapult goes to normal no motor power, and then pressing X arms."
- `Shooting` is now three states: OFF (motors at 0), ARMING (drives down at `ARM_POWER` 0.85 until a rest switch is pressed, no timeout), SHOOTING (`POWER` for `SHOOT_TIME_MS`, then OFF). No PID, no hold, no return.
- `arm()` replaces `home()`; `isArmed()` = motors off and a rest switch pressed now. `shoot()` only when armed.
- A. TeleOp: INIT arms; Cross (gamepad 2) arms on press (and holds the intake); R1 refused unless armed.
- Pressing Cross did not bring the catapult down in the last test (cause unknown, no log). A. TeleOp now writes `teleop-*.csv` (every loop, every button held and pressed on both gamepads, the catapult, the shot safety, the pose).
- "Shooting PID Tuner" is now "Shooting Bench": Cross = arm, Circle = shoot, Triangle = motors off.

## How the user tests it (robot with the catapult, config "biobuzz_robot" active)

1. Full install (`Cmd+Shift+B`).
2. Arm up or off the switches. INIT "A. TeleOp": the arm drives down, then stops (motors off) and the Catapult line says ARMED. The robot does not drive. The Log line says "writing teleop-...csv".
3. START, back at least 12 in. from every wall, press R1 (gamepad 2): the catapult fires and the motors go off; the Driver Hub shows "SHOT".
4. Press R1 again: refused, short rumble, "CATAPULT NOT ARMED: press Cross" (the line shows "NOT ARMED: press Cross").
5. Press Cross (gamepad 2): the arm drives down to the switches, then the motors go off; the line says ARMED. R1 fires again.
6. Back 8 in. from a wall: R1 refused (short rumble). Hold L1 (gamepad 2) and press R1: it fires.
7. Camera covered, no Auto before, nothing chosen: R1 gives a long rumble (position unknown); with L1 held it fires.
8. Remove `restSwitchLeft` from the config: A. TeleOp refuses to start with an error naming it. Put it back.
9. Driving, go shoot, FLOWER and intake still work; loop time about the same as before.
10. With the computer on the robot Wi-Fi: `adb pull /sdcard/FIRST/biobuzz` and check a `teleop-*.csv` is there (open it: every Cross and R1 press is a row).

## Self-check before showing the user

- [x] Compiles (`./gradlew :TeamCode:assembleDebug`) with no new warnings; button-name check passes.
- [x] No `hardwareMap` in an OpMode; names only in `HardwareNames`; Java 8 only.
- [x] The catapult's `periodic()` runs exactly once per loop, in INIT and after START.
- [x] The bulk cache is cleared each INIT loop.
- [x] Every refusal path rumbles and shows a reason; `shoot()` is never called when not ready.
- [x] README and CLAUDE.md updated; nothing from the Autos or later pieces added.
- [ ] Say clearly: compiled, not tested on the robot.
