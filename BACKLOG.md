# BACKLOG

## To do at the robot (nothing here has run on the robot yet unless it says so)

- **A far HIVE is read "up" while it is down, and the tags then flip the heading by 180 deg (found 2026-12-05,
  practice mat, blue).** Hive State Test said a red cell was up while it was down. The tag fix placed that HIVE's tags
  on the wrong side and replaced a right D-pad heading by one 180 deg off ("the driver's was 180 deg off", logs
  teleop-1796484090578 and -1796484538513), so all the controls were reversed. Likely cause: up/down comes from the tag
  height, computed with the camera tilt (37 deg) and height (12.5 in.); a small tilt error grows with distance, so the
  far HIVE is misread (or the practice HIVE is not built to the official heights). **Done for the competition
  (2026-12-05, user): in A. TeleOp the tags nudge x and y and pull the heading by small steps, but never set or
  replace it in one go** (`TagLocalizer.setHeadingSetAllowed(false)`); the Autos keep their fix. The cause turned out
  to be the practice mat's red HIVE with its two tag groups swapped (the manual matches our code).
  To do after: measure the tilt with Hive State Test (a down cell should read about 23 in. above the camera, an up
  one about 37, at every distance); use only near tags for up/down and the position fix; then turn the TeleOp fix
  (and piece 19's heading pull) back on.
- **Log the alliance in the TeleOp log (found 2026-12-05).** The `teleop-*.csv` has no alliance column, so a blue
  run cannot be told from a red one afterwards.
- **Go shoot is rough (user, 2026-11-30, "maybe a PID would be nice, just maybe").** It drives at full speed and,
  pressed again at the spot, jolts each time. Cause: every press builds a new Pedro path from where the robot is;
  near the spot that path is tiny but still starts at full power; the "skip" distance is only 0.5 in. Ideas: skip
  the path within about 2 in. and 5 deg of the spot (only aim); a go-shoot speed limit (a setting); hold the spot
  at the end (Pedro's hold) so a push does not move it.
- **SHARE (reset heading) pressed at the wrong moment breaks the wall safety and go shoot (found 2026-11-30).** Why:
  SHARE tells the robot "I face away from the driver"; pressed while facing elsewhere, the heading is wrong, then the
  tags put x and y in the wrong place and the safety can show a wrong OK (the user did it in test 3 to drive).
  Ideas for the combined build: once the tags have set the heading (piece 13), check a SHARE press against what the
  tags say and refuse it (rumble) if they disagree by a lot; or after SHARE, mark the position unknown until a tag
  confirms. With piece 13's robot-centric mode, drivers may not need SHARE as much.
  **Decided 2026-11-30 (user): no code change, train the drivers** (see PLAN.md, Set aside).
- **Check the far-start Auto's blue start pose (found 2026-11-29).** The code's blue start is (82.125, 7.75, 90):
  back on the audience wall, blue half, left side 2 in. from the centre line (the red far start turned 180 deg).
  The user, about that spot: "we never start there". If the team's real blue start is elsewhere, the Auto's poses
  are wrong for blue. Ask where the robot really starts on each alliance before testing the Auto (piece 11 test 9).
  **Closed the same day:** the user does start there ("I lied"), and the team now has a new Auto, so the far-start
  Auto's start is not a worry. To ask: where the new Auto lives (branch, who wrote it) before the competition build.
- **Far-start Auto speed limits are from the old robot (found 2026-11-29).** `MAX_SPEED_IN_PER_S` 40 was "about 60%
  of the top speed" (68.7 in/s); the new robot's top speed is 49.2, so 40 is now about 80%, and `PARK_SPEED_IN_PER_S`
  50 is above the top speed (no limit in practice). Why it matters: the 40 was chosen so the odometry pods do not
  lift on hard direction changes. Decide new values when the Auto is tested on the new robot (test 9 of piece 11).
  Update 2026-11-29: after the second Foresight run the top speed is 69.7 in/s (old robot 68.7), so 40 is about 57%
  again, as on the old robot, and the park's 50 is a real limit again. Still to confirm in the Auto test.
- **Measure the TeleOp start spot** and set `TELEOP_START_ENABLED`, `TELEOP_START_X_IN`, `TELEOP_START_Y_IN` and
  `TELEOP_START_HEADING_DEG` in `TagLocalizer`'s settings (they are placeholders, option off). Added 2026-11-08.
- **On the final robot:** (2026-11-29: the camera mount is measured and checked, 6.5 / 0 / 12.5 in. / 37 deg; still
  open: the aim gains in `HiveAim`) measure the Limelight's camera offsets from the robot's reference point (now 6 in. forward,
  0 left in `TagLocalizer`) and its real tilt and height and set `Hives.CAMERA_TILT_DEG` and
  `Hives.CAMERA_HEIGHT_IN` (now 35 deg and 14 in. on the test setup; 35 confirmed by the user 2026-11-22, the 28 of
  2026-11-08 is older). The 6 / 0 offsets were measured 2026-11-14 from the Pinpoint's tracked point BEFORE the pod
  offsets changed (2026-11-15 and 11-21; the tracked point is now 12 in. behind the front edge, middle sideways), so
  they are out of date even on the test robot and may explain part of the tag position error (phase 1 review); tune the aim in `HiveAim` (turn strength,
  maximum and minimum power, tolerance, launcher offset). Added 2026-11-08.
  2026-11-28 (user): the tilt was measured **from the horizontal**, as the code wants (0 = camera looking level,
  positive = looking up), so 35 stays. When measuring on the final robot, measure from the horizontal again (from a
  vertical line, the code value would be 90 minus the angle).
- **Test piece 13, TeleOp drive modes and start heading** (branch `feat/drive-modes`, built 2026-11-28, compiles, never
  run; the robot is still being built). Full install from the branch, restart the app first so no Auto pose is kept.
  The steps are in briefs/phase1-piece13.md ("How the user tests it"): D-pad start (robot facing your left, D-pad
  Left, stick forward = away from you); Triangle toggle; no D-pad: robot-centric until a settled HIVE's tags set the
  heading ("Heading: from the tags"), then field-centric by itself; both alliances; after the far-start Auto; SHARE.
  `RED_DRIVER_FORWARD_DEG` is still unmeasured, so check forward is really away from the drivers. Added 2026-11-28.
- **Fill in the Limelight's USB port** in the "Wiring" table of TeamCode/README.md (still `?`). Added 2026-11-01.
- **On the final robot: retune the far-start Auto** (start pose, tracked point, pod offsets, speed limits, park
  spot, aim gains) and decide whether the tag position fix can be switched back on. Added 2026-11-22.
- **Measure the Auto's loop time with the tag correction on.** Re-run "A. Auto: far start" with
  `TagLocalizer.ENABLED` on (and `USE_TAG_POSITION_FIX` on) and check `loop_ms` in the log. Why: no Auto log has it
  since the 2026-11-22 fix (software x/y shift instead of writing to the Pinpoint): the 5 Auto runs after the fix
  (2026-11-22 from 14:33) all had the correction off (`loc_status` "waiting for a picture" on every row). The
  "8 ms standing, 14 ms driving" in CLAUDE.md comes from Loop Check, not from the Auto with the correction running.
  Found 2026-11-27 while making portfolio graphs from the 48 logs pulled from the robot.
  In the same run, compare the gap between the tag position and the odometry with the old numbers in docs/NOTES.md
  (0.2 in. stopped, 1.2 in. moving, measured before the fix, so the true gap may be bigger).

## From the phase 1 review, 2026-11-22 (could improve; see docs/reviews/phase-1.md)
- Tag fix: one switch for TeleOp and Auto (TeleOp still has it on with the taped camera, the Auto has it off).
- Far-start Auto builds its own subsystems and sets bulk reads itself; on the final robot use `new Robot(hardwareMap)`.
- On time-out, `AimAndWaitForCell` counts "cell up but not aimed" as a success and shoots: ask the user if that is wanted.
- The Auto's speed limit lives in shared Pedro settings: a crash in the Auto leaves the next OpMode slow until restart.
- Turn the scratch checks of `HiveLogic`, `AimLogic`, `LocalizerLogic`, `TagMap` into small automatic tests.
- Tidy docs: PROGRESS.md title, AUTO-HANDOVER (tilt, "nudges the Pinpoint"), the old NOTES lesson about the camera,
  the IMG_4942.MOV line.
- `ShootingTest` (co-coder): POWER 1.5 is above 1, and it uses `hardwareMap` in the OpMode; the real shooter should be a subsystem.

## Later

- **The catapult pushes down at `ARM_POWER` (0.75) for as long as it is armed (teammate's change, 2026-12-02;
  noted 2026-12-03).** In INIT that can be minutes while the robot waits on the field before a match: a stalled
  motor at 0.75 heats up and drains the battery. Ideas: a lower holding power once the switch is pressed, or push
  only when the switch is released. Ask the teammate why it pushes (the arm lifting off the switch?) and check the
  motors' temperature after a long INIT.
- **Shot force by distance to the HIVE (user, 2026-12-01: after the competition).** Today every catapult shot is
  the same (`Shooting.POWER` for `SHOOT_TIME_MS`), which suits go shoot (always the same spot, 12 in. off the wall)
  but not shots from elsewhere. Idea: a "distance → power" table filled in by shooting from 3 or 4 distances on the
  field; the robot knows its distance to the HIVE from the Pinpoint and the tags. Needs field time to fill in.
- **Add the right distance sensor back (user, 2026-11-29: crunch time, later).** The hub could not talk to it on the
  Control Hub's I2C bus 2 ("Error communicating", 240 ms per read). First: restart with it plugged in, check the
  socket label, swap cables with the left one. Then put its line back in `res/xml/biobuzz_robot.xml` (the comment
  there has it). With both sensors, the sensors can also allow a shot when the position is unknown.

- **Go shoot: steer around fixed field obstacles (the HIVE feet) (user, 2026-11-30), if there is time.** Why: Pedro
  drives a straight line to the spot, and sometimes that line goes through a HIVE foot. Not urgent: L1 is mostly
  used close to the spot. Idea: a list of fixed obstacles (they never move) and a path that bends around them
  (a curve through a waypoint) when the straight line crosses one.
- **Merge `MainTeleOp.java` by hand (2026-11-28).** Piece 12 (`feat/flower-intake`, Square = FLOWER servo, stow at
  INIT, "Flower intake" telemetry line) and piece 13 (`feat/drive-modes`, drive modes and start heading) both change
  it. When the branches are combined, keep both sets of changes. Piece 11 (`feat/shot-safety`) changes it too.

- **Ask whether `master` should be merged into `feat/outtake-test`, `movement-testing` or `shooting-test`** (old,
  October, maybe teammates'). Why: they still use A/B/X/Y and would fail the new Build check in a PR. Added 2026-11-22.

- **Far-start Auto (Auto 1) is not finished (user, 2026-11-22):** if we shoot early enough, go get more balls from
  the FLOWER, then either shoot again and PARK if there is time, or PARK with the balls loaded for TELEOP. This is
  the FLOWER pickup and second shot of the original brief (taken out 2026-11-21 to get the park right). Needs a
  "how much time is left?" choice. Then the user's Autos 2 and 3 (docs/AUTO-PLANNING-NOTES.md). The user has
  two other Autos, not three.

## Done

- 2026-11-30: **piece 11, back-wall shooting safety and go shoot**, tested on the new robot (all tests but 9, the
  old Auto, replaced by the teammate's new Auto). Commit "Phase 1, piece 11: back-wall shooting safety, go shoot,
  and the new robot set up". Closes these backlog items: the back-wall safety itself (2026-11-28), the back distance
  sensor (left one in use, right one later, see "Later"), the new robot's measurements (tracked point at the plate
  centre, pods, Pedro AutoTune twice, camera), and dropping a sensor after one slow read.

- 2026-11-22: piece 9, PlayStation button names (Cross, Circle, Square, Triangle) in the code, Driver Hub text
  and docs, plus a Build check that refuses A/B/X/Y (commit "Phase 1, piece 9: PlayStation button names").

- 2026-11-22: piece 8, fixes from the phase 1 review: park by the match clock (wait for the tip until 26 s, late
  park at full speed, stop at 29.5 s), "A. Auto" moved to Test as "Old Auto (placeholder)", alliance warning with RED
  by default everywhere, tilt 35 and the stale camera offset written down. Tested on the test robot.

- 2026-11-22: piece 7, loop time with the camera on: the real cause of the slow loop and of the 15 to 20 deg park
  was the tag fix writing to the Pinpoint; fixed with a software shift. Loop Check tool, ask rate 50, park 50 in/s
  with the camera on, "works very well" (user). The 2026-11-22 entries at the end are its history.

- 2026-11-22: piece 6, far-start Auto, closed on the test robot: 8 in. ahead, wait for the HIVE, shoot
  (placeholder), park parallel in the LOADING ZONE; the Limelight stops before the park. The 2026-11-14 to 11-22
  entries below are its test history.

- 2026-11-14: "Localization Test" run on the test robot: the 14 in. fake bump is fixed in a split second, driving,
  unknown start, HIVE moving and covered camera all work (piece 4). Camera offset measured: 6 in. forward, 0 left.
- 2026-11-01 to 11-08: Limelight set up (pipeline Marker Size 82.55 mm, name `limelight`), "Vision Test" run:
  distances spot on (piece 1, `c0098fc`).
- 2026-11-08: "Tag Map Check" run on the rebuilt rig: all clusters and both HIVE positions agree to about 1 to
  3 in. (piece 2, `5e42042`). The EULER_ZYX and IDS_LEFT_TO_RIGHT switches did not need changing.
- 2026-11-08: Limelight tilt measured on the test setup: about 28 deg, height 14 in.; the 45 deg idea is dropped
  for now (final robot: measure again).
- 2026-11-08: "Hive State Test" and "Aim Test" run on the test robot (pieces 3 and 5, `25f329f`, `d05ea99`).

## Found at HQ, 2026-11-08 ("Hive State Test"): not reproduced, closed 2026-11-08

The user could not recreate it and a later check from the blue side was fully correct. Kept in case it comes back.

- **Works well in general** (user: "pretty good"), but when the robot is at the SIDE of the HIVE and many tags
  are in view, a cell that is really down can be shown as UP. Cause not known yet. To get from the user when
  it happens: the per-cluster lines (height, angle, number of tags), the rule line, and the camera tilt and
  height settings used. Ideas: (1) wrong camera tilt setting hurts most when the two cells are at different
  distances; (2) a cluster with only 1 or 2 tags in view cannot reject a bad tag; (3) tags seen very obliquely
  have worse angle readings. Possible fixes: require at least 2 tags per cluster, or a spread check; or choose
  the HIVE state whose predicted tag positions agree best with each other (needs `TagMap`, no camera tilt,
  and Pinpoint can be a second check).

## Idea from the user, 2026-11-08 (while testing "Aim Test")

- **Aim even when the target's tags are not in view.** Sometimes the camera sees AprilTags (another cell, the
  other HIVE) and could tell its own heading and position, but the robot does not turn because it does not
  see its target tags. Why: piece 5 only uses the target cell's tags (camera only, by decision). Options:
  (A, cheap, no map) while the target's tags are out of view, turn toward any other tag of our HIVE as a
  rough aim, then the fine aim takes over (needs a switch with a little hysteresis so it does not jump
  between cells); (B, bigger) use the tag map to work out the camera's heading and position from any tag in
  view, then turn toward the target by position (needs the tag map confirmed on the rebuilt rig).

## Idea from the user, 2026-11-08: pair the Pinpoint and the Limelight

- The Pinpoint gives the quadrant the robot is in, so we know which AprilTags to expect in view. Use it to
  sanity-check tag readings (a tag the robot should not see from here, or a position far from the Pinpoint's,
  is probably wrong), and later to help aim when the target tags are out of view. Belongs with the postponed
  piece 4 (position correction) and the "aim when the target is out of view" idea above.

## From the coach, 2026-11-14 (planning, nothing decided yet)

- **Limelight on a servo.** Lets us change the camera angle: look for balls on the floor, or turn toward AprilTags
  that are not otherwise in view. Affects: `Hives.CAMERA_TILT_DEG` (becomes the servo's angle, not a constant),
  `TagLocalizer` camera offsets, the aim, `HardwareNames` + README wiring (a servo), a new subsystem (name to
  decide), and the Limelight pipeline for balls.
- **Plan several Autos, and when to get balls**: from the FLOWERS, or from the human player. Look first at the
  branch the co-coder started the week before (they are away): it may show the auto paths they planned.
- (Looked at on 2026-11-14, see docs/AUTO-PLANNING-NOTES.md: no match Auto paths found; two overlapping shooter efforts,
  `Outtake` and `ShootingTest`, to reconcile.)
- **Bring the co-coder's branch up to date with `master`** (to get what PR #8 adds) once it is merged; how to
  do it (rebase or merge) to be decided with the user and the co-coder, since it is their branch.

## 2026-11-14: from testing the far-start Auto on the test robot
- The robot shakes while waiting at the shoot spot (aim chasing flickering tags is the main suspect; turning is now
  only allowed once the target cell is up). To confirm with the log (`/sdcard/FIRST/biobuzz/farstart-*.csv`).
- It took 4 to 5 s to notice the HIVE was up before shooting (suspect: "aimed" needs 1.5 deg for 200 ms in a row; check the
  log). Tags may also be out of the camera's view when too close to the HIVE (shoot spot moved back to 12 in. from the wall).
- The FLOWER pickup and the second shot were removed from the far-start Auto for now (routes kept in
  docs/AUTO-PLANNING-NOTES.md: FLOWER (47, 129) red, curve controls (43.9, 126.7) and (43.9, 126.5)). Put them back after the first part works.

## 2026-11-15: far-start Auto, second and third tests (user measured the real positions)
- Real start (60.5, 135) vs believed (60, 133); real end about (8, 124), stopped by the wall, vs believed (14.6, 118.3).
  The tags' y at the shoot spot (126.3) matched the real y; their x was about 3 in. off. The park leg went about
  7 degrees clockwise of what the believed heading says: the same size as the 6 deg aim error. So the robot was
  probably placed about 7 deg crooked, and the Pinpoint heading (set to 270) did not know.
- Idea: after the camera aim succeeds, set the Pinpoint heading from the position and the HIVE direction, so a
  crooked start is fixed (the localizer already measures a heading disagreement, now in the log).
- The Limelight is held with duct tape and may be tilted a bit (roll/yaw): it biases the aim and the tag position.
  Re-measure on the final robot; `HiveAim.AIM_OFFSET_DEG` can absorb a constant yaw bias.
- The user does not want to be asked to change Panels values: put defaults in the code.

## 2026-11-15: far-start Auto, fourth test
- Target cell stayed MOVING for 8 s with its tags in view: the angle estimate flips between about 30 and 41-42 deg
  (limit was 30 +/- 12) while the height is steady at 37.6 in. Tolerance widened to 20 in `Hives`. Cause is probably
  tag pose ambiguity (camera almost face-on to the tags from this spot) and the taped camera. Watch the TeleOp Hive State Test.
- The robot believed it parked at (14.3, 118) in two runs, but physically hit the red wall (centre at most 8 in. from the
  wall): the Pinpoint seems to under-report x travel by about 10 to 15% on this test robot (last year's robot; the
  Pedro/Pinpoint constants may not be for it). To check: push it 48 in. along a tape measure in Pedro's Localization Test.
- The tag correction also applies while the robot drives and turns at the start of parking: consider freezing it
  during path following if jumps appear in the log.

## 2026-11-15: Odometry Check result
- Pushed by hand 48 in. forward and 48 in. left: the Pinpoint reads 100% both ways. So the straight-line scale is fine, and
  the park miss (believed x 14.4, physically at the wall, at most 8 in.) comes from something else. Suspects: the tag
  correction pushed x by about 3.5 in. away from the wall (the taped camera biases tag x); the pod offsets
  (`xPodOffset`, `yPodOffset` in `pedro/Constants.java`) if wrong would show when the robot turns 90 deg while driving
  (the park path does). To check: the spin test in Odometry Check (one full turn in place, position should not move).

## 2026-11-15: Pinpoint tracked point moved to the turning centre (placeholder until checked)
- Spin test (half turn in place, 3 takes, both directions): the Pinpoint's tracked point sat about 2 in. behind and 2.6 in.
  left of the robot's turning centre. Pod offsets changed in `pedro/Constants.java`: xPodOffset 0.765 -> 3.37,
  yPodOffset -4.43 -> -6.33 (old values kept here in case the signs are wrong). Verify with Odometry Check: a half turn
  in place should now read about 0 forward and left.
- Still unexplained: about 4 in. of the x miss at the red wall.

## 2026-11-15: park measured at the wall
- With the new pod offsets the Auto ran end to end (shot at 2.9 s, parked, done at 9.5 s) but ground against the wall for the whole
  5 s path timeout: believed pose (16.9, 118.3, 188 deg) with the front touching the wall (centre about 9 in. from the wall).
  So the Pinpoint's point is about 17 in. from the front edge when driving, but the robot's centre is about 9 in. from it:
  unexplained (hand pushes read 100%). Park target is now calibrated from this: edge gap 3 + 17 = 20 in. (red x = 20,
  blue x = 124); `docs/paths/far-start-*.pp.json` updated. Odometry Check after the offset change not yet reported.

## 2026-11-21: park after the new pod offsets
- Run with `ROBOT_HALF_LENGTH_IN = 17` and the new pod offsets: the robot believed its front edge was 3 in. from the wall but really stopped about 12 in. away (front-left corner inside the zone). The 17 was measured with the OLD offsets; the tracked point is now close to the centre (about 9 in. from the front). Set to 9 (red park x = 12, blue x = 132). Not tested yet.
- The half-turn spin test with the new offsets is still not reported (a 360 turn cannot show the offset; only a 180 can).

## 2026-11-21 (later): park with 9 in. ground on the wall
- With `ROBOT_HALF_LENGTH_IN = 9` (red x = 12) the robot stopped at believed x 15.4 against the wall and pushed until the timeout. Back to 17 (x = 20). Real park position changes by about 6 in. between runs (hand placement of the start, tag corrections): an idea is a more repeatable start spot, or ending the park when the robot stops moving.
- Half-turn spin test: old offsets (0.77 / -4.43): forward about 4, left about -5.2; offsets 3.37 / -6.33: forward -1.6, left 4.1 (179 deg turn). Interpolated to xPod 2.3, yPod -5.8. To check: a 180 turn should give about 0 and 0.

## 2026-11-21: measured start spot
- Robot is 16.5 in. wide x 17 in. long. Start: back against the far wall, left edge 2 in. from the centre line. Red centre (61.75, 135.5, 270), blue (82.25, 8.5, 90): set in `FarStartAuto.START` (was 60, 133). Assumes the Pinpoint's point is at the centre.
- After the 8 in. drive the Pinpoint says y = 125 but the tags pull it to 117 to 121: the tags say the robot is 5 to 7 in. closer to the HIVE. Suspect the taped Limelight (tilt, offsets). Not solved.

## 2026-11-21: tags moved the position wrong, switched off in the Auto
- Spin test with offsets 2.3 / -5.8 (179 deg turn): forward 0.1, left 1.3. Offsets are good.
- The last two Auto runs: believed end (18.6, 117.9, 180) = the target, but the robot really ended in the far corner past the park zone and not parallel to the wall. In both logs the tags put the robot at y 121 to 123 at the shoot spot where odometry says about 127.5 (5 in. closer to the HIVE), and the tag heading differs from the Pinpoint's by 3 to 4.5 deg. Tags are wrong (taped camera: tilt, yaw or offsets). Park uses fixed field coordinates, so a y error goes straight to the park.
- `FarStartAuto.USE_TAG_POSITION_FIX = false` (the camera still does up-detection and aim). Turn on again once the camera is mounted and measured. Not tested yet.

## 2026-11-21: Auto position is off while driving, pods suspected
- Two runs without tag correction: Pinpoint believed the end at x 17.6 / 18.2 (= target), real front edge 1 to 2 in. from the wall, so the centre about 10 in. from the wall: about 8 in. more than believed. Robot also ends not parallel and too far toward the far side. Shoot spot: believed y 122.6 to 123.5 where 127.5 was commanded (5 in. overshoot).
- User saw: the robot "flies" to the start spot and then reverses and jumps a bit. Suspect the odometry pods lose contact (or slip) under hard acceleration and braking; hand pushes read 100% and the spin test is good, so the Pinpoint itself is fine.
- Pedro 3 Foresight has `maxVelocityConstraint`, `maxAccelerationConstraint`, `maxDecelerationConstraint`, `maxPathSpeed` (not set in `pedro/Constants.java`, units not checked yet): a way to slow the Auto down.
- The target cell read MOVING for 7 s in one run (both red cells), UP in the next. The log now has hive_rule, far_info, aud_info to see why if it comes back.
- Test to do: Odometry Check, drive 48 in. by tape at full speed forward and left, compare with half speed.

## 2026-11-21: where the Pinpoint's tracked point is on the robot
- Pedro and the Pinpoint are accurate to 0.2 in. on straight 48 in. lines (Path Check A and B), and the heading is right under power (quarter turns 89.8 and 88.8 deg). The first Auto leg really moves a bit over a foot (8 in. commanded), as the Pinpoint says.
- Path Check Y (44 in. to the right while turning -88): screen forward 0, left -44.1, turned -88; the middle of the robot moved 47 to 48 in. and ended about 3 in. behind the mark. So the tracked point is about 3.4 in. BEHIND the middle: 12 in. from the front edge, 5.1 in. from the back edge. Before, the code assumed the middle.
- `FarStartAuto.START` y now 5.1 (blue; red 138.9) and the park target believed x = 17 red / 127 blue (gap 5 + 12). Not tested.
- Still unexplained: the real end of the park leg was far from the believed one (about 17 in. toward the far wall, heavy angle). Wait for the next run with the corrected start.

## 2026-11-21: video of the old-code run (IMG_4942.MOV at the repo root, delete when the branch is done)
- The run was the OLD code (START y 135.5, park x 20): the hot reload failed with "adb device offline". Logs farstart-1795293526030 and -1795293583192 in `biobuzz/`.
- Video: leg 1 moves the robot forward about a foot (matches the Pinpoint). In the park leg the robot goes toward the red wall AND back toward the far wall, and ends pressed against both walls near the far corner, turned a little, with the red tape of the LOADING ZONE in front of it, not under it. The Pinpoint believes y 118 (26 in. from the far wall) while it moves toward the far wall.
- Moved the project folder to /Users/raphaeldavy1/Documents/StudioProjects/biobuzz (2026-11-21).

## 2026-11-21: the real LOADING ZONE and the park target
- Measured by tape: the horizontal tape is 22.5 in. from the far wall, the vertical tape is 14.75 in. from the red wall and 24 in. long. So the zone is 14.75 in. deep (not 11) and covers red y = 97.5 to 121.5 (blue y = 22.5 to 46.5), centre 109.5. A 17 in. long robot with its front at the wall sticks out 2.25 in.
- Last two runs ended in the far corner, outside the zone (video IMG_4943.MOV): real y about 16 in. more than the Pinpoint's 118. Park y now = zone centre + 16 (settings `ZONE_CENTRE_Y_IN`, `PARK_Y_ERROR_IN`): red believed 93.5, blue 50.5. Not tested. The 16 in. is a guess from the video: measure the real end (far wall to the robot's side edge, red wall to the front edge) and correct. The cause of the y error is still unknown.

## 2026-11-21: the park path ended a third of the way
- Log farstart-1795295343911: the park path (from (60.2, 128.6) to (17, 93.5)) ended after 1.0 s at (49.2, 119.4) while the robot was still at 25 in/s; the robot coasted to (46.6, 116.4) and stopped. `FollowPathCommand` ends when `follower.isBusy()` turns false; Pedro's end conditions (defaults: within 2.5% of the path end for 100 ms, or heading/position/speed all tiny) should not be true there. Cause unknown.
- Workaround: the park is now up to three drives from wherever the robot is, skipped when within `PARK_TOLERANCE_IN` (2 in.). The log has a new `follower_busy` column to see when Pedro stops. Not tested.

## 2026-11-21: park with three tries (photo, no log pulled)
- With `PARK_Y_ERROR_IN = 16` and three tries at 40 in/s the robot ended in the square along y (far side about 9 in. inside the tape, middle about 5 in. toward the audience from the square's middle), front against the red wall, turned about 5 deg, and the user says it "bashes" into the zone. Likely: it reaches the wall before the Pinpoint expects and the retry pushes again.
- Changed: y error 10.5 (red believed y 99, blue 45), park speed 20 in/s, retry only if 6 in. or more short. Not tested.
- A 17 in. robot cannot fit in the 14.75 in. deep square: with the front at the wall, 2.25 in. stays out.

## 2026-11-21: two runs were the older code
- Logs farstart-1795295562801 and -1795295898314 have no `follower_busy` column: the robot still had the version with y error 16, one park drive at 40 in/s. The three tries, the slow park and 10.5 never ran (deploy did not go through).
- y: photo of the last run shows the robot centred along the wall with 16; the run before about 5 in. toward the audience. Now 14.
- x: the front hit the red wall when the Pinpoint read x 18.7 and 21.5, so the target x 17 was never reached and the last run pushed for the full 5 s path limit (the grinding). New `PARK_X_ERROR_IN = 8.5`, gap 3: red target x 23.5, blue 120.5. Not tested.

## 2026-11-21: the real cause looks like a heading error in the Auto
- Run farstart-1795296398465 (new code: three tries, 20 in/s, x error 8.5, y error 14): no wall hit, but the park crawled (2 to 4 in/s for 1.5 s) and was cut by the 5 s limit just as it arrived. Now park speed 30 and its own `PARK_TIMEOUT_MS = 7000`.
- The Pinpoint believed the end at (23.0, 95.9) facing 180.0; the photo shows the robot turned about 22 deg, front-left corner near the red wall, its far end past the zone's far tape. A heading error of about 20 deg explains the x and y errors seen all day.
- The heading was accurate in every test (quarter turns, Path Check Y), all of which start at heading 0; the Auto starts at 270. Pedro's PinpointLocalizer writes the start pose straight into the Pinpoint, so a 270 start should be fine. Not explained yet. Next: an overhead video of a full run to compare the real angle with the log over time.
- The x and y "errors" (8.5, 14) are probably symptoms of the heading error: remove them once the heading is fixed.

## 2026-11-21: overhead video IMG_4949.MOV: the heading is lost during the park turn
- Frames vs log (video about 0.8 s ahead): real heading 270 at the start (square), about 266 at the wait, then during the park turn the real heading runs ahead of the Pinpoint's; at the end real about 163 (front edge tilted 17 deg toward the far wall), Pinpoint 186.4, and it stays 186 at rest. So the Pinpoint misses about 20 deg of the park turn.
- Only the Auto turns toward 180 deg, where the heading wraps (+180 = -180); every test started at 0. Path Check now starts at heading 270 (`START_HEADING_DEG`) so Y repeats the Auto's park turn (270 to 182). Not tested.
- That run's park was cut at exactly 5 s (busy still true): the robot may not have had the 7 s park limit and 30 in/s yet.

## 2026-11-21: same moves without the camera are tracked right
- Path Check D-pad up (the Auto's moves, no Limelight, no aim, start at heading 270): Pinpoint forward 38.5, left -40.2, turned -88.9; the real end matches within 1 to 3 in. and the robot was parallel to the red wall. In the Auto the same moves end about 20 deg off.
- Pedro's PinpointLocalizer reads the heading straight from the Pinpoint every loop (no adding up), so the slower Auto loop (44 ms) cannot lose rotation by itself. Nothing in the Auto sets the pose after START.
- TEST SWITCH `FarStartAuto.USE_CAMERA = false` (no Limelight, no aim, a 3 s wait). MUST go back to true after the test.

## 2026-11-21: camera off = parallel and accurate
- `USE_CAMERA = false` run (log farstart-1795299239226, photo): the robot ended parallel; Pinpoint (22.5, 95.2) vs real about (23, 93.5). The first leg was 8.3 in. (with the camera on it overshoots to 11 or 12). So the 20 deg heading error comes from the camera or the aim step.
- Removed the patch offsets `PARK_X_ERROR_IN` / `PARK_Y_ERROR_IN`. Park target from real positions, as the user wants it ("basically touching the wall, far side of the zone"): front 1.5 in. from the red wall (red x 13.5, blue 130.5), side 1.5 in. inside the far tape (red y 111.75, blue 32.25). Valid with the camera off; with the camera on the heading error comes back until it is found. Not tested.
- Next: camera on but no aim step, to split the Limelight running from the aim.

## 2026-11-21: park works (camera off)
- Log farstart-1795299891151 + photo: park took 3.0 s at up to 32 in/s, ended at the target (13.6, 111.6, 180.6) and coasted 1.1 in. more (12.5); photo shows the robot parallel, front at the red wall, fully between the two tapes, far side about 2 in. inside the far tape. What the user asked for.
- Still `USE_CAMERA = false`. Next: find why the camera/aim step breaks the heading.
- 2026-11-21 test 2: `USE_CAMERA = true`, new `USE_AIM = false` (Limelight runs, the aim step is a plain 3 s wait). Both MUST go back to true after the tests.
- 2026-11-21 test 2 result (log farstart-1795300833894): with the Limelight running but no aim, the first leg overshot while still moving at 10 in/s and backed up 5 in. ("forward and back", user), and the park went wrong again: the robot rammed the wall (user stopped it at 8.4 s, believed x 15). So the Limelight running causes it, not the aim step. Suspect a slower loop; the log now has `loop_ms`. Next: one run camera on, one camera off, compare loop_ms.
- 2026-11-21 run A (log farstart-1795301560829, camera on, aim off, park 30 in/s): loop 13 to 20 ms (not slow: loop theory wrong). Photo: only slightly turned, about 5 to 7 in. toward the far wall, front reached the wall at believed x 15.4 (2 in. early) and pushed until the 7 s limit. The aim step in the 20 deg run was gentle (2 deg over a second, no shaking). Both 20 deg runs had the old 20 in/s crawling park. Back to normal (`USE_CAMERA` and `USE_AIM` true) to see if the 20 deg returns with the 30 in/s park; front gap 3.5 in. (red x 15.5, blue 128.5), park limit 4 s.
- 2026-11-21 normal run (camera and aim on, log farstart-1795302012173, photo): 15 to 18 deg turned again, past the far tape; Pinpoint (16.7, 111.9, 182.7). So the aim step is involved (aim off: a couple of degrees). The aim turns only 1.6 deg (gentle); Pedro's manual mode does not touch the localizer. One difference: aim off = Pedro holds the robot after the first leg; aim on = the aim step ended with zero power in manual mode (nothing holds during the shoot). Changed `AimAndWaitForCell.end()` to `follower.hold(pose)`. Not tested. Cause still not proven.
- 2026-11-22 run with the hold fix (log farstart-240423): still 15 to 20 deg off (user), so the hold was not the cause. New clue from the camera: while the robot sits still the camera and Pinpoint headings agree (about 1 deg); in the first second of the park the camera's heading drifts 14 deg away from the Pinpoint's (column heading_disagreement_deg, -1 to -15) while the Pinpoint says it turned only 3 deg. Same pattern in the earlier camera runs (-10, -14). That matches the 15 deg seen in the photos, so the Pinpoint seems to lose heading early in the park move. Nothing in the Auto writes to the Pinpoint (checked). Loop is 20 to 39 ms while tags are in view, 6 to 9 ms when none are. Camera-off runs ended the first leg cleanly (stopped at 130.8); camera-on runs overshoot to 126 to 128 while still moving.
- 2026-11-22 test: new `STOP_CAMERA_BEFORE_PARK = true` in FarStartAuto (the Limelight stops when the park starts; Vision.stop() now also clears the tags). If the park is right, keep it; if still 15 deg off, the harm happens earlier (the first-leg overshoot and lurch). Not tested.
- 2026-11-22 result (log farstart-594571, photo): with the camera stopped before the park, the robot parked PARALLEL, front at the wall. The camera running during the park was the cause of the 15 deg. Pinpoint (14.3, 111.7, 181.3) for target (15.5, 111.75); loop 6 to 17 ms in the park. Keep `STOP_CAMERA_BEFORE_PARK`. Still open: the first leg overshoots with the camera on (believed y 127.5 for 130.9), and the side position in the zone to confirm with the user.
- 2026-11-22 (user: "def note that"): the slow loop with the camera on (20 to 39 ms with tags in view, 6 to 9 ms without) will come back whenever the robot drives with the Limelight running: TeleOp, Autos 2 and 3. Find why and make it lighter. The Far Start Auto avoids it by stopping the camera before the park. The user is happy with where the robot ends in the zone (2026-11-22).
- 2026-11-22 research on the slow loop (no fix yet). How the SDK's Limelight3A works (read from the SDK 12 code): `start()` launches a background thread that asks the camera for `/results` over the network 100 times a second (default poll rate, settable with `setPollRateHz`, 10 ms) and turns the whole JSON answer into an LLResult on that thread; `getLatestResult()` only returns the last one, so our loop does not wait for the camera. Likely cause: that thread steals CPU from the main loop, and the JSON grows with every tag in view (each tag carries several 3D poses and corners), which fits "slow only with tags in view". Our own per-tag work (Hives, aim, the CSV log line, telemetry) adds to it. Nobody online reports this exact FTC case; FRC teams report Limelight JSON parsing causing loop overruns. Ideas, cheapest first: (1) measure which part of the loop costs what; (2) lower the poll rate to the camera's real frame rate (maybe 30 to 50 Hz); (3) in the Limelight pipeline, only keep the tag IDs we use and turn off outputs we do not read; (4) lighter logging and telemetry. Plan it as its own piece.
- 2026-11-22 Loop Check results (log loopcheck-1795375190319): the camera costs almost nothing (camera result 0.1 ms, HIVE check 0.9 ms, camera on/off changes the loop by about 1 ms). Driving a path is what costs: about 13 ms idle and 26 ms driving, with or without the camera. BUT the tool's numbers are doubled: SolversLib's `SubsystemBase` registers every subsystem with the scheduler in its constructor, so Loop Check ran each periodic() twice (once by the scheduler, once by hand). Real: one Pedro update about 5.5 ms idle, 12 ms following a path.
- 2026-11-22 **likely real cause of the 15 to 20 deg park error** (found from the above): because of that auto-registration, `TagLocalizer` ALWAYS ran in the far-start Auto (`USE_TAG_POSITION_FIX = false` only skipped the explicit register) and `TagLocalizer.ENABLED` is true. Every new camera picture it calls `drivetrain.setPose(x + dx, y + dy, current.heading())`, where the heading was read at the start of the loop: while the robot turns, each write puts back a slightly old heading, so the Pinpoint loses a bit of every turn while tags are in view. That matches: error only with the camera running, it grows in the first second of the park turn while tags are in view, and it stops when the camera is stopped. Also affects the TeleOp (localizer on while turning). Not fixed yet: ask the user.
- 2026-11-22 three fixes (not tested on the robot): (1) the tag fix no longer writes to the Pinpoint: new `pedro/ShiftedLocalizer` wraps it and adds an x/y shift in software (`Drivetrain.shiftPosition`), the heading always comes from the Pinpoint; affects the TeleOp too. (2) the far-start Auto unregisters the localizer when `USE_TAG_POSITION_FIX` is false (and the camera subsystems when `USE_CAMERA` is false). (3) Loop Check unregisters its subsystems so each periodic() runs once. Test: far-start Auto with `STOP_CAMERA_BEFORE_PARK = false` (set in code), should park parallel; Loop Check again for the real numbers.
- 2026-11-22 RESULT (logs farstart-1795376021398, loopcheck-1795376086871): with the three fixes and the camera ON during the park, the robot parked parallel and in the zone (user). The tag fix stayed off ("waiting for a picture"), the first leg stopped cleanly at 130.4 (no more overshoot), loop 7 to 19 ms with 5 tags in view. Real Loop Check numbers: 7.9 ms standing, 13.8 ms driving; Pedro + Pinpoint 5.6 / 11.9 ms, camera 0.1, HIVE check 0.9, screen 1.4; camera about 50 frames a second. So the slow loop and the 15 to 20 deg park both came from the tag fix writing to the Pinpoint every picture, not from the camera. Still to check: the tag fix itself (now a software shift) in "Localization Test".
- 2026-11-22 (user): Localization Test re-run with the software shift: the fake bump and the heading both work. Camera stays ON during the park (`STOP_CAMERA_BEFORE_PARK = false`, user). Park speed raised 30 -> 50 in/s for game speed (user: "very cramped up"). Not tested yet.
- 2026-11-22 (user): Limelight ask rate 100 -> 50 a second by default (`Vision.POLL_RATE_HZ`), matching the camera's ~50 pictures a second. Loop Check's D-pad up now cycles 50 / 100 / 30. Not tested yet.

- **Shooting Bench lost its numbers when stopped (2026-12-19, user).** What: the 235 ms shot's speed readout was
  lost when the OpMode was stopped by mistake. Why it matters: the testing over the next two weeks is done by
  non-coders while the user travels. Cause: the readout was on screen only, no file. Fix planned in the handoff work.

- **The catapult arm hits the Limelight holder bar (2026-12-19, user).** What: the arm goes past the door stop and
  slams the bar that holds the Limelight. Why it matters: the camera's measured tilt, height and offsets (the AprilTag
  aiming and position fix depend on them) may have moved. To do: check the camera mount after the catapult tests,
  re-run "Tag Map Check" if in doubt. Cause: the door stop no longer stops the arm.

- **First shot of a match measured from a wrong rest if the catapult is not fully down at INIT** (noted 2026-12-19).
  **Mostly solved 2026-12-19:** the rest switches now zero the angle (also at INIT when the arm is on one). Left: an
  arm not on a switch at INIT still starts from the lowest position seen.
  What: "rest" is the lowest angle seen, so if the arm starts a bit up, the first shot's RELEASE_DEG is reached late
  (about 15 deg in the Bench run that started not fully down). The settle at the end of each return fixes it from the
  second shot on, and in the Bench before every shot. Idea: a short settle press at START in the match OpModes, or a
  pre-match check line. Why: the first Auto shot counts most. Cause: no rest sensor on the catapult.

- **Shot table: distance to our HIVE -> shot settings** (idea, user, 2026-12-19). **Being built as piece 21 (2026-12-19).** What: a table of distances (or
  positions) with the settings that score from there (`POWER`, `RELEASE_DEG`, or a target release speed), the code
  picking or blending the right row from the robot's position (Pinpoint + tags) or the Limelight's distance to the
  HIVE tags. Why: keep the shot tuned wherever the robot shoots from. Notes: the exit angle is fixed by the benne and
  its belt, so only the speed can change; `RELEASE_DEG` is capped by the door stop, so short shots would lower
  `POWER` or `RELEASE_DEG`; the battery changes the speed too (12.4 V about 220 rpm, 12.9 V about 240 at release), so a
  target release speed may hold better than a fixed power. Needs the single-spot shot tuned first.

- **Shape the ball's path with the release angle** (question, user, 2026-12-19). **Corrected the same day (user, with the
  benne's CAD):** the benne is a half-cylinder trough hung on its own hex shaft, kept level by the left-side belt, so
  the balls are NOT held until the arm slows: they leave by themselves when their speed carries them up the curved
  wall and over the lip. The release point is set by the arm's speed; the brake only matters if it starts before
  that point (the balls are then thrown over the front lip by the slowing down, a less clean exit). So short shots
  made by lowering `RELEASE_DEG` may scatter; `POWER` per row would keep the natural release. To check in tuning.
  Also: with the belt on the left end only, the right end of the printed benne may twist under the load: a possible
  cause of one side throwing higher. What: braking before the balls
  would leave on their own makes them leave earlier on the arm's swing, so they fly out in a different direction
  AND slower: one setting moves both together along one fixed curve. To set height and speed separately, a second
  setting is needed (`POWER` per row, or a powered tilt for the benne). Limits: the motor brake is softer than a hard
  stop, and the release point already varies by up to about 10 deg (loop timing, gear slack), which would spread the
  shots; ending the push a little early from the arm's speed (aim for the exact angle) would tighten it. Test:
  slow-motion videos at 3 release angles (e.g. 110, 130, 148) to see the exit direction change.
