# Piece 16: "A. Auto: audience start" and the positions file

Branch `shooting-test` (after the teammate's `3cd357a`, 2026-12-03). Pieces 14 and 15 are built, waiting for their
robot tests (uncommitted piece 15 work is in the folder: keep it).

## Goal

The teammate's `AutoPath` becomes "A. Auto: audience start" (the close start): choose the alliance at INIT, arm the
catapult at INIT, drive from the start to the shoot spot, fire the 3 balls right away, then park in the LOADING ZONE.
Every position the robot uses (both starts, the shoot spots, the park, the curve's control point) moves into one
positions file, written once for the blue side and turned for red, and editable in Panels. The far-start Auto and
A. TeleOp's go shoot read their positions from that file too, so a shoot spot is the same everywhere.

## In scope

1. **Positions file** `field/FieldPositions.java` (new package `org.firstinspires.ftc.teamcode.field`),
   `@Configurable`, blue-side coordinates (inches, degrees), `public static` non-final settings, one comment per
   position saying where it is on the field and how it was found. Methods return a `Pose` for an `Alliance`
   (using `alliance.poses()`), e.g. `farStart(alliance)`, `audienceStart(alliance)`, `shootSpot(alliance,
   boolean audienceHalf)`, `park(alliance)`, `audienceParkControl(alliance)`. Contents:
   - **Far start**: (82.125, 7.75, 90), moved from `FarStartAuto.START_*` (those settings go away).
   - **Audience start** (close start): the teammate's red (56, 8, 90) turned to blue = (88, 136, 270).
   - **Shoot spots** (= go shoot): x = `TagMap.PIVOT_X_IN` (84.75, in line with our HIVE); back edge
     `SHOOT_BACK_GAP_IN` (12, moved from `MainTeleOp.GO_SHOOT_BACK_GAP_IN`) off the wall, so the tracked point is
     12 + `ShotSafety.BACK_EDGE_BEHIND_TRACKED_IN` (7.75) = 19.75 in. from it. Audience half (84.75, 19.75, 90),
     far half (84.75, 124.25, 270). Computed from those settings, not typed twice.
   - **Park** (LOADING ZONE): computed as `FarStartAuto` does today from `PARK_EDGE_GAP_IN`, `ROBOT_HALF_LENGTH_IN`,
     `ZONE_FAR_EDGE_Y_IN`, `PARK_SIDE_GAP_IN`, `ROBOT_HALF_WIDTH_IN` (move those settings into the file), heading 0
     (blue). Blue (131.75, 32.125, 0).
   - **Audience-start park curve control point**: the teammate's red (20.9155, 49.0773) turned to blue
     (123.0845, 94.9227). It keeps the path clear of the HIVE.
2. **`opmodes/auto/AudienceStartAuto.java`** replaces `AutoPath.java` (delete that file; git keeps it).
   `@Autonomous(name = "A. Auto: audience start", group = "Match", preselectTeleOp = "A. TeleOp")`, a
   `CommandOpMode` built like `FarStartAuto` (same rules: `withPanels`, `reset()`, bulk reads, `AllianceChoice`
   at INIT with its warning, `BulkCache` + catapult `periodic()` in INIT, arm at INIT and again at START,
   `MatchState.save` every loop, CSV log `audiencestart-*.csv`, speed limit restored in `end()`, every path with a
   timeout). Sequence from START:
   1. line from the audience start to the shoot spot of that half (start heading to the spot heading, linear);
   2. the shot step as in `FarStartAuto` (armed → shoot, wait for the shot plus `AFTER_SHOT_MS`; not armed → arm,
      wait up to `ARM_WAIT_MS`, shoot if armed, else skip). **No HIVE check** (user: fire right away);
   3. park: curve from where the robot is to the park, through the control point, heading linear from the spot's
      heading to the park's (`Paths.curve(a, control, b).linear(a, b)`), with `PARK_SPEED_IN_PER_S` and the park
      clock (`PARK_START_BY_S`, `AUTO_END_S`) as in `FarStartAuto`, and the same retry legs (straight line) if it
      stopped short.
   No camera in this Auto (nothing needs it); the Limelight stays off.
   To avoid copying, shared pieces (the shot step, the park legs, the catapult line) may move into a small helper in
   `opmodes/auto/` used by both Autos; keep `FarStartAuto`'s behaviour identical.
3. **`FarStartAuto`**: read its start, shoot spot and park from `FieldPositions`. Its shoot spot becomes the go-shoot
   spot of the audience half (84.75, 19.75, 90): 2.6 in. to the right of straight ahead (was 82.125, 19.75).
   `SHOOT_DISTANCE_IN` goes away (the spot is the file's). Everything else unchanged.
4. **`MainTeleOp` go shoot**: use `FieldPositions.shootSpot(...)`; behaviour unchanged.
5. Docs: CLAUDE.md (file map: `field/FieldPositions.java`, `AudienceStartAuto.java`; section 8 / 8b: the positions
   file, the audience start; the note "Never shoot without having seen the cell up" gets "(except the audience
   start, user 2026-12-03)"), README if it lists the Autos, `docs/AUTO-HANDOVER.md` if it lists positions.

## Out of scope

- Steering around the HIVE feet elsewhere (BACKLOG). The FLOWER (set aside). Measuring any position on the field
  (the user tweaks them in Panels and we copy the values).
- Changing speeds, the catapult, the wall safety.

## Decisions (user, 2026-12-03; PLAN.md "Piece 16")

- AutoPath = the close start, red, audience wall; renamed "A. Auto: audience start".
- Every Auto chooses the alliance; one positions file for everything.
- Shoot spot = the go-shoot spot. Fire right away (no HIVE check). Park = the far-start LOADING ZONE spot.

## Facts the builder needs

- Turning red into blue: (x, y, h) → (144 − x, 144 − y, h + 180) (180 deg rotation about the centre;
  `util/Alliance.java`).
- Pedro 3: `Paths.line(a, b).linear(a, b)`, `Paths.curve(a, control, b).linear(a, b)` (a heading interpolation is
  required), `FollowPathCommand(follower, path[, holdEnd]).withTimeout(ms)`. Not Pedro's `ivy` package (not
  installed). Control point is a `Pose` (heading ignored).
- SolversLib `CommandOpMode`: the scheduler does not run in INIT (call `bulkCache.clear()` and
  `shooting.periodic()` in `initialize_loop()`); after START never call `periodic()` by hand.
- `Shooting`: `arm()`, `shoot()` (only when armed), `isArmed()`, `isArming()`, `isShooting()`; never `forceShoot()`
  in an Auto.
- Settings moved into `FieldPositions` keep their current values; a setting must exist in one place only.
- Java 8; no `hardwareMap.get`/`getAll` in OpModes; PlayStation names.

## How the user tests it

1. Full install. "A. Auto: audience start" is in the Match list; INIT asks for the alliance (warning until chosen);
   the Catapult line says ARMED.
2. Red, robot back on the audience wall at x = 56 (as the teammate set it up), 3 balls: START → it drives to the
   shoot spot (back edge about 12 in. off the wall, in line with the HIVE, facing it), fires at once, then curves to
   the LOADING ZONE without touching the HIVE, before 30 s.
3. Blue once: the same, turned 180 deg (start on the far wall, x = 88).
4. "A. Auto: far start": still works; its shoot spot is now 2.6 in. further right (in line with the HIVE).
5. A. TeleOp go shoot (L1, gamepad 1): same spot as the Autos.
6. Panels, `FieldPositions`: change a position, START again: the robot uses the new one. Write down good values.
7. Pull the logs: `audiencestart-*.csv` and `farstart-*.csv`.

## Self-check before showing the user

- [x] Compiles with no new warnings; button-name check passes; `AutoPath.java` gone.
- [x] Every position is in `FieldPositions` only (grep the Autos and the TeleOp for leftover numbers).
- [x] Red and blue poses checked by hand for each position (one line of maths each in the report).
- [x] Far-start sequence unchanged except the shoot spot; go shoot unchanged.
- [x] Docs updated; nothing out of scope added.
- [ ] Say clearly: compiled, not tested on the robot.
