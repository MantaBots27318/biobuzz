# Piece 15: the real catapult shot in the far-start Auto

Branch `shooting-test` (after the teammate's push `5bb5691`, 2026-12-03). Piece 14 is built, waiting for its robot test.

## Goal

"A. Auto: far start" really shoots. The robot starts with 3 balls in the armed catapult; one shot launches all three.
The catapult arms during INIT (as in A. TeleOp). At the shoot spot, once the camera has seen our HIVE cell up, the Auto
fires the catapult instead of waiting 1.5 s. If the catapult is not armed then, it tries to arm for a short time and
shoots only if that worked; otherwise it parks without shooting. The start, the shoot spot and the park can be tweaked
live in Panels. A small fix in the catapult code comes first: a catapult already resting on its switch must count as
armed.

## In scope

1. **Fix in `Shooting.arm()`:** when a rest switch is already pressed, go to ARMED (zero there, push down at
   `ARM_POWER`, exactly like the end of ARMING) instead of OFF. Nothing else in the teammate's catapult logic changes.
2. **Catapult in `FarStartAuto`:** create `Shooting`, arm it in `initialize()`, keep it running in
   `initialize_loop()` (the scheduler does not run in INIT: clear the bulk cache, then `periodic()`, as
   `Robot.catapultInitLoop()` does). A "Catapult" line in INIT and after START (ARMED / arming / shooting / NOT ARMED).
   At START (`preRun`): arm again if neither armed nor arming.
3. **The shot step** replaces the 1.5 s placeholder `shoot()`:
   - armed → `shoot()`, then wait until the shot is over (state no longer SHOOTING) plus `AFTER_SHOT_MS`
     (setting, e.g. 300 ms, so the robot does not drive off while the balls leave);
   - not armed → `arm()`, wait until armed or `ARM_WAIT_MS` (setting, 1000), then shoot if armed, else skip
     ("no shot: catapult not armed" on the Driver Hub and in the log).
   - It stays inside the "scoring" part, so the `PARK_START_BY_S` clock still cuts it, and it still runs only after
     the cell was seen up (`firstWait::succeeded`). The camera-off test mode (wait, then shoot) also uses it.
   - No re-arm after the shot (A. TeleOp arms at its INIT).
4. **Positions in Panels:** `START_X_IN`, `START_Y_IN`, `START_HEADING_DEG` become `public static` settings (now the
   private `START` array, values 82.125, 7.75, 90, blue side). `SHOOT_DISTANCE_IN`, `PARK_EDGE_GAP_IN`,
   `PARK_SIDE_GAP_IN`, `ZONE_FAR_EDGE_Y_IN` are already settings. All are read in `preRun()`, so a change in Panels
   applies at the next START.
5. **Log:** add columns to `farstart-*.csv`: catapult state, armed, switch left, switch right, catapult power, shot
   result (shot / skipped and why).
6. Remove the old `SHOOT_TIME_MS` placeholder setting and its comments ("Shooting is a placeholder").
7. Docs: CLAUDE.md section 8b line on the far-start Auto (real shot, arms at INIT), section 5 note if needed; README
   if it describes the Auto; `docs/AUTO-HANDOVER.md` where it says the shot is a placeholder.

## Out of scope

- The wall safety in the Autos (decided piece 11: none; the shoot spot keeps the back edge 12 in. off the wall).
- The FLOWER pickup and a second shot (piece 10, paused). The teammate's own new Auto.
- Retuning speeds, the park, or the catapult's power and timing. Moving the start or shoot spot in the code (the
  user tweaks them in Panels first, then we copy the values).
- The catapult's holding power while armed (BACKLOG, 2026-12-03).

## Decisions (user, 2026-12-03; see PLAN.md "Piece 15")

- 3 balls, one shot. Arm at INIT, again at START. Not armed at shot time: try to arm briefly, shoot only if armed,
  else park. Start, shoot spot and park editable in Panels.
- Kept from earlier: never shoot without having seen the cell up; park by `PARK_START_BY_S` (26 s), stop by 29.5 s.

## Facts the builder needs

- `opmodes/auto/FarStartAuto.java` builds only the subsystems it needs (no `Robot`), with `setBulkReading(...,
  MANUAL)`. An OpMode must not call `hardwareMap.get` or `getAll`: put the "clear every hub's bulk cache" helper in
  the `robot/` package (e.g. a small static method used by both `Robot.catapultInitLoop()` and the Auto), passing it
  the `hardwareMap` as the subsystems' constructors already get it.
- SolversLib 0.3.6 `CommandOpMode`: only `initialize_loop()` runs during INIT, the scheduler does not. After START
  the scheduler calls `Shooting.periodic()` (it registers itself when created): never call it by hand after START.
- `Shooting` (teammate's, after `5bb5691`): states OFF, ARMING, ARMED, SHOOTING; `arm()`, `shoot()` (only when
  ARMED), `forceShoot()` (bypass only, do not use in the Auto), `isArmed()`, `isArming()`, `isShooting()`,
  `stateName()`, `leftSwitchPressed()`, `rightSwitchPressed()`, `power()`. `POWER` 1, `SHOOT_TIME_MS` 180,
  `ARM_POWER` 0.75.
- Waiting is done with commands (`WaitUntilCommand`, `ParallelRaceGroup` with a `WaitCommand` for the limit,
  `ConditionalCommand`, `DeferredCommand`), never a blocking loop.
- Java 8; settings `public static` non-final on the `@Configurable` class; PlayStation names.

## How the user tests it (on the field, catapult loaded with 3 balls)

1. Full install. INIT "A. Auto: far start", choose the alliance: the Catapult line says ARMED (arm on its switch).
2. In Panels, `FarStartAuto`: set the start to where the robot really is, if it is not (x, y, heading, blue side).
3. START with our HIVE cell up (or tip it by hand): the robot drives to the shoot spot, waits for the cell, fires all
   3 balls, waits a moment, then parks before 30 s. Watch whether the balls go in; adjust `SHOOT_DISTANCE_IN` or the
   start in Panels and run again. Write down the good values.
4. Cell never up (covered or not tipped): no shot, it parks by 26 s.
5. Arm lifted off the switch by hand before START (or switch unplugged): at START it arms; if it cannot, the Driver
   Hub says "no shot: catapult not armed" and it parks.
6. Red side once: same behaviour, rotated.
7. Pull the logs (`adb pull /sdcard/FIRST/biobuzz`, computer on the robot Wi-Fi) and tell me: I read `farstart-*.csv`.
8. A. TeleOp: with the arm resting on its switch at INIT, the Catapult line now says ARMED and R1 fires without the
   bypass.

## Self-check before showing the user

- [x] Compiles (`./gradlew :TeamCode:assembleDebug`) with no new warnings; button-name check passes.
- [x] No `hardwareMap.get`/`getAll` in an OpMode; Java 8; settings non-final with `@Configurable`.
- [x] The catapult's `periodic()` runs once per loop in INIT and after START, never twice.
- [x] The shot step can never call `shoot()` unarmed and never `forceShoot()`; the park clock still cuts it.
- [x] The Auto still never shoots without the cell seen up.
- [x] Docs updated; nothing from piece 10 or the teammate's Auto added.
- [ ] Say clearly: compiled, not tested on the robot.
