# Piece 19: the TeleOp keeps the heading right (tags pull it, and no more zero pose from the Auto)

Branch `shooting-test`, 2026-12-04. Pieces 14 to 18 are built and waiting for robot tests (build on the folder as is).

## Why

L1 (go shoot) on blue reaches the right area with the wrong heading (user, 2026-12-04). The logs show why:

- The Auto's last loop (STOP, or the 30 s end) often reads the hardware as zeros: pose (0, 0, 0) or (0.8, 1.2, 0)
  (about half of the audience-start runs on 2026-12-03). That pose is handed to the TeleOp (`MatchState`).
- The TeleOp's one-time tag check replaces the handed heading only when it is more than 20 deg off. Red parks facing
  180, so a 0 is caught; blue parks facing about 0 to 7, so the wrong heading is kept all match. The tags fix x and y
  all the time, so go shoot reaches the right area but turns to "90" from a wrong heading.

## In scope

1. **Never hand over a garbage pose.** The Autos do not save the pose once STOP is requested. `MatchState.save`
   ignores a pose that jumped further than a robot can move since the last save (6 in. + 120 in/s, 20 deg + 720
   deg/s, when the last save is less than 1 s old).
2. **The tags pull the heading, like x and y (user, 2026-12-04: "we always correct the Auto's angle").** In the
   TeleOp, each good picture moves the heading a fraction of the way toward the tags' heading: the x/y gain times
   `HEADING_GAIN_SCALE`. Only when the robot turns slower than `HEADING_PULL_MAX_TURN_DEG_PER_S` (30) and the
   disagreement is at most `HEADING_PULL_MAX_DEG` (20; bigger ones are left to the one-time check). Nothing is written
   to the Pinpoint: `ShiftedLocalizer` keeps a heading shift in software, as it does for x and y, and turns the
   Pinpoint's later motion by it so x and y stay right. Switch `PULL_HEADING` in Panels. The Autos do not pull (they
   were tested without it).
3. Telemetry "Tags" says how much the heading was pulled; the TeleOp log gets a `heading_off_deg` column (tags minus
   Pinpoint, before the pull).

## Added 2026-12-05 (competition morning, user): R1 and go shoot aim without a tag

4. Hold R1 (gamepad 1): the camera aim when a tag is in view, as before; with no tag and a trusted pose, turns to face
   our HIVE's pivot from the pose (`HiveAim.turnPowerFromPose`, same gains, `POSE_AIM_OFFSET_DEG`); no tag and pose
   unknown: the right stick as usual. Go shoot's aim step does the same after its path. Telemetry "R1 aim" says which.

## Out of scope

Go shoot's path, the 20 deg one-time check, the Autos' routes.

## How to test (robot)

1. Blue audience-start Auto, let it end at 30 s, then A. TeleOp: INIT shows "taken from the Auto" with the real park
   pose, not (0, 0, 0).
2. In A. TeleOp with a tag in view, standing still: "Tags" shows the heading pull, `heading_off_deg` in the log shrinks
   toward 0 within a second or two, and the robot does not creep or turn by itself.
3. Hold L1 from both halves, blue then red: the robot ends at the spot facing the HIVE.
4. Drive around and turn fast: no jumps in the heading; field-centric still drives the right way.
5. `PULL_HEADING` off in Panels: behaves as before.
6. R1 with the camera covered (or facing away from the HIVE), pose known: the robot turns to face the HIVE, "R1 aim"
   says "from the pose", error near 0 at the end; uncover: the camera aim takes over without a jerk.
7. L1 with no tag in view: the robot ends facing the HIVE (the pose finishes the turn).

## Self-check

- Compiles; Java 8; settings `public static` with `@Configurable`; no Pinpoint writes added; Autos unchanged except the
  save guard; README/CLAUDE.md updated where they describe the tag fix.
