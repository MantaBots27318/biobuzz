# PLAN: AprilTags, hive aiming and localization (branch `feat/apriltags`)

## Goal

In TeleOp and in the Auto, the robot uses the AprilTags on the HIVES to:
1. **Aim:** turn to face our HIVE, at the press of a button (TeleOp) or as a step of the Auto.
2. **Localize:** correct the Pinpoint position with the AprilTags, so the robot always knows where it is.

## What the manual says (TU07, section 9.6 and 9.9)

Source: [TeamCode/docs/manual/](TeamCode/docs/manual/) (on `master` once PR #7 is merged).

- The HIVE frame is fixed in the center of the field. Each HIVE (one red, one blue) has 2 CELLS and
  tips on a pivot 43.95 in. above the tiles, between **2 stable positions** (one CELL up).
- Each CELL has an AprilTag Cluster (4 tags, 36h11 family, 3.25 in.) on its **bottom face, facing
  down** toward the tiles. So the tags are angled and not visible from everywhere.
- Tag IDs: red 30–33 (far side) and 34–37 (audience side); blue 38–41 (audience side) and 42–45
  (far side).
- Exact tag positions: the official CAD model and the Reference Holes on the sticker.

## Where the tag positions come from (checked 2026-11-01)

- **Inside a cluster: known.** The FTC SDK 12.0 (`AprilTagGameDatabase.getBioBuzzTagLibrary()`) gives
  each tag's offset from the cluster's center, in inches: x = -6.50, -2.75, +2.75, +6.50 (first ID to
  last), y = +7.1874, z = -5.622, tag size 3.25.
- **Clusters on the field: not given.** In the same file, all 4 clusters are at (0, 0, 0) with no
  rotation. For DECODE (last season) FIRST gave real field positions. Here they left them out,
  probably because the HIVES tip. We have to find them ourselves.
- A web search found no published BIOBUZZ tag positions or Limelight field map. Discord was not
  checked (Claude can't read it).
- **Plan:** take both positions of each cluster from the official CAD model (Playing Field
  Resources page), then check them on our practice HIVE.
- Legal cameras: Limelight 3A, UVC webcams. Not stereo cameras.

## Decisions

- **2026-11-01: Camera = Limelight 3A.**
- **2026-11-01: A HIVE has 2 stable positions plus a tipping moment in between.** It is not a
  simple true/false. While a HIVE is tipping, its tags are moving, so their readings must not be used
  to correct the robot's position.
- **2026-11-01: This work lives on the branch `feat/apriltags`**, started from `master`.
- **2026-11-01: Aiming uses both.** The robot turns toward the HIVE using its position on the field
  (works even with no tag in view), then fine-tunes with the tags when the camera sees them.
- **2026-11-01: Use every tag in view together, not one tag at a time.** All visible tags go into one
  calculation of the robot's position. Note: the 4 tags of a cluster sit close together on one sticker,
  so they help less than tags spread across the field would. They mostly steady the reading and the
  angle. Seeing both of our HIVE's clusters at once (or a tag far away) helps more.

- **2026-11-01: Aim point = the middle of the CELL of our HIVE that is facing up.** The robot works out
  which CELL is up by itself.
- **2026-11-01: We have a practice HIVE** to measure tag positions and check the Limelight's precision.
- **2026-11-01: Limelight mounted fixed, pointing the same way as the launcher, tilted up**, so the tags
  are in view when the robot faces the HIVE to shoot. Exact height and angle to choose with the build
  team.
- **2026-11-01: TeleOp aim = hold RIGHT_BUMPER on gamepad 1 (driver).** While held, the robot turns to
  face the HIVE by itself and stays aimed; the driver keeps moving with the left stick. On release,
  the right stick controls turning again.

- **2026-11-22: Use PlayStation button names in the code** (`cross`, `circle`, `square`, `triangle` instead of
  `a`, `b`, `x`, `y`): the team drives with PS controllers. Same physical buttons (Cross = A, Circle = B,
  Square = X, Triangle = Y), so only names and Driver Hub text change; alliance choice becomes Square = blue,
  Circle = red. Done as its own piece on a branch from `master`, after piece 8 is done and `feat/auto-far-start` and
  `feat/loop-time` are merged into `master` (user, 2026-11-22: fewer clashes that way); then `master` is merged into each branch still in use. To stop the old names coming back from other branches: the
  rule goes into CLAUDE.md and the README, and the GitHub "Build" check fails any PR that uses `gamepad.a/b/x/y`
  or `Button.A/B/X/Y` (old names still work on the robot, so nothing breaks; it only keeps the names consistent).
  **Done 2026-11-22 as piece 9** (brief: briefs/phase1-piece9.md): the check is `scripts/check-button-names.sh`, run
  first in the Build workflow. BACK is noted as the PS SHARE button. The old branches (`feat/outtake-test`,
  `movement-testing`, `shooting-test`) were not touched: ask the user before merging `master` into any of them.
- **2026-11-28, FLOWER intake (piece 12):** the `flowerIntake` servo has two positions, `STOWED_POS` and
  `FLOWER_POS`; each press of Square (gamepad 2) switches to the other one, on press. The intake motor is not part of
  it, and the intake buttons stay hold-to-run (Cross forward, Circle backward, release stops). Auto: `stow()` /
  `toFlower()` are ready, used with piece 10.
  Servo on Control Hub port 5; the robot config is now in the repo (`TeamCode/src/main/res/xml/biobuzz_robot.xml`,
  activate "biobuzz_robot" on the Driver Hub after a full install). **Done 2026-11-28**, tested on the robot:
  `STOWED_POS` 0.52, `FLOWER_POS` 0.39. **Servos go to their start position during INIT** (user: "that's the point of
  INIT"); the old "nothing moves in init" note in CLAUDE.md is for driving and motors.

## Idea to confirm: telling when a HIVE has finished tipping

A tag reading gives the tag's position and angle. Compare it to the 2 known stable positions of that
tag (from the CAD model or measured on the field):
- **Stable:** the reading matches one of the 2 positions (within a margin) **and** has stayed the same
  for a short time (several readings in a row). Only then is the HIVE state updated and the tags
  used to correct the robot's position.
- **Tipping:** the reading matches neither position, or is still changing from one reading to the next.
  Ignore it for localization; keep aiming from the last known state.
- **No tag in view:** keep the last known state.

The 2 positions are far apart (the CELLS are 18.8 in. apart), so telling one from the other should be
easy even with an imperfect angle. The real precision of the Limelight must be measured on our
robot. Margin and "how long is stable" are settings to tune in Panels.

- **2026-11-01: The Auto uses tags like the TeleOp.** Position correction is on all the time; before each
  shot, an "aim at the HIVE" step holds until the robot is lined up, then it shoots.
- **2026-11-01: The Auto can wait on the HIVE.** Example: wait for our partner on the other side to tip
  our HIVE, then shoot the balls we already hold. **Never shoot before the HIVE is fully down.** The
  HIVE has padding and does not bounce back up, so "stable" can be confirmed quickly (still a short
  stable time, as a setting). During the wait the camera must keep the HIVE's tags in view.
- **2026-11-01: If the HIVE does not tip in time: keep the balls and go PARK.** Tags not in view count
  as "not tipped yet" (never shoot without seeing the HIVE down). AUTO PARK = at least partly in our
  LOADING ZONE at the end of AUTO, 5 points (manual 10.5), so the time limit must leave enough time to
  drive there.
- **2026-11-01: Time limit = a simple setting**, like the existing `MainAuto.SCORING_TIMEOUT_MS` (give up
  and park after it). The Auto's timing is predictable, so no need for anything smarter.
- **2026-11-01: Auto structure = our current list of steps** (`SequentialCommandGroup` +
  `FollowPathCommand`, CLAUDE.md section 8). "Wait until the HIVE is down" is one more step in it.

- **2026-11-01: Our code computes the position from each tag (not the Limelight's MegaTag).** The
  Limelight only reports where each tag is relative to the camera; our code picks the right field
  position for that tag from the HIVE's current state, and uses the same readings to spot tipping.
  (Chosen as "probably": can be revisited once tested on the practice HIVE.)
- **2026-11-01: Both HIVES count for localization, not just ours.** The opponent's HIVE can be in view
  (it may be facing the opposite way from ours). Each HIVE's state (2 positions + tipping) is tracked
  on its own; tags from any HIVE that is stable can correct our position. Aiming still only targets
  our HIVE. The opponent's HIVE may tip at any moment (they shoot into it), so the "stable" check
  matters even more for it. How much it helps is to be seen in testing.

- **2026-11-01: Piece 1 is tested with a new test OpMode "Vision Test"** (group "Test"). It shows every
  tag in view (ID, distance, angle) and moves nothing.

- **2026-11-01: The Limelight is already set up** (plugged in, running an AprilTag pipeline). But the
  pipeline is from last season, so its tag size and family must be checked for BIOBUZZ (36h11, 3.25 in.)
  before trusting any distance. Wrong size = wrong distances.
- **2026-11-01: 45º is the best angle for seeing the tags** (found by the team while testing; to be
  confirmed whether this is the camera's tilt). Use it as the starting point for the mounting.

- **2026-11-01: The Limelight's configuration name is `limelight`.**
- **2026-11-01: "Vision Test" creates only `Vision`, not the whole `Robot`**, so it runs on any robot that
  has a `limelight` in its configuration (tested on last year's robot).
- **2026-11-01: The Limelight pipeline's Marker Size must be 82.55 mm** (3.25 in.). Last year's 165.1 mm
  doubled every distance.

- **2026-11-01: Piece 2 takes the tag positions from the official CAD only, for now.** The team
  (the user) reads the numbers off the CAD; Claude can't open it. The check on the practice HIVE with a
  tape measure is postponed (not dropped): do it once the numbers are in, or in piece 3.
  The CAD has a +/- 1 in. tolerance (manual 9.1), so the real field may differ by about that much.

- **2026-11-01 (finding): Pedro fixes the grid, not the physical corner.** Pedro docs: field 144 x 144 in.,
  (0, 0) at the bottom-left, +x right, +y up, heading 0 = facing right, not tied to an alliance. Which
  real corner that is stays our choice. Reference: Cuttlefish (6165) BIOBUZZ repo, `BioBuzzField.java`,
  uses (0, 0) at the corner of the audience wall and the red wall (red half x < 72, blue half x > 72,
  audience side = small y). The manual (section 9, p. 67 area) says the red ALLIANCE AREA is on the left
  as seen from the primary audience. Their file also lists HIVE dimensions from the official CAD
  (HIVE rails 22.75 / 24.733 in. from the center, pivot 12.75 in. from the center line, CELL centre
  13.37 in. from the pivot in plan, bar tilted 30 deg), useful to cross-check piece 2. Our DECODE repo
  (MantaBots27318/decode) has no team code, so nothing to reuse from it.
- **2026-11-01: Field coordinates (Pedro) = (0, 0) at the corner where the audience wall meets the red
  wall**, seen from the primary audience: **+x toward the blue wall, +y away from the audience, heading
  0 = facing the blue wall**, counter-clockwise positive, heights up from the tiles. Red half x < 72,
  blue half x > 72. Consequence to check on the field: a red robot driving away from its drivers faces
  0 deg, so `Drivetrain.RED_DRIVER_FORWARD_DEG = 0` (its current value) and blue = 180.

- **2026-11-01: First CAD reading (Onshape Measure, user's screenshot).** Face "am-5888-blue2: Blue ..."
  (the sticker face on the blue HIVE's far-side cell, HIVE state to confirm) measured against the corner
  vertex of the field (audience/red corner, where our (0, 0) is). Closest to farthest point of the face,
  in inches from the corner: x 74.859 to 91.684, y 81.278 to 85.504, z 48.439 to 50.879. Rough center:
  (83.3, 83.4, 49.7). Still missing: the tilt (angle to the tiles), the other 3 cases, and whether z = 0
  is the top of the tiles.
- **2026-11-01: Second CAD reading (sticker face vs. a tile's top face).** Angle = 30.000 deg. Lowest
  point of the face is 48.412 in. above the tile top (the corner vertex was 0.03 in. lower, so z = 0 is
  the tile top for our purposes). Highest point 50.896 in. Together with the first reading: the lowest
  edge of the face is the one nearer the field center (y 81.3, z 48.4), the highest the far edge
  (y 85.5, z 50.9), so the face rises toward the far wall at 30 deg. Facing direction (down, toward the
  tiles) = (0, +0.5, -0.866); sticker "up" (bottom edge toward the center) = (0, +0.866, +0.5).
  This is the blue far-side cluster (tags 42-45) with its CELL up.
  Proposal (not yet confirmed): get the other 3 cases by geometry (pivot axis 43.95 in. high at y = 72,
  the other CELL is the mirror image across the pivot, the other stable position is the bar tilted the
  other way by 30 deg), then check them with the "Tag Map Check" on the practice HIVE.
- **2026-11-01: Third CAD reading (pivot part "am-5881" vs the corner tile, from the top view).**
  Pivot axis height = 43.950 in. above the tile top (matches the manual). Position of the pivot part
  from the corner: x about 83.3 to 83.7, y about 70.7 to 70.8 (the Measure tool gives the closest and
  farthest points, so +/- 0.2 in.). So the blue HIVE's pivot is at about x 83.5, y 70.8 (not exactly
  the field center line y = 72). The sticker's x (83.3) agrees with the pivot's x. Use these in place
  of the "y = 72" assumption above.
  **Correction (same day, user): the pivot is supposed to be at y = 72.** The manual says the HIVE
  structure is in the center of the FIELD, and the FIELD is the area inside the perimeter walls. All
  three CAD readings came out 1.2 to 1.5 in. too small in x and y (pivot y 70.8, sticker x 83.3 against
  about 84.75 expected), so the reference vertex we measured from is probably about 1.2 in. inside the
  true corner. Fix: use readings relative to the pivot (the offset cancels out) and put the pivot at
  (84.75, 72, 43.95) for the blue HIVE. Relative to the pivot, the measured sticker center is
  (-0.2, +12.6, +5.7), which gives about (84.5, 84.6, 49.7) on the field. The x = 84.75 comes from the
  Cuttlefish repo (HIVE pivots 12.75 in. each side of the center line), not from the manual: to
  confirm by measuring the pivot from the inside corner of the perimeter walls.
- **2026-11-01: Fourth CAD reading (pivot part vs a vertex of the left side wall, "am-2499-Side").**
  Pivot part is 82.911 to 83.773 in. from the vertex in x (so about 83.3 to 83.8), 3.5 in. from it in y
  (the vertex's own y is unknown), and 43.95 in. high (axis height, matches the manual again).
  This agrees with the first pivot reading in x (83.3 to 83.7) from a different reference, so there is
  NO x offset between our two reference vertices, and the "about 1.2 in. shifted" explanation above is
  withdrawn for x. The blue pivot's x is therefore about 83.4 (11.4 in. from the center line), not the
  84.75 taken from the Cuttlefish repo. y is still unsettled (70.8 from the first reading, 72 from the
  manual): next step is to measure the pivot against the field's center marker.
- **2026-11-01: Fifth CAD reading (pivot part vs the field's center marker). This settles the pivot.**
  Difference in y = 0.000, in x = 12.326 to 13.188 (about 12.76), height 43.950. So the blue pivot is
  12.76 in. to the blue side of the center line and exactly on it in y: **blue pivot = (84.75, 72, 43.95)**,
  matching the Cuttlefish repo. **The "about 1.2 in. shifted" explanation was right after all**; I withdrew
  it too early because the two wall/tile vertices we measured from sit on the same inner plane and
  share the same offset (the readings from them were all 1.2 to 1.5 in. too small). Sticker center
  from the pivot: (-0.2, +12.6, +5.7), so about **(84.55, 84.6, 49.7)** on the field.

- **2026-11-01: Piece 2 includes a "Tag Map Check" test OpMode** (group "Test"). You type where the
  camera is (position, direction, tilt) in Panels and say which CELL of each HIVE is up; for each tag
  the Limelight sees, it shows the measured distance and angles next to the ones the list predicts.
  It does not compute the robot's position (that is piece 4).
- **2026-11-01: The other 3 cases are computed by geometry** from the one measured sticker and the
  pivot (no more CAD measuring needed unless the check shows a mismatch).
- **2026-11-01: A HIVE state is "which of its 2 CELLS is up"** (FAR or AUDIENCE, seen from the audience).

- **2026-11-01: The map works with flat distances (as seen from above).** The Limelight gives the
  straight-line distance (it includes the height difference). The robot drives on the floor.
- **2026-11-01 (user): no camera tilt setting.** The camera tilt (45 deg is only a concept while the
  Limelight is held by hand) is not needed: the tags' own tilt is known (30 deg, from the CAD and the
  HIVE state), so the camera's direction can be worked out from how each tag appears to it. The Limelight
  also reports each tag's angle relative to the camera. So per tag: the camera's position on the field
  (x, y, height) is computed from the tag's known pose on the map and the reading, and the flat
  distance comes out of that. Risk to watch: a single tag's angle reading can be noisy (especially far
  away); the Tag Map Check shows how good it is. Replaces the earlier "tilt setting" idea.

- **2026-11-01: The user is away from HQ for about a week (until around 2026-11-08), so nothing can be
  tested on the robot.** Keep building what can be checked by compiling and by calculation; test and
  tune everything together when back. Tuning of the tag map is for later.
- **2026-11-01 (provisional, to confirm): the short way for aiming.** Aim with the Pinpoint position and the
  known HIVE center, then fine-tune with the Limelight's left-right angle to the tag (no map needed).
  "HIVE is down" = tag seen and low enough (one number to calibrate on the practice HIVE). The tag-based
  position correction (piece 4) is postponed. Raised by the user: "we did not do this in past years".

- **2026-11-02 (user correction): we can only shoot into a HIVE when the CELL we aim at is UP.** The earlier
  wording "never shoot before the HIVE is fully down" was backwards or at least unclear (down = the
  other CELL). The rule is: **shoot only when our target CELL is up and has stopped moving** (stable for a
  short time, a setting). The Auto's wait step waits for that, then shoots; if it never happens before the
  time limit, keep the balls and park. Piece 3 is therefore "HIVE is up detection", not "down".
- **2026-11-02: Piece 3 uses the short way, no map (confirmed by the user).** Each tag's height is worked out
  from the camera reading and the camera's mounting height and tilt (measured once at HQ); a CELL whose tags
  are high (about 50 in. against about 36 in. when down) is up.
- **2026-11-02 (user): the tag's angle counts too.** A CELL is "up and ready" only when the tags are at the right
  height AND at the right 30 deg tilt. Note: the tilt is 30 deg in BOTH resting positions (only the lean
  direction flips), so the height says up or down, and the angle says "stopped moving" (halfway through a
  tip the bar is level and the tags face straight down, so the angle is far from 30 deg). A short hold time
  (a setting) is kept on top.

- **2026-11-08 (HQ test, see docs/NOTES.md): the tag map and angle conventions work** (red tags within
  1 to 4 in.). On the practice rig the blue IDs 38-41 / 42-45 sit on the opposite cells to the manual.
  **Checked against Figure 9-17 (2026-11-08): the figure agrees with the manual's text, so the map is
  right for the real field and the practice rig is the odd one.** The user is rebuilding the rig's blue
  HIVE to match; no switch in the code (one was added and removed the same day).
- **2026-11-08 (user): the camera sees both HIVEs, and both cells of each, from under the structure.**
  Proposal for piece 3: when both cells of a HIVE are in view, the higher one is up (no mount
  measurement needed); the absolute height threshold stays as the fallback when only one is in view.

- **2026-11-08 (user): TeleOp aim (piece 5) uses the Limelight only**, because it is locked in place on the
  robot. The robot turns until the tags' left-right angle is 0. The Pinpoint position is NOT used for aiming
  (a Pinpoint exists on the robot; the earlier "use both" decision of 2026-11-01 is replaced for now: the
  position-based turn is set aside, not deleted).

- **2026-11-08: Piece 5 is tested with a new "Aim Test" OpMode (drive motors, Pinpoint, Limelight only), plus the
  RIGHT_BUMPER binding in "A. TeleOp".** The test robot has all of those in its configuration.
- **2026-11-08: Aim target rule.** The up cell of our HIVE (from `Hives`); if unknown, the last known up cell; if
  that is unknown too, any of our HIVE's tags in view; if no tag is in view the robot does not turn by itself
  (the right stick still turns it). Our HIVE comes from the alliance chosen at INIT. The left-right angle is the
  angle seen from above, corrected for the camera's tilt (same tilt setting as `Hives`).

- **2026-11-08 (user): wait for piece 6 (the Auto) until the final robot exists.** The test setup is not the final
  robot, so the Auto's paths, shooting spots and timing cannot be made yet. Also waiting for the final robot:
  the real camera tilt and height (`Hives` settings), the aim gains, and the "aim when the target is out of
  view" idea.

- **2026-11-08 (user): do piece 4 now** (position correction); it is no longer postponed. The tag map is confirmed
  and the HIVE up detection works, which is what it needs.
- **2026-11-08 (user, "I do not really know, do A"): piece 4 corrects x and y only, not the heading.** The Pinpoint's
  heading is reliable; a tag's angle is noisier. The test shows the heading disagreement for information.
- **2026-11-08: Piece 4 defaults (Claude's, to veto).** Only tags whose HIVE is settled (UP or DOWN) are used; a
  reading is thrown out when the camera height it implies is too far from the real mounting height; the median
  over the tags in view is used. The correction is a delta: measured position minus the Pinpoint position
  from the moment of the picture (camera delay), added to the current position with a gain. The gain is higher
  for close tags, several tags and a slow robot. Several consecutive readings that agree with each other but
  not with the Pinpoint make it jump to the tag position (bump). Until the pose is known (TeleOp without an
  Auto before it), the first good reading sets the position. The camera's place on the robot (forward, left)
  is a setting. A "Localization Test" OpMode has a fake-bump button. Switch `ENABLED` in Panels.
- **2026-11-08 (user): the TeleOp can start from a set position, as an option** (`TELEOP_START_ENABLED`, with x, y
  and heading in blue-side coordinates, turned for red). Order at START: the Auto's pose, else the set spot if
  enabled, else the first good tag reading sets the position. More accurate than waiting for a tag.
- **2026-11-28 (user): the TeleOp needs both field-centric and robot-centric driving.** Field-centric forward =
  away from our drivers: blue forward = toward the red wall, red forward = toward the blue wall (the code already
  does this: `RED_DRIVER_FORWARD_DEG` 0, blue +180). **The robot will never start facing away from the driver**, so
  the old "no Auto" start (`resetHeading()` assumes it does) is wrong and the start heading must come from
  somewhere else (piece 13).
- **2026-11-28 (user): start heading with no Auto = tags, with a D-pad fallback.** The first good tag reading sets the
  heading (the camera already works it out). Before that, the driver can tell it at INIT with the D-pad, **from the
  driver's view**: Up = the robot faces away from me, Down = faces me, Left = faces my left, Right = faces my right.
  **If neither has given the heading, the robot drives robot-centric**, and field-centric turns on by itself once
  the heading is known.
- **2026-11-28 (user): switching drive mode = press to toggle**, one button on gamepad 1 (Triangle, free),
  field-centric wanted at start, the Driver Hub shows the mode.
- **2026-11-08: the Pinpoint+Limelight pairing idea is covered by the gates** (height, agreement with the
  Pinpoint, snap logic); no separate quadrant check for now.

## Mixing Pinpoint and tags (decided 2026-11-01)

The Pinpoint drifts slowly and can jump after a bump (wheel slip). Tags don't drift. So:
- **Weighted average:** each good tag reading pulls the position part of the way toward what the tag
  says. The pull is stronger when the reading is good (close, several tags, robot not moving fast),
  weaker when it is poor. Strength = settings tuned in Panels.
- **After a bump:** if several tag readings in a row all disagree a lot with the Pinpoint and agree
  with each other, jump straight to the tag position.
- **Ignore** readings while a HIVE is tipping, too far away, or while the robot turns fast.
- **Camera delay:** a tag reading describes where the robot was when the picture was taken (a few
  tens of ms ago). Compare it with the Pinpoint position from that same moment, not the current one.
- Not a PID: a PID controls a motor toward a target. Here we are mixing two measurements.

## Pieces (order confirmed 2026-11-01)

(2026-11-14: planning notes for the Autos, the other branches and the coach's ideas are in docs/AUTO-PLANNING-NOTES.md.)

(2026-11-14: a handover for piece 6, the Auto, is in docs/AUTO-HANDOVER.md.)

(2026-11-08: piece 2 done: "Tag Map Check" on the rebuilt rig gives every cluster, both HIVE positions, within 1 to 3 in. The tag map is now confirmed for the real field layout.)
(2026-11-14: piece 4 done: "Localization Test" works on the test robot: the bump is fixed in a split second, driving, unknown start, HIVE moving and covered camera all fine. Camera offset measured: 6 in. forward, 0 left.)
(2026-11-08: piece 5 done: "Aim Test" works on the test robot. See BACKLOG for the idea of aiming when the target tags are out of view.)
(2026-11-08: piece 3 done: tested on the practice rig, "pretty good"; both HIVEs read correctly from the blue side. Camera tilt and height are placeholders until the Limelight is mounted.)

1. **Limelight reads tags:** a `Vision` subsystem that reads the tags and shows them in telemetry.
   Test: point it at the practice HIVE, check the IDs and distances.
   **Done 2026-11-01**, tested on last year's robot: IDs and distances right once the Limelight's
   Marker Size was set to 82.55 mm (3.25 in.).
2. **Tag positions:** both positions of every cluster, from the CAD model, checked on the practice HIVE.
3. **HIVE is up detection (changed 2026-11-02):** for each cell, UP / DOWN / MOVING / NOT SEEN, from the
   tags' height and angle (no map). Test: tip the practice HIVE by hand and watch the telemetry.
4. **Position correction:** mix Pinpoint and tags. Postponed 2026-11-01, **reinstated 2026-11-08** (x and y only).
5. **TeleOp aim:** hold RIGHT_BUMPER to face our HIVE (camera only, decided 2026-11-08).
6. **Auto:** aim step, "wait until HIVE down" step with time limit, then park if it never tips.
   **Changed 2026-11-14:** pretend the robot is finished (shoot and intake are placeholder waits, the Limelight
   steps are real). Build the user's Auto 1 (far start) first, in blue coordinates (the co-coder's red routes are
   rotated); the shooter is at the front with the intake, so headings are fixed. The other two Autos reuse the
   building blocks. See briefs/phase1-piece6.md and docs/AUTO-PLANNING-NOTES.md.

   **Done 2026-11-22 (test robot, to retune on the final robot).** Decisions made while building it:
   - 2026-11-21: shoot spot = 8 in. straight ahead of the start (not the co-coder's (60, 106)); the FLOWER pickup and second shot are left out for now.
   - 2026-11-21: start pose measured (robot 16.5 x 17 in., back on the far wall, left edge 2 in. from the centre line); the Pinpoint's tracked point is 3.4 in. behind the robot's middle; pod offsets x 2.3, y -5.8.
   - 2026-11-21: speed limit 40 in/s (pods lift above about 60%), park at 30 in/s, park retried up to 3 times if Pedro stops short.
   - 2026-11-21: park in the real LOADING ZONE (14.75 x 24 in., far side), front 3.5 in. from the wall; the user is happy with where it ends (2026-11-22).
   - 2026-11-21: the tag position fix stays off in this Auto until the camera is properly mounted (the taped camera moved the Pinpoint 5 in. wrong).
   - 2026-11-22: the Limelight is stopped before the park: with it running the loop is 3 to 4 times slower and the park ended 15 to 20 deg turned.
   - Next (user, 2026-11-22): make the loop lighter with the camera on (see BACKLOG.md), since it does not need the final robot.

7. **Loop time with the camera on (added 2026-11-22, user).** With tags in view the loop is 3 to 4 times slower and
   Pedro drives worse. It does not need the final robot. Decided 2026-11-22: measure first with a "Loop Check" test
   tool (the robot drives the same back-and-forth path again and again so before/after numbers compare, user's
   choice); add bulk reads to the far-start Auto (user: "maybe bulk reads would help"); Photon set aside (see below).
   **Done 2026-11-22.** Decisions made while building it:
   - The camera was not the cause: Loop Check showed it costs 0.1 ms. The cause was `TagLocalizer` writing a full
     pose to the Pinpoint at every picture (slow writes, and an old heading put back during turns). It was running in
     the Auto even with `USE_TAG_POSITION_FIX` false, because SolversLib subsystems register themselves.
   - The tag fix now shifts x and y in software (`pedro/ShiftedLocalizer`), never the heading; "Localization Test"
     re-run by the user: bump and heading both fine.
   - The Auto really unregisters what it does not use. The camera stays on during the park (user). Park speed 50 in/s
     (user: game speed; "works very well"). Limelight asked 50 times a second (user), its frame rate.
   - Lowering the ask rate further, lighter logging and Photon: not needed (loop 8 ms standing, 14 ms driving).

8. **Fixes from the phase 1 review (added 2026-11-22, user: "everything in piece 8").** See docs/reviews/phase-1.md:
   the must-fix (camera tilt 35 vs 28) and the should-fix items (park before 30 s, "A. Auto" to Test, alliance
   default, camera offset note, then a PR to `master`). The "could improve" items went to BACKLOG.md.
   Decided 2026-11-22 (user): camera tilt is 35 deg (the code was right, the notes old); the scoring part ends at
   26 s from START at the latest, a late park drives at full power ("doesn't matter too much if we hit the wall"), the
   Auto stops at 29.5 s; "A. Auto" moves to the Test group; no alliance chosen = a warning and RED by default
   everywhere. Brief: briefs/phase1-piece8.md.
   Also 2026-11-22 (user): the far-start Auto waits for the tip as long as it can, until 26 s; the 9 s tip wait and
   20 s scoring limit were placeholders and are removed.
   **Done 2026-11-22** (test robot): normal park and late park both "work very well", the late park "really good" (user).
   Phase 1 is complete.

10. **Auto 1, part 2 (added 2026-11-22, user: "the Auto we just finished is not actually done").** After the first
   shot: FLOWER pickup, then shoot again or park with the balls loaded. Decisions 2026-11-22 (user):
   - **It takes 8 POLLEN to tip the HIVE**, so our first 4 do not tip it: the target cell is still up for the second
     load, which tips it. (Corrects the 2026-11-14 notes, which said our 4 tip it.)
   - Second shot: drive back to the shoot spot, **aim with the camera, no waiting** for the cell, then shoot.
   - Shoot again or park: a **fixed cut-off time** (one setting), not computed from step times.
   - FLOWER stop: a **placeholder** (the co-coder's red (47, 129), front toward the far wall); fixed on the final robot.

11. **Back-wall shooting safety, and a "go shoot" button (being planned 2026-11-28). Done 2026-11-30** (tested on
   the new robot, user approved; test 9 skipped, the old Auto is replaced). Decisions made while building it are below
   and in the "New robot", "Crunch time" and "HIVE tipping check" notes further down. Decisions 2026-11-28 (user):
   - **The catapult reaches 6 in. behind the back edge, plus 4 in. of safety gap = 10 in.** (the gap covers being
     pushed while shooting, and small position errors). Measured from the robot's BACK EDGE, not its centre; both back
     corners are checked against all four walls, so a slanted robot or a corner is covered.
   - **Too close: rumble and no shot.** The operator has to move away and press again (no "fire when safe", no robot
     backing off by itself).
   - **Gamepads:** gamepad 1 (driver) = chassis, aim, and the new "go shoot" button; gamepad 2 (operator) = intake,
     outtake, FLOWER intake, transfer, shoot and the rest.
   - **New: a "go shoot" button for the driver**, besides the aim button: the robot drives by itself to a spot in
     front of the HIVE with its back edge 10 in. from the wall (then 12 in., see below), and aims.
   - **The "go shoot" spot and the Auto's shoot spot put the back edge 12 in. from the wall** (2 in. beyond the
     limit, so normal position wobble never makes the safety refuse a shot there). One setting.
   - **"Go shoot" goes to one fixed spot per half of the field** ("depending on which hemisphere the robot is on"):
     audience half or far half (split at the field's middle). The robot backs up to that half's wall, back edge
     12 in. off it, lined up with the centre of our HIVE along the wall, facing it ("the y is constant, it's the one
     of the centre of the HIVE": the coordinate along the wall is the HIVE centre's, confirmed by the user 2026-11-28).
   - **"Go shoot" = hold L1 on gamepad 1.** It drives there and aims while held; letting go stops it and gives the
     sticks back.
   - **Shoot and bypass buttons on gamepad 2: not decided yet** (settings until the co-coder's mechanism list is final).
   - **No safety check in the Autos** (user: Pedro holds the position and every shoot spot is safe). So every Auto
     shoot spot must keep the back edge at least 12 in. from the wall: the far-start spot (8 in. today) has to move.
   - **Bypass: hold a bumper on gamepad 2**; the safety is off only while it is held (not a toggle).
   - **Look ahead:** the check uses where the robot will be about 0.3 s later (from its speed), so a shot is refused
     while backing fast toward a wall.
   - **Distance sensors added to piece 11 (user, 2026-11-28, later the same day; folded into 11, not a new piece).**
     Two REV 2m sensors, one on each side plate, both facing back. A reading counts only when the robot is within
     about 20 deg of square to the wall the beam hits (from the Pinpoint heading; the tags are in view when
     shooting). **Most careful wins:** if the position or any trusted sensor says too close, no shot. **When the
     position is unknown, a trusted sensor may decide** (the heading is still known). Every bad or missing value
     must be handled (no reading, unplugged, frozen, a ball passing, beam hitting a robot), and the loop must stay
     fast. HQ test 2026-11-28: the sensor reads the clear wall fine within about 20 deg.
     Defaults, all settings (user OK 2026-11-28): trust within 20 deg of square; sensor and position "agree" within
     3 in.; the middle of the last 5 readings; "frozen" = same value for 1 s while moving; a "lost" sensor (unplugged,
     or nothing seen while the position says the wall is close) is dropped for the rest of the match and shown on
     the Driver Hub. Mount offsets: placeholders (about 7 in. sideways each, at the back edge), to measure.
     **Blocker found 2026-11-28: one read takes about 30 ms** (asked every loop at HQ), against an 8 to 14 ms loop.
     Tested the same day (logs `distance-1795906102481.csv`): asked every 40 to 100 ms, a read takes 5.7 ms (the
     waiting is gone, but each read still costs 5.7 ms); asked every loop, 22 ms. **Decided (user, 2026-11-28): read
     the sensors only when the back faces a wall (within 20 deg and about 40 in., from the position), one sensor per
     loop in turn**; no cost elsewhere. Fallback if the loop is still too slow: a background thread.
   - Still open: see "Open questions".

## Piece 14: the catapult in A. TeleOp (decided 2026-12-01, user)

- The teammate's catapult (`subsystems/Shooting.java`, branch `shooting-test`) was checked by the user in the
  Shooting PID Tuner on 2026-12-01: it homes, holds, shoots and comes back softly. Values copied from Panels:
  `POWER` 1, `SHOOT_TIME_MS` 140, `HOME_POWER` 0.55.
- **Homing at INIT** (user, "rule checked" with the team): the catapult motors may home and hold the arm at rest
  during INIT. This changes the 2026-11-28 rule ("no driving or motors in INIT, servos may go to their start
  position") for the catapult only: driving and other motors still do not move in INIT.
- **Shot rule: wall safety only.** R1 fires when the wall safety says OK (or the bypass is held) and the catapult is
  homed and at rest. Whether our HIVE cell is up stays the operator's call (shown on the Driver Hub).
- **Buttons final:** gamepad 2 R1 = shoot, hold L1 = bypass (no longer placeholders).
- **The catapult is required:** without its motors or rest switches in the configuration, A. TeleOp does not start
  (unlike the FLOWER servo and the distance sensors, which are optional).
- **Later the same day (user, Panels values):** `HOME_POWER` 0.85, `SHOOT_TIME_MS` 180, `RETURN_MAX_POWER` 0 (no
  powered return: the arm comes back on its own and Cross homes it), intake `COLLECT_POWER` 0.5. **Pressing Cross
  (gamepad 2) starts the intake and also homes the catapult** (not during the shot itself).
- **A refused R1 rumbles gamepad 2 only (user, 2026-12-01).** Why: the driver felt rumbles while not pressing anything (the operator's refused shots); the driver's gamepad now rumbles only for go shoot.
- Not in piece 14: the Autos (the teammate's new Auto will call `shoot()`), shot force by distance (BACKLOG, Later).
- **Reworked 2026-12-01 (user, after a robot test):** no hold and no homing timeout. Cycle: Cross arms (drives down to the rest switches, then motors off) → R1 shoots (POWER for SHOOT_TIME_MS) → motors off → Cross again. R1 needs the catapult armed (a rest switch pressed). Pressing Cross did not bring the catapult down in the test before (no log, cause unknown). A. TeleOp now logs every loop and every button press (`teleop-*.csv`).

- **Disarm button (user, 2026-12-03):** gamepad 2 **Triangle** disarms the catapult without shooting (motors off,
  `Shooting.stop()`); Cross arms it again. Triangle was free on gamepad 2.

## Piece 15: the real shot in the far-start Auto (decided 2026-12-03, user)

- The robot starts the Auto with **3 balls, and one catapult shot launches all three**. The Auto shoots once.
- **Arming:** during INIT, as in A. TeleOp; again at START if not armed.
- **Not armed at shot time:** try to arm, wait a short time for the switch, shoot only if armed; otherwise skip the
  shot and park. Never shoots unarmed. The rule "never shoot without having seen the cell up" stays.
- **Positions to tweak live in Panels:** the start (x, y, heading) becomes a setting, next to the shoot distance and
  the park gaps (already settings). Panels values are lost on the next install: good ones get copied into the code.
- Found 2026-12-03 in the teammate's catapult change (`e156aba`): `arm()` with a rest switch **already pressed**
  leaves the catapult OFF, which is "not armed", so neither R1 nor the Auto can shoot from a catapult resting on its
  switch; the bypass (now `forceShoot()`, `5bb5691`) works around it. Piece 15 fixes it (pressed switch = ARMED).
- **Bypass (L1, gamepad 2) fires with no check at all** (user, 2026-12-03: "that's the point of bypass"): not armed,
  wall safety and position are all skipped. This replaces the piece 11 rule "bypass = wall safety off".
- **The far-start Auto does not go to the FLOWER: shoot, then park** (user, 2026-12-03). Piece 10 is set aside.

## Piece 16: audience start Auto and the positions file (decided 2026-12-03, user)

- **Arming timeout back, as a fallback (user, 2026-12-03):** a switch click within 1 s arms the catapult; if none
  comes, it counts as ARMED after `Shooting.ARM_TIMEOUT_MS` (1000) anyway and keeps pushing down at `ARM_POWER`.
  The Driver Hub then says "ARMED (by timeout: switch not seen)". The Auto's `ARM_WAIT_MS` goes to 1500 so the
  fallback lands inside it. ARMED is still not re-checked against the switch afterwards.
- The teammate's `AutoPath` (pushed 2026-12-03, `3cd357a`) is the **close start**: red, back on the audience wall at
  (56, 8, 90), 17 in. forward, then a curve (control point (20.9, 49.1)) to (9.2, 95.2, 104 deg). It becomes
  **"A. Auto: audience start"**, rewritten in the team's style (it used Pedro's `ivy` commands, which are not in our
  libraries, so `shooting-test` did not compile after that push).
- **Every Auto asks for the alliance colour at INIT** (user): positions are written once, for blue, and turned for
  red. Hence one **positions file** for every start, shoot spot and park ("a position sheet").
- **Shoot spot = the go-shoot spot** (back edge 12 in. off the wall of that half, in line with our HIVE, facing it),
  shared by A. TeleOp's go shoot and the Autos.
- **The audience start fires right away** at the spot (armed; arms briefly if not), with no HIVE check.
- **Park = the far-start Auto's LOADING ZONE spot**, one park position for both Autos.
- **Later the same day (user):** the shoot spot when red is on the audience side is **(59.25, 36)** (blue's turned
  twin: (84.75, 108)). The positions file names each entry by situation, never by colour ("far-start side",
  "audience-start side"), with both colours' values in every comment: naming by the blue half confused (user).
- **Then (user, same day):** that shoot spot is **red (59.75, 30)** (blue twin (84.25, 114)): 30 in. from the wall,
  0.5 in. to the robot's right of the HIVE line.
- **The park curve hit the HIVE on the robot (2026-12-03).** The HIVE's base reaches 24 in. from its centre toward
  the red wall and 20 in. toward the audience (user, measured). A simulation of the robot's outline along the old
  curve (one control point, red (20.9, 49.1)) confirms it went into the base. New curve: two control points, red
  (10, 28) and (18, 24): every corner stays about 8 in. off the base, about 3.5 in. off the walls (the park itself),
  path about 118 in.; its time limit is `AutoSteps.PARK_CURVE_TIMEOUT_MS` (5500). Backlog item "obstacles on the
  field (the HIVE feet)" now has real numbers for the red-wall and audience sides.
  **Undone the same day:** on the robot that two-point curve ran into the **FLOWER on the red wall** (about y = 47,
  sticking out a few inches; not in any of our checks). Now **one control point, red (0, 41)** (user, from the
  Pedro visualizer). Lesson: check a path against the FLOWERs on the walls too, not only the HIVE and the walls.
  **Then (user, robot run):** (0, 41) brushed the red wall but cleared the HIVE by a lot, so the control point is
  now **red (16, 30)** (blue (128, 114)).
- **Two parks (user, 2026-12-03):** the park is shared with another robot, so the far start keeps the LOADING ZONE
  park and the audience start parks much closer: **red (12.25, 68, 180)** (blue (131.75, 76, 0)),
  `FieldPositions.AUDIENCE_PARK_FROM_START_WALL_IN` = 68.
  Corrected the same day: **98**, not 68 (typo, user): red (12.25, 98, 180), blue (131.75, 46, 0).
- **A. TeleOp after an Auto (user, 2026-12-03):** behind the red wall, Auto ended at heading 180, the TeleOp drove
  "as if 180 were 0" and SHARE did not fix it. Cause not found yet (Pedro does not reset the Pinpoint at INIT; the
  pose, heading included, is handed over); logs asked for. Done now: the tags check the Auto's heading once, like
  SHARE (3 agreeing pictures, replaced if more than 20 deg off), and the INIT line shows the inherited x, y,
  heading and alliance.

## Piece 17: the audience start's full route (decided 2026-12-03, user)

- **Loaded at the start: 2 balls in the catapult, 2 in the intake** ("we can only shoot 2 balls accurately").
- Route (red; blue turned): start -> shoot spot (59.75, 30) -> **shot 1** -> **arm, and only once armed run the
  intake 2000 ms** (feeds the 2 waiting balls into the catapult) -> **shot 2** -> **armed and intake running before
  reaching the garden balls** -> garden: curve through (4.14, 33.81) to **(9.08, 9.32)**, facing **-90 deg** the whole
  way (Pedro visualizer) -> **stop there ~1 s with the intake running** -> back to the shoot spot, heading **-90 to 90
  through 0 deg** (front swings away from the red wall), intake running until the shoot spot -> **shot 3** -> park
  (12.25, 98, 180).
- All shots fire right away (no HIVE check), as before for this Auto.
- **AprilTag position fix on in both Autos** (user): the same x/y correction as A. TeleOp (a software shift on top of
  the Pinpoint, never written to it, heading untouched); a Panels switch to turn it off.
- Built 2026-12-03 (not tested): both half turns go through 0 deg for red (front swings toward the blue wall), forced
  with an explicit turn so Pedro's "shortest turn" cannot pick; the turn to -90 happens over the first half of the
  garden curve (`AudienceStartAuto.GARDEN_TURN_FRACTION` = 0.5, to tune), then the heading holds.
- **User additions (2026-12-03):** a 1000 ms wait after shot 1 before arming for the feed
  (`WAIT_BEFORE_FEED_ARM_MS`); on reaching the garden the FLOWER servo goes out to **0.48** (`FlowerIntake.GARDEN_POS`)
  to help the balls in, and goes back to stowed whenever the intake stops (before shot 3, or when the clock cuts the route).
- **New garden path (user, 2026-12-03, Pedro visualizer):** curve from the shoot spot through red (54.62, 13.16) to
  **red (9.01, 8.86), facing 180 deg** (the red wall); the turns become quarter turns (90 -> 180 going, 180 -> 90
  back). The old garden (9.08, 9.32, -90) and control (4.14, 33.81) are replaced. Tight: front about 0.3 in. off
  the red wall, side about 0.7 in. off the audience wall.
  **Tighter on purpose (user: "not brushing enough"):** garden red (8.24, 8.53, 180), control red (54.42, 11.51); the
  front aims about 0.5 in. into the red wall.

## Piece 18: watch the HIVE after shot 2, shoot from the far side if it tipped (decided 2026-12-03, user)

- After shot 2 the audience start watches our HIVE with the Limelight for up to **3 s** (a setting, "arbitrary").
- **Tipped = confirmed moving, not a flutter** (user): a cell of our HIVE seen MOVING for a sustained time (a
  setting), or our HIVE's far side seen up. It **leaves as soon as the tip is confirmed**; otherwise after 3 s.
- Then it goes to the garden as now. **Tipped:** from the garden to the **far-side shoot spot** (red (59.25,
  124.25, 270)), shot 3, then the same park (red (12.25, 98)). **Not tipped:** back to the audience-side spot as now.
- **It must work without the Limelight** (missing or disconnected mid-run): no reading = not tipped, audience branch;
  a camera already disconnected when the window starts skips the wait. The tag position fix simply stops correcting.
- The garden → far-spot path: **the user draws it in the Pedro visualizer** and sends the control point(s) and headings.
- **Path received (user, 2026-12-03):** garden -> far-side spot, red control points (30.58, 61.87) and (22.28,
  115.02), end **(59.75, 124.25)**, heading linear 180 -> 270. The far-side spot becomes red (59.75, 124.25, 270)
  everywhere (0.5 in. to the robot's left of the HIVE line, facing it from the far side; it was (59.25, 124.25)).
- **We cannot see the far side up unless we are on the far side** (user): the tip rule is only "a cell of our HIVE
  seen MOVING for a sustained time" (the "far side seen up" part is dropped).
- **Corrected (user, same day):** the far-side spot stays red **(59.25, 124.25)** (59.75 was a typo). And the check
  **moves**: after the garden the robot comes back to the audience-side spot, then looks at our HIVE: cell **UP ->
  shoot there, then park**; **MOVING (tipping) -> go across** to the far-side spot (heading 90 -> -90). Details
  being settled.
  **Settled (user):** the HIVE is a bridge, the robot can drive **under** it, so crossing is a straight line from the
  audience spot to the far spot, heading 90 -> -90 **through 180** (front swings toward the red wall). Look for up to
  **2 s** (read as seconds; a setting): confirmed UP and still -> shot 3 there, then park; anything else (MOVING,
  DOWN, not seen, no Limelight) -> **go across anyway**, shot 3 at the far spot, park. No camera -> go across at once.
  The earlier "watch 3 s after shot 2" and the garden -> far curve (30.58, 61.87), (22.28, 115.02) are dropped.
  **Then (user):** crossing keeps the heading (constant 90 for red) and turns to face the HIVE **only once at the
  far spot**: two quarter turns in place (Pedro's hold), so the half turn still goes through 180 deg;
  `TURN_TOLERANCE_DEG` 4, `TURN_TIMEOUT_MS` 1500 per quarter turn.
  **Crossing lane (user):** before crossing it shifts sideways to **red x = 63** (`FieldPositions.CROSS_LANE_RIGHT_IN` =
  3.75 right of the HIVE line), crosses straight up that lane to y 124.25, shifts back onto the far spot (59.25),
  then turns.
  **Then (user):** a 4 in. shift instead of 3.25: lane at **red x = 63.75** (`CROSS_LANE_RIGHT_IN` = 4.5).
- **After the 2026-12-03 evening run (log `audiencestart-1796357542328`):** the garden drive took 6.1 s because the
  balls stop the robot short of the garden point (user) and Pedro pushed until its 5 s limit: own limit
  `GARDEN_DRIVE_TIMEOUT_MS` = 2500. A 1 s wait on arriving at the far side, before the turn (`FAR_ARRIVAL_WAIT_MS`).
  The HIVE check said "not sure: cross" with an untipped HIVE: the camera saw 2 tags of a settled HIVE the whole
  time but never our near cell UP. Open question: from the audience side, does an untipped HIVE show our cell DOWN
  (as the far-start Auto assumes: the partner's tip brings it UP)? The four cell states are now logged.
  **Answered by the next run (`audiencestart-1796358780583`):** untipped = near (audience) cell UP, far cell DOWN;
  tipped = the opposite. At the shoot spot (y = 30) the near cell is out of the camera's view; the far cell is seen
  (2 tags). The user held the tip only during the garden, so at the check the HIVE was untipped and the far cell
  read DOWN the whole time. **New rule:** near UP or far DOWN -> not tipped, shoot here; far UP or near DOWN ->
  tipped, cross; a cell MOVING for 250 ms -> cross; nothing by 2 s -> cross.
- **Slower arrival at the garden (user, 2026-12-03):** within `GARDEN_SLOW_ZONE_IN` (20) of the garden point the speed
  limit drops to `GARDEN_ARRIVAL_SPEED_IN_PER_S` (15 in/s; usual 40), back to the usual limit after the garden drive;
  the garden drive limit goes from 2.5 to 3.5 s so the slow end fits.

## New robot: Pinpoint tracked point = the robot's centre (2026-11-28, user)

- Many Pinpoint and Pedro measurements come from the old robot. The tracked point becomes the **centre of the
  parallel plates** (protruding parts are hard to measure): plates 15.5 in. long (forward), 16.25 in. wide, so the
  centre is 7.75 in. from front and back and 8.125 in. from each side.
- Pods (user): the forward pod runs down the centre, so `xPodOffset` = 0; the strafe pod is 1 in. behind the centre,
  so `yPodOffset` = -1. To prove with "Odometry Check" (half turns).
- Then: back edge 7.75 (was 5.1), half width 8.125 (was 8.25), go-shoot centre 19.75 in. from the wall (was 17.1).
  User, same day: nothing sticks out behind the plates, and the 6 in. catapult reach is from the back of the plates.
  **Put inside piece 11** (user), on `feat/shot-safety`: pod offsets 0 / -1, `ShotSafety` 7.75 / 8.125, far-start
  start (82.125, 7.75), half width 8.125 for the park. Same day (user): the intake sticks out about 1 in. past the
  front of the plates, so the park's front edge is 8.75 in. ahead of the centre; the distance sensors are
  symmetrical, 7.125 in. to each side and 7 in. behind the centre (0.75 in. ahead of the back of the plates); the
  **camera is in a whole new spot**: its offsets, height, tilt and yaw must be measured from the centre (the code
  still has the old robot's 6 / 0 / 14 in. / 35 deg). Still open: the start's "2 in. from the centre line".
- **Pedro AutoTune on the new robot: planned for 2026-11-29 (user).** Until then paths and the Auto use the old
  robot's tuning.
- 2026-11-29 AutoTune, part 1 (user): Mecanum Tuner gave new motor directions (front left, back left REVERSE; front
  right, back right FORWARD; the old robot had FL, BL, BR FORWARD and FR REVERSE). Pinpoint Tuner: y pod direction
  FORWARD (was REVERSED), offsets 0.60 / -0.14. Those offsets are from the point the robot spins around (about
  0.9 in. behind and 0.6 in. right of the plate centre); **kept the plate centre, tape 0 / -1 (user)**, so the other
  numbers stay symmetric. Foresight could not run: the robot turned hard when it should go forward, most likely
  because the new directions were not in the code yet (tuned values only live until a restart or install).

- 2026-11-29 AutoTune, part 2: Foresight Tuner done after the pod fixes (X/Y swapped back, y pod REVERSED, found
  with "Pinpoint Check"); its values are in `pedro/Constants.java`. New robot top speed: 49.2 in/s forward,
  42.1 strafe (old robot 68.7 / 47.9). One odd value: the strafe quadratic brake coefficient is negative
  (-0.00085); watch for strafe overshoot in the Tests.
  **Replaced the same day by a second Foresight run** (Distance 72 in. or more): top speed 69.7 forward, 55.4 strafe,
  all brake values positive. The first run's 49 was too low (Path Check logged 66 in/s) and made paths without a
  speed limit stutter.
- **2026-11-29 (user): the right distance sensor is out for now** ("crunch time, if we have time later we'll add
  it back"). The hub could not talk to it ("Error communicating with I2C device(s) 'distanceRight'", 240 ms per
  read). Taken out of the configuration file; the code runs without it (the left one and the position still
  work). With one sensor, a shot with the position unknown can no longer be allowed by the sensors (both are
  needed), so the "position unknown" rule applies. Also added: one read slower than 50 ms drops a sensor at once.

- **Camera on the new robot (user, 2026-11-29):** lens 6.5 in. ahead of the plate centre, on the centre line, facing
  forward (yaw 0), 12.5 in. above the floor, tilted 37 deg up from level (the user said "-37 or 53 from vertical";
  read as 37 up, since it must look up at the tags). In `TagLocalizer` (6.5 / 0 / 0) and `Hives` (37 / 12.5). To
  check with Tag Map Check.

- **HIVE tipping check uses the upper cell's angle only (user, 2026-11-29):** "we just can't fully trust the bottom"
  cell (darker, bars in the way); its 2-tag angle flipped in 40% of the pictures (NOTES). The lower cell's height
  still counts. Switch: `Hives.ANGLE_FROM_UPPER_CELL_ONLY` (on). Set aside: "ignore a cell's angle under 3 tags"
  (the user: sometimes we are not fully square, so fewer tags show even on a good cell).

- **Camera checked (2026-11-29):** Hive State Test (heights right, tip caught) and Localization Test ("looks good",
  user) with the new mount values. Camera done.
- **Protection padding (user, 2026-11-29):** padding on the U-channels above the parallel plates sticks out behind
  the plates, so the catapult is not hit if the robot touches a wall. The wall safety is unchanged: its 10 in. is
  counted from the back of the plates (6 in. catapult reach + 4 in. gap), and the catapult still reaches 6 in.
  behind the plates. What changes: the robot can no longer put the plates against a wall, so any start pose with
  "back on the wall" must add the padding depth (far-start Auto start y = 7.75 + padding). Depth: to measure.
  User, same day: not needed here; the new Auto gets a new start position and heading, done by a teammate.

- **Go shoot smoothed (user, 2026-11-30, after test 7):** within 2 in. and 5 deg of the spot no path is built (it
  only aims), which removes the jolt on every re-press. **Every trip at full speed** (user, same day: "too sluggish";
  Pedro brakes by itself and short trips never reach top speed). Holding the spot at the end: later (backlog).

## Crunch time (2026-11-29, user)

- **Competition build (planned 2026-11-29):** one branch with pieces 11, 12, 13, the catapult and the new Auto, after
  the piece 11 tests. Dry run: about 10 small conflicts (MainTeleOp drive line, Robot, README, config file: keep
  piece 11's, without the right sensor; docs); no button used twice. **The catapult** is on the teammate's
  `shooting-test` branch (`subsystems/Shooting.java`, 2026-11-28; started 2026-11-01, 20 commits behind master); it
  needs `restSwitchLeft` / `restSwitchRight` (digital) in the config file: the teammate copies piece 11's config file
  and adds them himself (user). The new Auto: teammate, branch to ask.
  **Must do when combining (found in piece 11 test 2, 2026-11-30):** the wall safety must say "position unknown"
  while piece 13's "heading known" flag is false. In the test, the robot started on red facing the far side (not
  away from the driver), the assumed heading was about 90 deg off, the tags then put x and y in the wrong place, and
  the safety showed "OK, 34.1 in. (audience wall)" with the plates really 8 in. from it. Piece 11 alone only knows
  "x and y known"; piece 13 sets the heading once from the D-pad or the tags.
  **Done on `comp/week1` (2026-11-30):** `TagLocalizer.isPoseTrusted()` = x, y and heading known; used by the wall
  safety, go shoot and the Pose line. A TeleOp start with nothing known now also clears "x, y known" (piece 13 only
  cleared the heading).
  Also when combining (2026-11-30): the Pinpoint keeps counting between OpModes while the robot is powered (Pedro
  never resets its position at INIT), so with "position unknown" the TeleOp's Pose line shows the old run's x and y.
  (1) Show "(not known yet)" on the Pose line while the position or heading is not known (done for the position
  on piece 11, 2026-11-30: "NOT KNOWN YET"; the heading part comes with piece 13). (2) **Go shoot must refuse
  to start** (rumble gamepad 1, Driver Hub line) while they are not known: today it would drive from a stale pose. (Done for the position on piece 11, 2026-11-30, user OK: no drive, long rumble on gamepad 1, it still aims with
  the camera; the heading part comes with piece 13.)
- **Combined robot test list (2026-11-30, branch `feat/combine-11-12-13`):** (1) INIT: FLOWER servo stows; choose the
  alliance and, with no Auto before, the start heading with the D-pad. (2) Nothing chosen, camera covered: Drive line
  ROBOT-CENTRIC, Pose "NOT KNOWN YET", R1 long rumble, L1 does not drive. (3) Uncover: "heading set from tags", then
  field-centric, Triangle switches modes. (4) Start with the D-pad chosen: field-centric at once, position trusted at
  the first tag. (5) Wrong SHARE with tags in view (robot turned about 90 deg): "heading corrected by the tags", then
  8 in. from a wall is TOO CLOSE; camera covered: SHARE stays. (6) Re-checks: 8 in. refused / 12 in. OK, go shoot,
  bypass, FLOWER (gamepad 2 Square), intake. (7) Loop about the same.
- **The next competition is this week.** Priority: what makes the robot score and not break (camera numbers, the
  catapult, one build with pieces 11, 12 and 13, the Auto on the new robot). Order chosen today: camera numbers first.

## The three-motor catapult (team change 2026-12-13, recorded 2026-12-19)

- **What changed (teammate, branch `new-catapult`, 2026-12-13 to 12-16):** the catapult has **three motors and no
  springs**. One on the right (`shooterRight`), two on the left chained together (`shooterLeft`, new `shooterLeft2`
  on Control Hub port 3). **No more arming:** R1 (gamepad 2) runs all three at `POWER` for `SHOOT_TIME_MS`, then
  the motors turn off. Cross no longer arms; D-pad down (arm) and Triangle (disarm) are gone. This replaces the
  arming cycle of pieces 14 and 15 below.
- **Rewired (user, recorded 2026-12-28):** `shooterLeft2` is now on **Expansion Hub port 3** (with `shooterLeft`)
  and `intake` moved to **Control Hub port 3** (it was Expansion Hub port 3). Names and code unchanged; the
  configuration file and the README Wiring table follow. Needs a full install; check the motor directions
  ("Catapult Motor Directions") and the intake direction after it.
- **How it comes back down (user, 2026-12-19):** with no springs, **gravity, or a little help from the motors**,
  brings it back down. Not by hand (the branch's docs said "by hand": wrong). Today the code only has gravity:
  after the shot the motors are off; nothing pushes it down. Whether to add a small push down is an open question.
  **Answered 2026-12-19 (user): the motors drive it all the way down** (see "The shot" below): gravity alone is not
  enough, past about 130 deg it holds the arm on the far side, and friction sometimes stops it before rest.
- **The shot (decided 2026-12-19, user, branch `feat/catapult-brake`):** full `POWER` until the arm reaches
  `RELEASE_DEG` (115 motor deg from rest; the balls leave before the door stop, slow-motion videos), then a backward
  push (`BRAKE_POWER` 1) until the arm almost stops, so it no longer slams the door stop (148) or the Limelight bar
  (243). `MAX_PUSH_MS` (220) is the time backup. Tested without the benne: at power 1 the arm stops 62-71 deg short of
  the bar (docs/NOTES.md).
- **The return (decided 2026-12-19, user: "make sure it goes all the way back down, pretty fast, but not
  slamming"):** after the brake the motors drive the arm down: fast high up (`RETURN_POWER` 0.5), slower near rest
  (power = `RETURN_KP` x angle, never under `RETURN_MIN_POWER` 0.15 so friction cannot stop it), no push in the last
  `SLOW_ZONE_DEG` (40) while it comes down faster than `SLOW_ZONE_MAX_RPM` (60), motors off at `READY_DEG` (3).
  `RETURN_MAX_MS` (1500) backup. The shot counts as over only when the arm is down: R1 and the Auto's next shot wait
  for it. Rest = the lowest angle seen, so every OpMode must start with the arm fully down.
- **Defense (decided 2026-12-19, user):** gamepad 2 Triangle in A. TeleOp raises the catapult to `DEFENSE_DEG` (148,
  the door stop) and holds it there (`HOLD_KP`, `HOLD_MAX_POWER`); pressing again drives it back down through the
  return. No shot while it is up. Cross does the same in "Shooting Bench".
- **Shooting Bench, no automatic return (user, 2026-12-19):** in the Bench the arm stays where the brake leaves it, to
  see where it stops. Circle (and D-pad left / right) first drives it back down to rest, then shoots; if it does not
  get down within `RETURN_MAX_MS`, the shot is cancelled. A. TeleOp and the Autos keep the automatic return.
- **Door stop and a smooth return (decided 2026-12-19, user):** the arm may hit the door stop: "we don't want the
  braking to ever impact the shot, and the door stop is there for a reason". RELEASE_DEG stays where the throw is
  best; the brake softens what reaches the door stop (148 deg; a run that read 133 had started with the arm not fully
  down, user 2026-12-19). The
  return glides the arm to rest in `RETURN_TIME_MS` (600; user: 0.5 to 0.75 s, "not a frightening split second"),
  slow at the start and the end, the motors keeping the arm on a moving target angle (`RETURN_KP` 0.03,
  `RETURN_MAX_POWER` 0.6). Replaces the power-by-angle return and its push-up catch (jerky in the logs).
  `HOLD_KP` raised to 0.02 (the hold sagged 18 deg).
- **Settle at the end of every return (decided 2026-12-19, user):** after the glide the motors press the arm down
  gently (`SETTLE_POWER` 0.1 for `SETTLE_MS` 200), so an arm not fully down (friction, or not put down before the
  start, which makes every angle read low) settles and the real rest is found. In the Bench, Circle always goes
  through it first, even when the arm reads down.
- **Tuning priority (user, 2026-12-19): "all that matters is the ball leaving the benne with enough speed".** The
  brake is not tuned for itself: `RELEASE_DEG` is raised until the throw stops improving (the balls have left), and
  may be set a few deg past that point so the push never ends before they leave. The only limit is safety: the arm
  must stay clear of the Limelight bar (the Bench warns within 20 deg).
  **`RELEASE_DEG` set to 148, the door stop (user, 2026-12-19):** the balls leave before it. Known: the push really
  ends 10-15 deg after the setting (one loop plus the commands' delay); if the arm cannot reach 148 on the new 0,
  the push ends on `MAX_PUSH_MS` (220) with the arm against the door stop at full power. Watch "Arm went up to" and
  "by MAX TIME" in the Bench report; re-measure the door stop from the new 0.
- **Brake end by angle (decided 2026-12-19, user, after the homing Bench logs):** the brake ends once the arm is
  `BRAKE_END_DROP_DEG` (2) below its highest angle of the shot: the gear slack freezes the readings (speed about 0)
  while a real stop or bounce makes the angle drop. Replaces "ends on a slow speed reading". The Bench now uses bulk
  reads (loop 11-17 ms without them, with the rest switches read every loop).
- **Homing on the rest switches, replaces the next bullet (decided 2026-12-19, user):** the switches are only for
  zeroing the encoders. The rubber at the bottom pushes the arm back up, so a switch reads open with the arm simply
  lying down: to reach them the motors press down a little (`HOME_POWER` 0.2) until one clicks; that spot is saved as
  0 and the motors hold the arm at 0 (`REST_KP` 0.03, at most `REST_MAX_POWER` 0.3). This homing runs at INIT (A.
  TeleOp, both shooting Autos, the Bench) and after every shot (glide down, then homing). READY = homed and held at 0.
  No click within `HOME_MAX_MS` (1500): it holds where it is and says so.
- *(Replaced the same day by the bullet above)* **The rest switches back in use (decided 2026-12-19, user):** the two switches the arm presses at rest
  (`restSwitchLeft`, `restSwitchRight`, still wired; unused since arming was removed). (A) While one is pressed,
  that position is 0 deg: the encoders are zeroed in software, also at INIT if the arm is already on one. (B) The
  return ends when a switch clicks (after the glide it pulls at `SETTLE_POWER` until one does), replacing the timed
  0.2 s press; READY in the Bench = a switch pressed. The lowest position seen is only a backup until a switch has
  been seen. Polarity: `SWITCH_PRESSED_WHEN_HIGH` false, as in the old arming code.
- **Bench Circle: two presses, never both at once (user, 2026-12-19, replaces "Circle brings down then shoots"):**
  Circle with the arm not down and settled since the start only brings it down; once the screen says READY, the next
  Circle shoots. Same for D-pad left / right.
- **Less bounce after the shot (decided 2026-12-19, user):** the brake ends as soon as the arm stops going up (after
  `BRAKE_MIN_MS` 30), so it no longer pulls the arm off the door stop; in the Bench the hold presses the arm gently
  on the door stop (`STOP_PRESS_DEG`). A pad of rubber or foam on the door stop would absorb the spring-back: the
  builders' call.
- **Never leave the arm off up high (2026-12-19, user, after the Bench logs in docs/NOTES.md):** past about 150 deg
  gravity pulls it onto the Limelight bar. The brake lasts at least `BRAKE_MIN_MS` and ends on two slow readings in a
  row (the gear slack fooled it); in the Bench the motors hold the arm where it stopped; the return pushes up near
  rest if the arm comes down too fast; a shot waits until the arm is down and still. In the Bench, Circle alone
  tests a shot (user check, 2026-12-19).
- **Motor directions checked on the robot (user, 2026-12-19, "Catapult Motor Directions"):** left 1 (Square)
  reversed, left 2 (Cross) reversed, right (Circle) normal. Same as the code (`LEFT_REVERSED` true,
  `LEFT_2_REVERSED` true, `RIGHT_REVERSED` false): nothing to change.
- **Tuning (piece 20):** in "Shooting Bench", `POWER` (1 now) and `SHOOT_TIME_MS` (180 now) in Panels; nothing
  checks where the arm is, so too long a push drives the motors into the end stop. Copy the good values into
  `Shooting.java` (Panels values are lost on the next deploy).
- **Branch plan (user, 2026-12-19):** tune on `new-catapult`. When tuning is done, open the PR, merge it and close
  the branch; later work starts on a new branch from an up-to-date `master`.
- **Autos:** only the first shot can work if the catapult does not come back down by itself in time.

## The shot table (piece 21, decided 2026-12-19, user, on the way to the airport)

- **What:** for each distance to our HIVE's centre, the catapult push power that scores from there. A. TeleOp's R1
  uses it when it has rows and the position is trusted (else `POWER`); `MainTeleOp.USE_SHOT_TABLE` turns it off.
- **Distance from the robot's position** (Pinpoint corrected by the tags); the tuner also shows the tags-only
  distance as a cross-check (user: "we can even double check with the limelight").
- **One setting per row: the power** (user, 2026-12-19, replaces "the release angle" chosen earlier the same day):
  the benne stays level, so the balls leave by themselves once fast enough; the speed is the knob, and braking before
  they leave would throw them messily. `RELEASE_DEG` stays 148. Each row keeps the battery voltage it was found at, and
  a shot asks for the same motor voltage (power x row volts / volts now, at most 1). The Driver Hub says when the
  battery is too low for a row's full push.
- **Saved in a file on the robot** (`/sdcard/FIRST/biobuzz/shottable.csv`, previous version kept), filled in by the
  tuners with "Shot Table Tuner" while the user is away.
- The Autos keep `RELEASE_DEG` for now (fixed shoot spots).

## Open questions

- Catapult: after a shot, is gravity enough to bring it down, or should the motors give a small push down? (2026-12-19)
  **Answered 2026-12-19: the motors drive it all the way down** (see "The three-motor catapult").

- Shooting safety, TeleOp with no Auto before it (position unknown until a tag is seen): block shooting, or allow
  it with a warning? The user decides by 2026-11-29.
- Confirm the "telling when a HIVE has finished tipping" idea above once we see real readings.
- Where to mount the Limelight (it must look up at the tags). Angle: start at 45º (see Decisions).

## Set aside

- **Piece 10, FLOWER pickup and a second shot in the far-start Auto, set aside 2026-12-03.** Why: the user, "we don't
  do flower, just park". The unfinished work stays on branch `feat/auto1-flower` (old robot numbers, 37 commits
  behind `master` on 2026-12-19; old arming catapult) in case it comes back. Confirmed set aside 2026-12-19 (user).
- **Protecting against a wrong SHARE press (refuse it when the tags disagree, or re-check after it), set aside
  2026-11-30.** Why: the user chose to train the drivers instead (press SHARE only when the robot faces away from
  them; robot-centric with Triangle means they rarely need it). May come back if it happens in a match.
  **Came back the same day, in another form (user):** "the camera can override SHARE if it sees tags; SHARE is mostly
  for when there is no camera". Built on `comp/week1`: a heading told by a driver (SHARE, or the D-pad at INIT) is
  checked once by the tags (3 agreeing pictures) and replaced, with the whole pose, if they disagree by more than
  `TagLocalizer.DRIVER_HEADING_OVERRIDE_DEG` (20); without the camera it simply stays. Refusing SHARE stays set aside.

- **Go shoot speed chosen from the trip's length (1.5 x distance, 15 to 50 in/s), set aside 2026-11-30.** Why: tried on
  the robot, "too sluggish" (user); Pedro already brakes by itself and short trips never reach top speed.

- **Wall angle from the two back sensors, checked against the Pinpoint heading (Driver Hub warning only), set aside
  2026-11-28.** Why: the user said "not now", to keep piece 11 smaller. It could spot a bad heading later.

- **Position correction from tags (piece 4), postponed 2026-11-01, REINSTATED 2026-11-08 (see Decisions).** Why: it needs the full tag map and a
  lot of tuning, and the user is away from the robot for a week. The tag map (piece 2) is built and kept
  (`vision/TagMap.java`, "Tag Map Check") but untested. It may come back if the Pinpoint drifts too much.
- **Position-based aiming (turn toward the HIVE using the Pinpoint position), set aside 2026-11-08.** Why: the
  Limelight is locked in place on the robot, so aiming with it is simpler and needs no start pose. It may
  come back to help when no tag is in view.

(2026-11-14: in the far-start Auto the robot faces the HIVE from the Pinpoint (heading toward the HIVE pivot) while the target cell is not up or its tags are not in view, and uses the Limelight aim only once the cell is up. This is Auto-only; the TeleOp aim stays camera-only. The FLOWER pickup and second shot were taken out for now.)
- **Photon (PhotonFTC), set aside 2026-11-22.** A library that speeds up talking to the hub's motors and sensors.
  Why set aside: it does not touch the Limelight (the cause of our slow loop), it is marked experimental, and nothing
  shows it works with SDK 12. It may come back if the hub reads turn out to be the slow part.
- **FLOWER intake twitch and slow intake, set aside 2026-11-28.** The first idea for piece 12: the intake motor spins
  slowly while the `flowerIntake` servo twitches between two positions around 0.5 (vertical down). Why set aside: the
  user chose the simpler version, a servo with two positions (stowed / FLOWER) switched by one press. It may come back
  if balls do not come out of the FLOWER with the simple version.
