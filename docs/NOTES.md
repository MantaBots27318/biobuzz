# NOTES: learned the hard way

- **Limelight Marker Size:** the pipeline keeps last season's value. For BIOBUZZ it must be 82.55 mm
  (3.25 in.). With 165.1 mm every distance came out twice too big (2026-11-01).
- **Robot needs every device:** `new Robot(hardwareMap)` fails if any device (intake, drive motors,
  pinpoint, limelight) is missing from the active configuration. Test OpModes for one mechanism should
  create only that subsystem.

## First test at HQ, 2026-11-08 (hand-held Limelight, practice HIVE)

- **Vision Test:** distances "spot on" against a tape measure (Marker Size 82.55 mm). Angles not checked.
- **Tag Map Check**, camera typed at x 72, y 120, height 14 in., looking toward the audience:
  - Red tags 30, 31, 36: camera found within 0.7, 1.0 and 4.1 in., height within 0.3 in., heading -91 deg
    and tilt 29 deg up. So the map geometry, the ID order and the angle convention (`EULER_ZYX = true`)
    work for those, in both HIVE positions (one red cell up, one down).
  - Red tags 32, 33 (same cluster as 30, 31): 37 to 44 in. off. In the Limelight picture their 3D boxes
    overlap and point the wrong way: single-tag angle readings can be wrong (glare, edge of the picture).
    Do not trust one tag's angle alone: use the median of a cluster.
  - Blue tags 38 to 43: all wrong the same way, camera at about (97, 74) and height -12 in., tilt 88 deg.
    In simulation, a blue HIVE whose real state is the opposite of the typed `BLUE_FAR_CELL_UP` gives y 70,
    height -13, tilt 89 (matches) but x 72, not the +26 seen. To check: flip `BLUE_FAR_CELL_UP`, and
    measure the distance between the red and blue pivots on the practice rig (the model says 25.5 in.).

## Second test at HQ, 2026-11-08: the blue IDs on the practice rig

- Pivot distance between the red and blue HIVEs on the practice rig: 25.5 in. (as modeled).
- `BLUE_FAR_CELL_UP` was true on the rig (real: blue far cell up). With it set to false the blue tags gave
  the camera at about (97, 24), height 12 to 18 in., heading about 90 deg, tilt about 30 deg.
  A simulation reproduces this exactly (x 97, y 24, h 14, tilt 29, heading 90) if **on the practice rig the
  blue IDs are swapped: 38-41 sit on the FAR cell and 42-45 on the AUDIENCE cell**, the opposite of the
  manual's text (38-41 audience, 42-45 far). Red matches the manual (30-33 far). The rig is therefore
  not 180-degree symmetric as the manual says the field is, or its blue HIVE is turned around.
- To settle which one is right for the real field: look at Figure 9-17 (manual p. 75, PDF) and the
  official CAD for the blue stickers.
- The camera sees the tags of BOTH HIVEs and both cells of each HIVE at once, because the HIVE
  structure is open underneath. Idea for piece 3: compare the two cells' heights seen together (higher =
  up) instead of needing the mount height.
- Single tags still give wrong readings now and then (tag 31 this time, 32/33 the first time): always take
  the median over a cluster.

- **Figure 9-17 checked (user, 2026-11-08):** it agrees with the manual's text (blue audience 38-41 at the
  bottom, blue scoring/far 42-45 at the top; red scoring 33-30 and red audience 34-37 left to right),
  and our map reproduces that left-to-right order. So the practice rig is the odd one out. A rig-only
  switch was added and then removed the same day: the user is rebuilding the rig's blue HIVE to match the
  figure. After the rebuild, rerun "Tag Map Check" with the default settings (nothing to switch).

## Hive State Test at HQ, 2026-11-08

- Seen from the blue side with 2 tags per cluster: blue audience up, red far up were both read correctly
  (red from the last known state, since its tags were out of view). The two blue cells read 11.2 in. apart
  (34.4 and 23.2 in. above the camera) against about 14 in. in the CAD, and the tag angles 25 to 27 deg
  against 30: a small camera tilt error is likely, so set the real tilt when the Limelight is mounted.
