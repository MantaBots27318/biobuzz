# Piece 18: look at the HIVE after the garden; shoot near, or cross under the HIVE and shoot far

Branch `shooting-test`, 2026-12-03 (rewritten the same day after the user moved the check). Pieces 15 to 17 are built
and waiting for robot tests (uncommitted work in the folder: keep it and build on it).

## Goal

In "A. Auto: audience start", after the garden the robot comes back to the audience-side shoot spot as now, stops the
intake, then looks at our HIVE with the Limelight for up to 2 s. If our near cell is confirmed UP and still, it fires
shot 3 there and parks as now. Otherwise (moving, down, not seen, or no Limelight) it drives straight across, under the
HIVE (it is a bridge), to the far-side shoot spot, fires shot 3 there, and parks at the same park.

## In scope

1. **The check** (after `stopIntake()` at the audience spot, before shot 3; settings `public static` in
   `AudienceStartAuto`):
   - `CHECK_MS` = 2000. Near cell = our HIVE's cell on this side: red `Hives.Cluster.RED_AUDIENCE`, blue
     `Hives.Cluster.BLUE_FAR` (the blue audience start is on the far wall). Our HIVE's clusters = both of that colour.
   - **Stay** = `hives.isCellUp(near)` (up and still). Decide "stay" as soon as it is true.
   - **Cross early** = any cluster of our HIVE `MOVING` continuously for `TIP_CONFIRM_MS` = 250 (any other state resets
     the timer).
   - At `CHECK_MS` with neither → **cross**. Limelight not connected (`vision.isConnected()` false) when the check
     starts → cross at once. A disconnect during the check → states go NOT_SEEN → cross at `CHECK_MS`. Never throw.
   - Driver Hub and log: "checking the HIVE", then "HIVE up: shoot here" / "HIVE moving: cross" / "not sure: cross" /
     "no camera: cross". Log column `check`.
2. **Stay branch:** shot 3, then the park as now (curve through the park control point, retries).
3. **Cross branch:** straight line audience spot → far-side spot (`FieldPositions.shootSpotFarStartSide`, red
   (59.25, 124.25, 270), blue (84.75, 19.75, 90)), heading 90 → −90 for red **through 180 deg** (front swings toward
   the red wall; blue the same relative turn), forced with the existing `turnThenHold` (delta +PI for red; check the
   sign for "through 180": 90 + 90 = 180, so +PI), over the whole line; then shot 3; then park with straight
   `steps.parkLeg(park)` legs (the audience park curve's control point is on the audience side).
4. Everything stays in the scoring part (`PARK_START_BY_S` cuts it; the before-park hook still stops the intake and
   stows the servo). The decision is made with a `ConditionalCommand` after the check command ends (a flag set by it).
5. Remove what this replaces: nothing was built yet for the old "watch after shot 2" version; make sure no garden →
   far curve is added.
6. Docs: CLAUDE.md 8b line for the audience start.

## Out of scope

Changing anything before the return to the audience spot; the far-start Auto; the catapult and intake.

## Decisions (user, 2026-12-03; PLAN.md "Piece 18")

Check after the garden at the audience spot, up to 2 s; UP and still → shoot here, park; anything else → cross under
the HIVE (straight), shoot at (59.25, 124.25), park; turn through 180 deg; no camera → cross at once.

## Facts the builder needs

- `Hives.Cluster { BLUE_FAR, BLUE_AUDIENCE, RED_FAR, RED_AUDIENCE }` with `.hive`; `CellState { UP, DOWN, MOVING,
  NOT_SEEN }`; `getState(cluster)`, `isCellUp(cluster)`. `Vision.isConnected()`.
- Commands only; the check is a command whose `isFinished` (or a `WaitUntilCommand` supplier, evaluated every loop)
  updates the MOVING timer. `ElapsedTime` for timers.
- `turnThenHold(from, delta, fraction)` in `AudienceStartAuto` already forces turn direction.
- Java 8; settings non-final with `@Configurable`.

## How the user tests it

1. Run the audience start, red, loaded. Shots 1 and 2, garden, back to the audience spot as before.
2. **Cell up and still:** "HIVE up: shoot here" within a moment, shot 3 there, park at y = 98.
3. **Tip the HIVE by hand as it arrives:** "HIVE moving: cross" within about a quarter second, it drives under the
   HIVE turning through "facing the red wall", fires from (59.25, 124.25), parks.
4. **Cover the camera:** "not sure: cross" after 2 s. **Unplug the Limelight before START:** "no camera: cross" at
   once. The run always finishes.
5. Everything before 26 s; pull `audiencestart-*.csv` (column `check`).

## Self-check before showing the user

- [x] Compiles with no new warnings; button-name check passes.
- [x] No path from a missing or disconnected Limelight throws or blocks; the check always ends within `CHECK_MS`.
- [x] Intake stopped and servo stowed before shot 3 in both branches and before the park.
- [x] Turn through 180 deg forced; red and blue checked.
- [x] Docs updated. Say clearly: compiled, not tested on the robot.
