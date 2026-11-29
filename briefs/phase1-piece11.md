# Piece 11: back-wall shooting safety, and a "go shoot" button

## Goal

The catapult swings out 6 in. behind the robot and would shatter on a wall. In TeleOp, the robot refuses to shoot
when either back corner is (or is about to be) less than 10 in. from any wall, and both controllers rumble instead.
This holds even at a slant or in a corner. While the operator holds a bypass bumper, the safety is off, for when
the position is wrong. A "go shoot" button (hold L1 on gamepad 1) drives the robot to a fixed spot facing our HIVE,
with its back 12 in. off the wall of the half it is in, and aims. The far-start Auto's shoot spot moves to 12 in.
so it follows the rule too. Everything keeps working, smoothly, if the camera unplugs mid-match. There is no shooter
yet: the shot is a placeholder (a Driver Hub line), and the real catapult plugs into the same check later.

**Part B (added 2026-11-28, folded into this piece):** two back-facing distance sensors, one on each side plate, add
a second opinion. They are only read when the back faces a wall (so they cost nothing elsewhere), a reading only
counts when the robot is within 20 deg of square to that wall, and **the most careful source wins**. Every bad or
missing value is handled, and a missing or unplugged sensor never stops the TeleOp. Part A (above) is already
built and compiles; part B is built on top of it.

## In scope

1. **The maths, no hardware** (`vision/WallSafetyLogic.java`, like `AimLogic`): from a pose, the two back corners of
   the robot (tracked point 7.75 in. ahead of the back edge, 8.125 in. to each side; new robot, 2026-11-28), their distance to all four walls
   (field 0 to 144 in.), the smallest one and which wall it is. A look-ahead pose: pose + speed × `LOOK_AHEAD_S`
   (x, y and turn). "Safe" = the smallest distance, now AND at the look-ahead pose, is at least `MIN_BACK_GAP_IN`.
2. **`subsystems/ShotSafety.java`** (`@Configurable`): reads the Drivetrain pose and `follower.velocity()` in
   `periodic()`, and gives `isSafe()`, `gapIn()`, `nearestWall()` and a status line. Settings: `MIN_BACK_GAP_IN` 10,
   `LOOK_AHEAD_S` 0.3, `BACK_EDGE_BEHIND_TRACKED_IN` 7.75, `HALF_WIDTH_IN` 8.125 (new robot), `BLOCK_WHEN_POSITION_UNKNOWN`
   (see Decisions). Registered in `Robot`.
3. **In `MainTeleOp`:**
   - **Shoot (placeholder) on gamepad 2**, bound once with `GamepadEx`. Button = a setting, `RIGHT_BUMPER` for now.
     Safe or bypass held: the Driver Hub shows "SHOT (placeholder)" for 1 s. Too close: no shot, and **both**
     controllers rumble (short). Position unknown and blocked: a long rumble, so the operator can tell the two apart.
   - **Bypass: hold a gamepad 2 bumper** (a setting, `LEFT_BUMPER` for now). Off as soon as it is let go.
   - **Go shoot: hold L1 on gamepad 1.** It picks the spot of the half the robot is in, drives there with Pedro (with
     a time limit), then turns to aim with `HiveAim` when a tag is in view. Letting go stops it at once, and the
     sticks drive again. The sticks are ignored while it runs (`run()` must not call `driveFieldCentric` then). One
     short rumble on gamepad 1 when it has arrived and is aimed.
   - Telemetry: "Shot safety: OK, 18.3 in. (audience wall)" / "TOO CLOSE, 7.2 in. (blue wall)" / "BYPASS" /
     "POSITION UNKNOWN".
4. **Far-start Auto:** `SHOOT_DISTANCE_IN` 8 → 12. The second shot uses the same spot. No safety check in the Auto.
5. **Docs:** "Gamepad controls" table in `TeamCode/README.md` (the gamepad 2 buttons marked as placeholders), the rule
   "every Auto shoot spot keeps the back 12 in. off the wall" in `docs/AUTO-HANDOVER.md`, CLAUDE.md file map.