- A "wrong state from the side" seen once could not be reproduced.
- Limelight on the test setup, measured by the user 2026-11-08: tilt about 28 deg, height 14 in. Defaults in
  `Hives` set to these. Both change on the final robot: measure again then.
- 2026-11-22 (user, phase 1 review): the tilt is **35 deg** (set in the code during piece 6 when the camera was
  re-taped; the notes still said 28). Height still 14 in.

## Aim Test at HQ, 2026-11-08

- User: "it works". Seen: when the camera sees tags that are not the target cell's, the robot does not turn
  (by design). Recorded in BACKLOG.md as an idea.

## Tag Map Check on the rebuilt rig, 2026-11-08 (camera looking toward +y from the audience side)

- Typed in Panels: x 0.0 (meant relative to the HIVE center, should have been 72), y 27, height 14. States:
  `BLUE_FAR_CELL_UP` false, `RED_FAR_CELL_UP` false. So the "error" lines were meaningless (x in the wrong frame);
  the "camera at" lines are what count.
- Six tags from four clusters (red audience 34, 35; blue audience 38, 40; red far 31; blue far 44), both HIVEs,
  both cell positions (one up, one down each) agree on one spot: x 70.5 to 75.4 (mean 73.0), y 23.5 to 25.0
  (mean 24.3), height 11.9 to 18.2 (mean 14.1, typed 14), heading 86 to 92 deg (looking toward +y),
  camera tilt 26 to 31 deg (mean 28.4, measured 28). Tags 34 and 35, at the edge of the picture, are the worst.
- So the map is right for all four clusters on the rebuilt rig, to about 3 in. The only gap is y: 24.3 against
  the typed 27 (2.7 in.), likely the tape measure reference (lens against the point measured).

## Tag Map Check, second run on the rebuilt rig, 2026-11-08: piece 2 passes

- Run 1: typed (72, 15), height 14, both flags false, camera looking toward +y. Blue audience tags 38 to 41:
  errors 3.1, 2.2, 1.0, 2.2 in.; heights within 1.3 in.; tilt 26 to 29 deg.
- Run 2: typed (107, 126), height 14, both flags true (blue far cell up, red far cell up), camera looking
  toward the audience on the blue side. Tags 42, 43 (blue far) and 30 (red far): errors 1.7, 2.0, 3.1 in.;
  heights within 1.0 in.; tilt 28 to 29 deg.
- Together with the first run, every cluster and both positions of each HIVE have now been checked, to about
  1 to 3 in. In both runs the computed x is 1 to 3 in. larger than the typed one whatever way the camera
  points (red and blue alike), so it is most likely the tape measure reference, not the map.

## Localization Test at HQ, 2026-11-14

- Camera offset measured on the test robot: 6 in. forward, 0 in. left of the Pinpoint's reference point.
- Panels was down for a while: the test was run from the Driver Hub screen with the defaults in the code
  (start x 72, y 24, heading 90 deg). Causes to check if it happens again: the computer not on the robot's
  Wi-Fi, the page opened before the app was ready, no OpMode running, the app stuck (restart it).
- User: "it all works": the fake bump (14 in., above the 10 in. snap limit) recovers in a split second; the
  driving check, the unknown start, a moving HIVE and a covered camera were all fine. No numbers were kept.

## 2026-11-15: far-start Auto test on the test robot
- The Limelight's **sensor gain** was too low: tags were clear in the web feed but not read. Raising the gain in the
  Limelight web page made it see many more tags. Check this first when "the camera sees the tag but the code does not".
- The first log (`adb pull /sdcard/FIRST/biobuzz`): the target cell read UP about 0.4 s after its tags came into view,
  but the Auto shot 2.8 s later because the aim error hovered at 1.5 deg, the limit of "aimed". The Auto now uses a
  looser `READY_TOLERANCE_DEG` of 3.
