# Piece 17: the audience start's full route, and tags in both Autos

Branch `shooting-test`, 2026-12-03. Pieces 15 and 16 are built, waiting for robot tests (uncommitted work in the
folder: keep it and build on it).

## Goal

"A. Auto: audience start" scores three times. It starts with 2 balls in the armed catapult and 2 waiting in the
intake. It drives to the shoot spot and fires; arms, then runs the intake 2 s to feed the 2 waiting balls, and fires
again; arms and starts the intake while it curves to the garden (the corner of the red and audience walls for red),
stops there 1 s with the intake running, drives back to the shoot spot with the intake still running, fires the third
time, then parks. Both Autos also get the AprilTag position fix that A. TeleOp already uses.

## In scope

1. **Positions** in `field/FieldPositions.java` (named by situation, both colours in every comment, blue values
   stored; red → blue is (x, y, h) → (144 − x, 144 − y, h + 180)):
   - Garden (audience start): red (9.08, 9.32, −90) → blue (134.92, 134.68, 90).
   - Garden curve control point: red (4.14, 33.81) → blue (139.86, 110.19).
   - The shoot spot (audience-start side, red (59.75, 30, 90)) and the audience park (red (12.25, 98, 180)) and its
     curve control point (red (16, 30)) already exist: reuse them.
2. **`AudienceStartAuto` sequence** (inside the scoring part, so `PARK_START_BY_S` still cuts it; every path with a
   timeout; settings `public static` in the Auto or `AutoSteps`):
   1. line start → shoot spot (as now);
   2. **shot 1** (the existing shot step: armed → shoot → wait for the shot + `AFTER_SHOT_MS`);
   3. **feed for shot 2:** `arm()`, wait until armed (limit `ARM_WAIT_MS`), **then** `intake.collect()` for
      `FEED_INTAKE_MS` (2000), `intake.stop()`, **shot 2** (same shot step; if still not armed it skips as today);
   4. **to the garden:** `arm()` and, in parallel with the drive, start the intake as soon as the catapult is armed
      (it must be armed before the intake runs, and both before the balls). Curve shoot spot → garden through the
      garden control point with a **constant heading −90 deg (red)**. Pick the turn direction from 90 to −90 so it
      does not depend on chance (see Facts); report which way you chose.
   5. **at the garden:** stop, intake running, wait `GARDEN_INTAKE_MS` (1000);
   6. **back:** line garden → shoot spot, heading from −90 to 90 **through 0 deg** (red: the front swings away from
      the red wall; blue turned the same way relative to its walls), intake still running;
   7. stop the intake, **shot 3**;
   8. park as now (curve through the park control point to the audience park, retries).
   If the clock cuts the scoring part, the intake must be stopped before parking (do it in the "before park" hook).
3. **Intake in the Auto:** create `Intake` (it needs `BatteryVoltage`, like in `Robot`). Collect power stays
   `Intake.COLLECT_POWER` (0.5).
4. **AprilTag position fix in both Autos:** `AudienceStartAuto` creates `Vision`, `Hives`, `TagLocalizer` (as
   `FarStartAuto` does), starts the Limelight at START and stops it in `end()`, and sets the pose and heading as known
   at START. New setting `USE_TAG_POSITION_FIX` = true in both Autos (FarStartAuto's goes from false to true). It only
   shifts x and y in software (`Drivetrain.shiftPosition`), never writes the Pinpoint, never changes the heading.
5. **Log** `audiencestart-*.csv`: add intake state (collect / off), shot number, and the tag fix columns
   FarStartAuto already logs (loc_x, loc_y, loc_error_in, loc_status).
6. Docs: CLAUDE.md section 8 / 8b (the audience start's route, tags on in Autos, the old "position correction stays
   off" notes), docs/AUTO-HANDOVER.md where it says the tag fix is off in the Auto.

## Out of scope

- Any HIVE check before a shot. Changing the catapult, intake power, or the far start's route.
- Measuring positions (the user tunes them in Panels; we copy good values).

## Decisions (user, 2026-12-03; PLAN.md "Piece 17")

2 + 2 balls; arm before feeding; feed 2000 ms; garden stop 1000 ms with intake; intake runs until the shoot spot; turn
back through 0 deg; all shots right away; tag fix on in both Autos.

## Facts the builder needs

- Pedro 3.0.1 heading interpolations: check `com.pedropathing.paths` in the core-3.0.1 jar
  (`~/.gradle/caches/modules-2/files-2.1/com.pedropathing/core/3.0.1/`) for `.constant(...)`, `.linear(...)`,
  `.tangent()`, and anything piecewise. A 180 deg turn is ambiguous with "shortest turn": to force "through 0 deg"
  use a heading path that goes through 0 (e.g. piecewise, or two linear pieces, or a linear interpolation that
  takes the long way if the API allows); compile to check. Same care for the 90 → −90 turn at the start of the garden
  curve.
- `Paths.curve(a, control, b)` for one control point. Pose heading of a control point is ignored.
- SolversLib commands only (`ParallelCommandGroup`, `ParallelRaceGroup`, `WaitUntilCommand`, `DeferredCommand`,
  `InstantCommand`, `WaitCommand`); never a blocking loop. Commands that use the intake pass it as a requirement.
- The scheduler does not run in INIT: `BulkCache.clear()` + `shooting.periodic()` in `initialize_loop()` (already
  there). `Intake` registers itself when created.
- `TagLocalizer` in FarStartAuto: unregistered when `USE_TAG_POSITION_FIX` is false; follow the same pattern.
- Garden end is tight: front edge about 0.6 in. off the audience wall, side about 1 in. off the red wall (red). Do not
  change it; the user knows (the brief's test list says to watch it).
- Java 8; no `hardwareMap.get` in OpModes; PlayStation names.

## How the user tests it (red, 2 balls in the catapult, 2 in the intake)

1. Full install. INIT "A. Auto: audience start", red: Catapult ARMED, the INIT line shows the alliance.
2. START: drives to the shoot spot, fires 2; arms, the intake runs about 2 s, fires 2 more.
3. It curves to the garden facing the audience wall with the intake running and the catapult armed, stops about 1 s,
   picks up balls. Watch the walls at the garden corner.
4. Drives back turning through "facing the blue wall", fires, then parks at y = 98 without touching the FLOWER on the
   red wall. All before 26 s.
5. The Driver Hub "Tags" line shows corrections during the run; with `USE_TAG_POSITION_FIX` false in Panels it does
   not.
6. "A. Auto: far start" still works, now with the tag fix on.
7. Pull the logs (`audiencestart-*.csv`, `farstart-*.csv`).

## Self-check before showing the user

- [x] Compiles with no new warnings; button-name check passes.
- [x] New positions only in `FieldPositions`, red and blue checked by hand.
- [x] The intake never runs before the catapult is armed (feed and garden); the intake is stopped before each shot
      and before parking, even when the clock cuts the route.
- [x] Turn directions forced as decided; report how.
- [x] Tag fix on in both Autos, switchable in Panels; the Limelight starts and stops.
- [ ] Docs updated; nothing out of scope added. Say clearly: compiled, not tested on the robot.