6. **Part B, the distance sensors** (`distanceLeft`, `distanceRight`, REV 2m, facing back):
   - **Geometry (`WallSafetyLogic`, no hardware):** each sensor's position in the robot frame (settings, TODO
     placeholders: `SENSOR_SIDE_IN` 7 to each side, `SENSOR_FORWARD_OF_BACK_IN` 0) and its beam, pointing straight
     back. From a pose: which wall the beam hits, the expected reading, and the angle to that wall's square.
     From a reading: the gap of both back corners to that wall (reading × cos(angle), moved from the sensor to each
     corner along the wall's normal), minus the look-ahead (speed toward that wall × `LOOK_AHEAD_S`).
   - **When a sensor is read:** only when the position says its beam hits a wall within `SENSOR_ANGLE_MAX_DEG` (20)
     of square and within `SENSOR_ACTIVE_RANGE_IN` (40). At most one sensor per loop, in turn, and each at most every
     `SENSOR_PERIOD_MS` (40). Otherwise not read at all. With the position unknown: read when the heading is within
     20 deg of square to any wall (the heading alone is known).
   - **A reading counts ("trusted") only when:** angle within 20 deg; value between `SENSOR_MIN_VALID_IN` (1, since 0.0
     comes back when too close or touching) and 78 in. (322.4 in. = "nothing within 2 m"); it is the middle of the last
     `SENSOR_MEDIAN_COUNT` (5) readings, none older than `SENSOR_MAX_AGE_MS` (500); the sensor is not frozen or lost.
   - **Frozen:** exactly the same value for `SENSOR_FROZEN_MS` (1000) while the robot moves toward or away from that
     wall: ignored until it changes. **Lost:** an exception from the sensor (unplugged), or nothing valid for
     `SENSOR_LOST_MS` (1000) while the position says the wall is close and square: dropped for the rest of the
     OpMode, "LEFT SENSOR LOST" on the Driver Hub. Never retried mid-match.
   - **Not configured:** if a name is missing from the configuration, Robot carries on without that sensor (catch the
     error at creation) and the Driver Hub says "left sensor not configured". A. TeleOp must start without them.
   - **Combine, most careful wins:** gap used = the smallest of the position gap (now and look-ahead) and every
     trusted sensor gap. Too close by any source = refused. The status says which source decided
     ("TOO CLOSE, 7.2 in. (audience wall, left sensor)").
   - **Disagreement (shown only):** a trusted reading more than `SENSOR_AGREE_IN` (3) shorter than expected =
     "OBSTACLE behind?"; more than 3 in. longer = "sensor and position disagree". These lines never change a decision
     by themselves (the smallest gap already does).
   - **Position unknown, sensor decides:** with no known position, a shot is allowed when **both** sensors are
     trusted and both gaps are at least 10 in.; any trusted sensor too close = refused; otherwise the "position
     unknown" rule applies. (Both, because one beam cannot see the other corner.)
   - `BackDistance` reads only when asked (the coordinator, in `ShotSafety`, asks); the Distance Sensor Test keeps
     working (its own timed reads). Each read's time is measured; telemetry shows the sensor read time and the loop.
   - Docs: README wiring (ports still `?`), CLAUDE.md section 9 (the TeleOp starts without the sensors).

## Out of scope

- The real catapult or shooter subsystem, and the rest of the gamepad 2 mechanisms (intake, outtake, FLOWER intake,
  transfer).
- Using the two sensors to measure the wall angle and check the Pinpoint heading (set aside 2026-11-28, "not now").
- Correcting the position from the sensors (they only make the safety more careful).
- A background thread for the sensors (fallback only if the loop is too slow).
- Seeing other robots or the HIVE behind us (only the four walls).
- A safety check inside the Autos, Autos 2 and 3, and piece 10 (paused).

## Decisions (PLAN.md, piece 11, 2026-11-28, user)

- 10 in. = 6 in. catapult reach + 4 in. gap, from the back edge; slant and corners covered by checking both corners.
- Too close: rumble, no shot. Look ahead about 0.3 s.
- Gamepad 1 = chassis, aim, go shoot (hold L1). Gamepad 2 = mechanisms, shoot, bypass (hold a bumper).
- Go-shoot spot: per half (audience / far), back 12 in. off that half's wall, lined up with the centre of our HIVE
  along the wall, facing it. The far-start Auto's shoot spot also at 12 in.
- No check in the Autos.
- **Defaults I chose (tell me if wrong):**
  - Until you decide (by 2026-11-29), **position unknown = blocked** (`BLOCK_WHEN_POSITION_UNKNOWN` true); the bypass
    still works. It's one switch to flip.
  - Gamepad 2 placeholders: shoot = R1, bypass = hold L1.
  - Both controllers rumble on a refused shot; a short rumble on gamepad 1 when go shoot is ready.
  - Only the four walls count. The field is taken as a plain 144 × 144 in. square.
- Part B decisions (2026-11-28, user): two sensors, one per side plate, facing back; trusted within 20 deg; most
  careful wins; a trusted sensor may decide when the position is unknown; read only when the back faces a wall, one
  sensor per loop in turn; default numbers above OK as settings; mounts are placeholders.
- Part B default I chose (tell me if wrong): with the position unknown, **both** sensors must be trusted and far
  enough to allow a shot.

## Facts the builder needs

- **New robot (2026-11-28):** the tracked point is the centre of the parallel plates (15.5 in. long, 16.25 in. wide);
  nothing sticks out behind them, and the catapult's 6 in. is from the back of the plates. So the back edge is
  7.75 in. behind the tracked point and the corners 8.125 in. to each side (the old robot: 5.1 and 8.25). Pods:
  `xPodOffset` 0, `yPodOffset` -1. Pedro AutoTune on the new robot planned for 2026-11-29.
- Pedro frame: +x forward, +y left, heading in radians, counter-clockwise. A back corner is at robot-frame
  (-7.75, ±8.125), turned by the heading and added to the pose.
- Field frame (all tag code): (0, 0) where the audience wall meets the red wall, +x toward the blue wall, +y away from
  the audience. Walls: x = 0, x = 144, y = 0 (audience), y = 144 (far).
- Go-shoot spots, written in blue, turned for red with `alliance.poses()`: audience half (y < 72) = (84.75, 19.75,
  90 deg); far half = (84.75, 124.25, 270 deg). 84.75 = `TagMap.PIVOT_X_IN`; 19.75 = 12 + 7.75. The side is picked from
  where the robot is in the field.
- Pedro 3.0.1: `follower.velocity()` returns a `Velocity` (check its methods by compiling). Paths:
  `Paths.line(a, b).linear(a, b)` with `.withTimeout(...)`; a path from "where I am now" goes through
  `DeferredCommand`. The go-shoot command requires the drivetrain, so letting go of L1 ends it.
- Rumble: `gamepad1.rumble(ms)` / `gamepad2.rumble(ms)` (SDK `Gamepad`, PS controllers support it). Called from the
  OpMode, not a subsystem.
- Sensors (HQ, 2026-11-28, `docs/NOTES.md`): read asked every loop waits up to 22 ms; asked every 40 ms or more, a
  read takes about 5.7 ms; "nothing within 2 m" = 322.4 in.; 0.0 in. happens. Both on their own I2C bus.
- Camera unplugged: `Vision.isConnected()` exists. The pose then comes from the Pinpoint alone; the safety must not
  throw, freeze, or slow the loop. `HiveAim.hasTarget()` false → go shoot drives and stops without aiming.
- `TagLocalizer.isPoseKnown()` says if the TeleOp position is known yet.
- Java 8, nothing that blocks the loop, PlayStation button names only.
- This branch starts from `master`; `feat/auto1-flower` (piece 10) also changes `FarStartAuto`, so a small merge is
  expected later.

## How the user tests it (test robot, the field, a tape measure)

1. Full install. Start "A. TeleOp" with no Auto before it, choose the alliance, START.
2. **Position unknown:** before any tag is seen, press R1 on gamepad 2: no shot, long rumble, "POSITION UNKNOWN".
   Hold L1 on gamepad 2 and press R1: "SHOT (placeholder)". Then let the camera see a tag: the status turns to a
   distance.
3. **Straight:** back the robot to the audience wall. Measure from the back edge to the wall and compare with the
   Driver Hub number (should match to about 1 to 2 in.). At 8 in., press R1: refused, both controllers rumble. At
   12 in.: "SHOT (placeholder)". Do the same against a side wall.
4. **Slant and corner:** turn the robot about 30 deg near a wall so one back corner is close: the number follows that
   corner. In a corner: the closer of the two walls is shown.
5. **Look ahead:** from about 20 in., drive backward fast toward the wall and press R1 while still above 10 in.:
   refused. Standing still at the same spot: allowed.
6. **Bypass:** at 8 in., hold L1 on gamepad 2 and press R1: shot allowed, "BYPASS" shown; let go of L1: refused again.
7. **Go shoot:** from the middle of each half, hold L1 on gamepad 1: the robot drives to the spot facing the HIVE, turns
   to aim, one rumble. Measure: back edge about 12 in. from the wall. Let go halfway: it stops at once, sticks work.
   Press R1 at the spot: allowed. Repeat on the red alliance.
8. **Camera unplugged:** mid-TeleOp, unplug the Limelight USB. The robot keeps driving smoothly, the loop time
   ("Loop") stays about the same, the safety keeps working on the Pinpoint, and go shoot still drives there (no aim).
   Plug it back in: the tags come back.
9. **Far-start Auto:** run it once and measure the back edge at the shoot spot: about 12 in. Check that it still sees
   the HIVE tags and shoots (placeholder) as before.

10. **Sensors, straight:** back square to a wall at 8, 12 and 20 in. The Driver Hub shows both sensor gaps next to the
    position gap, within about 1 to 2 in. of each other and of the tape. At 8 in.: refused.
11. **Sensors, angle:** turn to about 30 deg: the sensors stop counting ("not square"), the position still decides.
12. **Obstacle:** robot 25 in. from the wall, put a box 6 in. behind one sensor: "OBSTACLE behind?", shot refused.
13. **Position wrong:** hold the bypass off, start TeleOp with no Auto and no tag (position unknown), back square at
    20 in.: shot allowed by the sensors; at 8 in.: refused. Turned 45 deg: "POSITION UNKNOWN" rule.
14. **Unplug a sensor mid-TeleOp:** "LEFT SENSOR LOST", nothing freezes, the loop stays smooth, the other sensor and
    the position still work. Also start A. TeleOp with a configuration that has no sensors: it starts.
15. **Loop:** "Loop" away from walls (should be as before) and backing slowly along a wall (a few ms more at most).

## Self-check before showing the user

- `./gradlew :TeamCode:assembleDebug` builds with no new warnings; the button-name check passes.
- `WallSafetyLogic` checked by hand on a few poses: straight at 8 and 12 in. from each wall, 30 deg slant, corner,
  robot facing each of the four directions, red alliance (rotated spots).
- The two go-shoot spots, turned for red, give a back edge 12 in. from the right wall.
- Traced in the code: camera unplugged (no exception, nothing waits on it), position unknown, bypass let go mid-press.
- Nothing calls `follower.update()` outside `Drivetrain.periodic()`; the sticks and go shoot never both drive.
- Loop time measured with "Loop" before and after: no real change away from walls.
- Part B checked by hand in a scratch program: expected reading and angle for straight, 15 and 30 deg; corner gaps
  from a reading; frozen, lost, 0.0 and 322.4 values; one sensor per loop; nothing read when not facing a wall;
  position unknown with 0, 1 and 2 trusted sensors. A sensor exception never reaches the OpMode.
- README controls table and AUTO-HANDOVER updated. Nothing from later pieces added. "It builds" is not "it works on
  the robot": say which was checked.