- The park spot was 11 in. from the wall for the robot's centre, too close; it is now a gap plus the robot's half
  length (`PARK_EDGE_GAP_IN`, `ROBOT_HALF_LENGTH_IN`).

## 2026-11-21/22: far-start Auto, lessons
- With the Limelight running and tags in view, the loop was 20 to 39 ms instead of 6 to 9, and the park ended 15 to
  20 deg turned while the Pinpoint believed it was right. Stopping the camera before the park fixed it. The SDK's
  Limelight3A polls the camera over the network 100 times a second on a background thread and parses the whole JSON
  there (more tags = bigger JSON). Suspect that first when driving gets worse with the camera on.
- Pinpoint pod offsets are checked with half turns (Odometry Check) and paths with Path Check: both were accurate to
  0.2 in. and 0.1 deg once the offsets were right.
- Above about 60% speed the odometry pods lift when the robot changes direction hard: keep a speed limit.
- Pedro sometimes ends a path early: retry from where the robot is.
- Always check the deploy worked (new log columns present) before reading a test: several runs used old code.

## 2026-11-22: loop time and the 15 to 20 deg park (piece 7)
- The first guess (the camera slows the loop) was wrong. Measuring each part of the loop ("Loop Check") showed the
  camera costs 0.1 ms. Measure before fixing.
- SolversLib's `SubsystemBase` registers itself when created: a subsystem "not registered" still runs. That is how the
  tag fix ran in the Auto while its switch said off, and how Loop Check first ran everything twice.
- Never write a full pose to the Pinpoint while driving: the heading (and x, y) written was read earlier in the loop,
  so each write erased a bit of the motion, and I2C writes are slow. Shift x and y in software instead.
- The Limelight 3A made about 50 pictures a second on our AprilTag pipeline.
- 2026-11-27 (portfolio graphs, 48 logs pulled from the robot): the Loop Check log from before its fix
  (`loopcheck-1795375190319.csv`, 2026-11-22 14:19) has inflated totals (about 27 ms driving), because that first
  version ran everything twice (`commands_ms` about equal to `pedro_ms`). Its camera on vs off comparison is still
  valid (26.8 vs 26.7 ms driving, `camera_ms` 0.1), but never quote its totals as "the loop before the fix".
- 2026-11-27, same logs: over 19 far-start runs with the tag correction on, the gap between the tag position and
  the odometry was 0.2 in. (median) with the robot stopped and 1.2 in. while moving (90% of rows within 0.8 in. and
  3.5 in.). These runs are probably from before the 2026-11-22 fix, when the correction wrote a full pose to the
  Pinpoint at every camera picture: that pulled the odometry toward the tags, so the true gap may be bigger than
  these numbers. The stopped vs moving difference (0.2 vs 1.2 in.) still holds, since both were measured the same
  way. No Auto log yet has the loop time with the correction on after the fix (see BACKLOG).

## 2026-11-22: phase 1 review (piece 8)
- Limit an Auto by the match clock (seconds since START), not by adding up time limits: added-up limits broke the
  30 s rule as soon as one wait changed. A late park at full speed works well (user).
- A value changed in the code during testing (camera tilt 28 -> 35) must be written in the notes the same day.

## 2026-11-25: Sloth crash on the Control Hub ("Fatal class locating error")
- Every INIT showed a red "Fatal class locating error occurred while running Sloth" and the OpMode crashed. The cause
  was two files in the hub's `/sdcard/FIRST/ExternalLibraries/`: Sloth tries to load every file there as code and
  crashes on anything it cannot load. First a broken 55-byte temp file (`e21a29e0-….mtpmgr.tmp`), probably left by a
  file copy over USB that was cut off; then an old EasyOpenCV library (`EasyOpenCV_v1_5_2_OBJ_bundle.aar` and its
  folder), copied there by hand in 2022 for OnBotJava. Our code does not use it (we use the Limelight).
- Fixed by connecting the hub to the Mac by USB cable and deleting both with adb; the folder is now empty and INIT
  no longer crashes. Removing Sloth's code and reinstalling did not help, and nothing on the hub was out of date
  (Control Hub OS 1.1.6, firmware 1.8.2).
- If the error comes back, look in `/sdcard/FIRST/ExternalLibraries/` first: it should stay empty.

- 2026-11-28: the REV 2m Distance Sensor (laser time-of-flight) reads the clear field wall fine (user, "Distance
  Sensor Test" at HQ). The worry that clear walls or changing light would fool it did not show up. The team plans
  one on each side of the robot, not used in the code for now.
- 2026-11-28: one REV 2m read took about 30 ms when asked on every loop ("Distance Sensor Test", HQ): too slow for
  an 8 to 14 ms loop. Likely cause: the read waits for a fresh measurement (one every about 33 ms). Being tested with
  the test's "read every" switch (Triangle).
- 2026-11-28, the two back sensors (`distanceLeft`, `distanceRight`), logs in the pulled `biobuzz/distance-*.csv`:
  asked every loop, the first read waits for a fresh measurement (22 ms) and the second takes 6.6 ms, loop about
  32 ms. Asked every 40, 50, 70 or 100 ms: 5.7 ms per read whatever the setting, loop about 6.7 ms in the test.
  So the wait is gone when asked less often, but one read always costs about 5.7 ms. "Nothing within 2 m" is
  reported as exactly 322.4 in. (8190 mm); the long blind runs were the sensors pointing at open space (user).
  Both sensors sometimes read 0.0 in.: treat as a bad value (too close or touching), never as "safe".
- 2026-11-29, new robot, AutoTune day: the forward odometry pod was unplugged during the first Pinpoint Tuner run
  (its offsets were meaningless). The Foresight Tuner stops only when the Pinpoint's x passes the distance, so a pod
  that is unplugged or in the wrong socket (X/Y swapped) makes it drive forever; the tuner's direction steps cannot
  notice swapped sockets. A. TeleOp could not strafe: a missing thrust bearing (user). TeleOp driving uses no
  motor encoders and no pod feedback, only the Pinpoint heading.
- 2026-11-29, "Pinpoint Check": the X and Y pod cables were in each other's sockets (that is why the Foresight
  Tuner never stopped). After swapping them back, pushing left counted backward, so `yPodDirection` is REVERSED
  (the Pinpoint Tuner's FORWARD was found with the pods swapped). The turn was right.
- 2026-11-29, "Path Check" logs (`biobuzz/pathcheck-1795981618864.csv` and `-1795981664676.csv`), 36 in. ahead:
  - With the 40 in/s limit: full power to 31 in., brakes, stops at 36.0 in. by the Pinpoint (held 35.97 to 36.55).
    Clean, and the tape agreed (user: "it was good"). Peak speed 45.6 in/s (the limit is not a hard cap).
  - With no limit: reaches 66.5 in/s, although the Foresight Tuner measured the top speed as 49.2. Brakes at 26 in.,
    goes back to full power at 28.7 in. (the stutter), brakes again, was arriving at about 36 when a second move
    ("auto replay", D-pad up, pressed by accident: user) started and added 8 in. (end 43 in.). So the overshoot in that run is the second move;
    the stutter is the controller. Likely cause: the tuner's top speed is too low (its run was too short to reach
    full speed), so Foresight's braking guesses are off above about 49 in/s.
- 2026-11-29, Path Check after the second Foresight run (`biobuzz/pathcheck-1795983678127.csv` limited,
  `-1795983762410.csv` no limit), 36 in. ahead: limited, top 41.6 in/s, one braking from 31 in., settles at 36.26;
  no limit, top 65.9 in/s, one braking from 23 in. (no going back to full power), peak 37.13, settles at 36.36.
  **Pedro is tuned on the new robot**; go shoot needs no speed limit of its own. Path Check holds the end of a move,
  so the robot fights being pushed back to the start (the user had to run the two moves in two runs).
- 2026-11-29, Hive State Test log (`biobuzz/hivestate-1795985715039.csv`, red HIVE, new camera 37 deg / 12.5 in.):
  **heights are right and steady**: up cell 38.4 in. above the camera (= 50.9 in., expected about 49.7), down cell
  23.7 (= 36.2, expected 35.9), so the tilt and height are right. The MOVING flicker came from the **tag angle of the
  lower cell, which had only 2 tags in view**: it jumps between about 32 deg (right) and about 67 or 103 deg (the
  well-known flip of a small tag's 3D angle), outside 30 +/- 20 in 40% of the pictures while nothing moved. The up
  cell (4 tags) never left the range. The real tip at about 25 s showed in both cells (angles 2 to 15 deg, heights
  closing in) and was caught.
- 2026-11-29, Hive State Test with the "upper cell's angle only" rule (`biobuzz/hivestate-1795986041252.csv`):
  steady HIVE 0 to 8 s, "audience cell UP" every picture with no false MOVING (the lower cell's angle still
  flipped to 67 deg twice, now ignored); the tip was caught at once. No tags after a tip is normal: a tip turns
  the tags away from that side of the field (user), so the other state is seen from the other side.
- 2026-11-30, piece 11 tests on the new robot: test 1 (position unknown) and test 2 (a tag sets the position) work,
  once the heading is right (robot facing the blue wall at START on red, or SHARE pressed while facing it). With a
  wrong start heading the safety showed a wrong "OK" (see PLAN, "Must do when combining").
- 2026-11-30, piece 11 test 3 (straight, tape from the back of the plates): audience wall 8 in. -> "TOO CLOSE 8.2",
  12 in. -> "OK 12.5"; red wall 8 in. -> "TOO CLOSE 8.3", 12 in. -> "OK 11.8". Within 0.5 in. of the tape. Trap seen:
  the user pressed SHARE (reset heading) to drive while the robot was not facing away from the driver; the heading
  went wrong and the safety with it, until SHARE was pressed again facing the right way.
- 2026-11-30, piece 11 test 4 (slant about 30 deg, and a corner): "works well" (user).
- 2026-11-30, piece 11 test 5 (backing fast toward the audience wall): refused at about 15 in. (user), so the 0.3 s look-ahead works and the Pinpoint speed is in the field frame, as assumed.
- 2026-11-30, piece 11 tests 6 (bypass) and 7 (go shoot) work (user). Go shoot "powers through" at full speed, and pressing L1 again at the spot gives a jolt each time (a new, very short path started at full power). The user: "maybe a PID would be nice".
- 2026-11-30, piece 11 tests 7 (go shoot, full speed, no jolt on re-press) and 8 (Limelight unplugged mid-TeleOp: still smooth, safety and go shoot work) pass (user). The Tags line kept the last "corrected" message after the unplug.
- 2026-11-30, piece 11 tests 10 to 15 (left distance sensor: square, turned, obstacle, position unknown, unplugged, loop) all work (user). The Pose line still showed the old run's x and y with the position unknown: misleading (fixed the same day: "not known yet").
## 2026-11-28: FLOWER intake servo (piece 12)
- Start a new servo's positions at the middle (0.5), not 0.0 or 1.0: a far value can swing it hard and break
  something. Tune from 0.5 in small steps in Panels (user). Tuned: stowed 0.52, FLOWER 0.39.
- Servos may go to their start position during INIT (user); only driving and motors wait for START.
- The robot config XML lives in the repo now (`res/xml/biobuzz_robot.xml`): a change needs a full install, then
  choosing "biobuzz_robot" on the Driver Hub. Keep it and the README "Wiring" table in step.
- 2026-11-30: the combined build (pieces 11, 12, 13 and the two fixes: trusted pose, tags correct a wrong SHARE)
  passed the whole combined test list on the robot ("it all works", user) and went to `master` with PR #11. Then
  `master` was merged into the teammate's `shooting-test` (catapult subsystem, PID tuner): his config file was ours
  plus the two rest switches (digital port 1 on each hub), his ShootingTest kept his values with PlayStation names.
