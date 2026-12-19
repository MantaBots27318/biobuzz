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

## Three-motor catapult, first speed readout (2026-12-19, user, "Shooting Bench", branch `new-catapult`)

| Shot | left 1 top | when, turned | 30 ms before | left 2 | right top | when, turned | 30 ms before |
|---|---|---|---|---|---|---|---|
| 1 ball | 195 rpm | 235 ms, 129 deg | 77 rpm | 0 (never moved) | 184 rpm | 257 ms, 152 deg | 110 rpm |
| 2 balls | 187 rpm | 241 ms, 126 deg | 77 rpm | 0 (never moved) | 182 rpm | 262 ms, 145 deg | 83 rpm |

- Left 1 verdict on 1 ball: "motors turned off before the stop: raise SHOOT_TIME_MS". SHOOT_TIME_MS was 180: the
  top speeds came 55 to 80 ms AFTER the motors turned off, so the arm kept speeding up with no power.
- The arm reaches only ~45 % of the motors' top speed (435 rpm), and is still speeding up fast when the power ends.
- One ball and two balls give almost the same arm speed: the balls' weight is not what slows the arm.
- Left 2 reads 0 because it has no encoder cable (user). Whether it really pushes can still be checked: hold Cross
  alone in "Catapult Motor Directions" and watch left 1's count (the chain turns it).
- Left 1 and right turn ~20 deg apart on the same arm: slack (chain) or twist. To check.
  **Wrong reading, corrected 2026-12-19 (user: both motors are on the same axle):** 129 and 152 deg are each motor's
  angle at its OWN top speed, 22 ms apart (235 vs 257 ms); at about 180 rpm the arm turns about 24 deg in 22 ms. So
  there was no 20 deg twist. Loop-by-loop logs since show left 1 and right within 5-8 deg at the same moment (slack
  between each motor and the axle, and the two encoders read a moment apart).
- The balls on one side of the catapult go higher than on the other (user, 2026-12-19). Likely the same twist.
- **235 ms shot (user, 2026-12-19):** the balls flew "super far and hard", and the arm slammed so hard it broke the
  3D-printed benne off (it was already cracked). It is being reprinted, reinforced where it was weak. The readout
  numbers were lost (OpMode stopped; the Bench did not save to a file). So 180 ms is too weak, 235 ms too violent
  for the old benne: the right push time is in between, or the push must stop before the arm reaches its stop.
- **The left side has a belt that tilts the benne passively** so it stays roughly level (controls the exit angle).
  Its drag on the left side alone may be why the left lags the right by ~20 deg and why the balls on one side go
  higher, even with two motors on the left.
- **Slow-motion videos (user, 2026-12-19): the balls leave BEFORE the arm reaches the door stop.** The arm now goes
  past the door stop and slams into the Limelight holder bar. So the throw is set before the slam: the arm can be
  slowed down after the balls leave without losing any distance.

## Push-to-angle + brake, first test without the benne (2026-12-19, user, branch `feat/catapult-brake`)

- Measured by hand with the Bench's ARM ANGLE (motor degrees from rest): **door stop 148 deg, Limelight bar 243 deg**.
  Release angle unknown (no benne): it is the tuning knob `RELEASE_DEG`.
- POWER 0.4, RELEASE_DEG 115, BRAKE_POWER 0.5, battery 12.8 V: the push never reached 115 deg; MAX_PUSH_MS (220)
  ended it at 102-103 deg, 102-115 rpm. The brake then stopped the arm 20-25 deg later (122-127 deg), 21-26 deg
  before the door stop. Top speeds 119-151 rpm.
- **Without the benne, left 1 and right turn the same (6-7 deg apart at most, same top speed on shot 4).** The ~20 deg
  twist seen before comes from the benne side (likely the leveling belt), not from the motors. (Corrected 2026-12-19: there was
  no 20 deg twist, see above.)
- BRAKE_WHEN_OFF made no difference: the arm moves freely by hand either way.
- The rest showed 7 deg after the shots instead of 0 (rest = lowest point seen, maybe pushed lower by hand once).
- POWER 0.6, **RELEASE_DEG back at 0 after a reinstall (Panels values reset), so no brake**, 220 ms push: push ended at
  135 deg, 184 rpm; the arm coasted to 212 deg, 31 deg from the Limelight bar, and showed 224 deg standing still
  afterwards. Fix: the tested values (POWER 0.6, RELEASE_DEG 115, BRAKE_POWER 1) are now the code defaults.
- Motor current, read once (user then said to drop it): peaks left 1 4.0 A, left 2 3.7 A, right 3.3 A, so left 2
  does push. Battery 12.75 V -> 11.31 V during the shot. The current reading was removed from the Bench.
- **Power steps with RELEASE_DEG 115, BRAKE_POWER 1 (no benne, ~12.7 V):**

  | Shot | Power | Push end | Speed at push end | Highest | Past push end | Standing after |
  |---|---|---|---|---|---|---|
  | 1 | 0.6 | 188 ms, 116 deg | 194 rpm | 152 deg | 36 deg | 148 deg |
  | 2 | 0.6 | 191 ms, 121 deg | 163 rpm | 156 deg | 35 deg | 150 deg |
  | 3 | 0.8 | 160 ms, 117 deg | 214 rpm | 162 deg | 45 deg | 152 deg |
  | 4 | 0.8 | 165 ms, 124 deg | 215 rpm | 172 deg | 48 deg | 149 deg |
  | 5 | 1.0 | 157 ms, 124 deg | 222 rpm | 181 deg | 57 deg | 181 deg |
  | 6 | 1.0 | 145 ms, 117 deg | 250 rpm | 172 deg | 55 deg | 149 deg |

  At full power the brake keeps the arm 62-71 deg from the Limelight bar (no benne). The push ends up to 9 deg after
  RELEASE_DEG (one loop at that speed). **After every shot the arm stays up (148-181 deg) instead of falling back:**
  past roughly 130-148 deg gravity holds it on the far side, so it needs the motors to come back down.

## Catapult: Bench run with no automatic return (2026-12-19, logs catapultshots-1797702957611 / catapultbench-1797702957607)

No benne, power 1, RELEASE_DEG 115, BRAKE_POWER 1, 12.5 V. Two shots.

- **The brake stops after 2 loops (12-18 ms) instead of stopping the arm.** Right after the brake starts, the motor
  encoders read one backward speed (-37 rpm shot 1, -77 shot 2): the motors swing back through the slack of the
  gears or chain while the arm keeps going. The code takes that as "arm stopped" (`STOPPED_RPM`) and turns the motors
  off. The arm then drags the motors along: shot 1 jumps to 208 rpm at 240 ms with the motors off.
- **With the motors off, past about 150 deg gravity pulls the arm toward the bar.** Shot 1: 137 deg when the motors
  turned off, then a steady 20-25 rpm creep up to 214 deg in 300 ms; at the start of shot 2 the arm was at 244 deg,
  resting on the Limelight bar (243). Earlier shots that "stayed" at 148-181 had likely just not crept yet.
- **The return comes into rest too fast.** From 244 deg it came down fine, but at 35-10 deg it was still going
  140-160 rpm: the "no push" in the slow zone does not slow it, gravity keeps it speeding up. Shot 2 then fired at
  once while the arm was still coming down at -164 rpm (speed at push end 171 rpm vs 185 for shot 1).
- Shot 1: push ended at 196 ms, 123 deg, 185 rpm (one loop took 17 ms, so 8 deg past RELEASE_DEG). Highest 214 deg
  (29 deg from the bar). Shot 2: push ended 182 ms, 118 deg, 171 rpm, highest 175 deg.
- **Fixes (2026-12-19, user OK, compiled, not tested on the robot):** the brake lasts at least `BRAKE_MIN_MS` (60)
  and ends on two slow readings in a row; in the Bench the motors hold the arm where the brake stopped it (never off
  up high; only Triangle lets go); in the return's last `SLOW_ZONE_DEG` the motors push up (`RETURN_CATCH_POWER` 0.3)
  while it comes down faster than `SLOW_ZONE_MAX_RPM`; the arm must be down and still before a shot fires.

## Catapult: Bench run after the brake fixes (2026-12-19, logs catapultshots-1797703851031 / catapultbench-1797703851027)

No benne, power 1, 12.4 V. Two shots.

- **The brake now works:** it ran 55-60 ms, the arm read 138 and 141 deg at most (was 214 and 175); with the 15 deg
  offset below, it hit the door stop and bounced, and stayed far from the bar. Speed at push end 151 and 167 rpm (one 17 ms loop each time, so the push
  ended at 120-123 deg).
- **The hold works:** held at 131-136 deg; shot 2 sagged from 141 to 123 deg (power 0.17 needed there: HOLD_KP 0.01
  lets it sag about 18 deg) then crept back. The balance point read about 133 deg (about 148 real, see the correction below).
- **The return is too fast and jerky (user: "going so fast, even when it goes back down"):** 130 to 0 deg in 300 ms.
  Near rest the catch switches between push down 0.15 and push up 0.30 every loop: 29 deg standing still, then 157 rpm
  11 ms later; it reached rest at about 70-100 rpm. Near rest gravity pulls hard (the rest is not the bottom of a
  swing). The speed readings are coarse at slow speed: one encoder count per loop is about 25 rpm, so 0 / 13 / 25
  jumps are noise.
- **Correction (user, 2026-12-19): the arm did hit the door stop and bounced back** in both shots. The log shows it:
  shot 1 reached 133 deg, read 131 then 127 (-101 rpm) and came forward again; shot 2 134, 132, 131, then forward.
  **Not a different door stop (user, 2026-12-19): the arm was not all the way down when the Bench started**, so
  "rest" (the lowest angle seen) was about 15 deg too high and every angle in this run reads about 15 deg low: the
  door stop is still 148. The return then stopped at that false rest (3 deg and still), so it never found the real
  one. The highest angle reads 5-8 deg past the bounce point. The brake only had 12-14 deg (about 12 ms) before the
  door stop; earlier brakes needed 25-55 deg to stop the arm.
- **Changes after this run (2026-12-19, user, compiled, not tested on the robot):** the return glides on a moving
  target angle in `RETURN_TIME_MS` 600 (replaces the power-by-angle return); `HOLD_KP` 0.02; the Bench's
  highest angle up to 15 deg past `DOOR_STOP_DEG` (148) reads "hit the door stop (normal)".
- **Settle added (2026-12-19, user, compiled, not tested on the robot):** every return ends with a gentle press down
  (0.1 for 200 ms) so the real rest is found; in the Bench every Circle goes through it before the shot.

## Catapult: Bench run with the glide return and the settle (2026-12-19, logs catapultshots-1797704767608 / catapultbench-1797704767604)

No benne, power 1, 12.4 V, arm put fully down. Two shots.

- **Faster at the push end: 224 and 217 rpm** (151-167 in the run that started not fully down). Push ended at 136-138
  ms, 118-121 deg. Highest 147 and 143 deg: it reaches the door stop (148) and bounces, as decided.
- **The glide return works:** 134 deg to rest in about 580 ms, never faster than about 85 rpm, then the 0.1 settle
  for about 200 ms (the arm did not move: it was down). Shot 2 fired at 800 ms.
- The hold after the shot sags to 122-123 deg then comes back to about 139-142.
- **User, 2026-12-19: Circle must not bring down and shoot in one press.** Changed to: Circle with the arm up (or not
  settled since the start) only brings it down; Circle with the arm down and settled shoots.
- **Why the arm bounces after the shot (same logs, read loop by loop):**
  1. Slack in the gears or chain: when the brake starts, the motor readings stop for about 15 ms (135 deg twice) while
     the arm keeps going, then the arm drags the motors along again (190 rpm) until it hits the door stop at 143-147.
  2. The door stop is hard: the arm reaches it with about 50-140 rpm left and springs back.
  3. The brake keeps pulling backward at full power for 20-30 ms after the arm hits the door stop (it waits for two
     slow readings after 60 ms), which pulls the arm off the stop.
  4. The hold then starts with the arm already falling at about 80-100 rpm, from zero power, with a gentle
     `HOLD_KP` (0.02): it drops about 20 deg (to 118-122) before the push is strong enough, then climbs back to
     about 140. A second small drop (127 to 122) is the slack again, when the push changes direction.
- **Fixes (2026-12-19, user OK, compiled, not tested on the robot):** the brake ends on the first reading where the
  arm no longer goes up, after `BRAKE_MIN_MS` now 30 (the slack's fake stop came 12-22 ms in, the door stop about 40
  ms in: with 60 the brake still pulled at the stop). In the Bench the hold presses the arm on the door stop (target
  = highest angle + `STOP_PRESS_DEG` 5, about 0.1 power there) instead of holding it where it happened to stop.
- **Bug found on the robot (user, 2026-12-19): every Circle only did the settle press, never READY, no shot** (two
  empty Bench logs, 1797705117347 and 1797705126363). Cause: in the return's end, a local variable named `settled`
  hid the field of the same name, so "down and settled" was never kept. Renamed (compiled, not tested on the robot).
- **Rest switches back in use (2026-12-19, user, compiled, not tested on the robot):** a pressed switch zeroes the
  angle, and the return ends on a switch click instead of the timed press. The Bench shows both switches live.
  First thing to check: the Bench shows "PRESSED" when the arm is down and "open" when it is up (else flip
  `SWITCH_PRESSED_WHEN_HIGH`).
- **Homing instead (user, 2026-12-19): the rubber at the bottom pushes the arm back, so a switch reads open with the
  arm just lying down.** Changed (compiled, not tested on the robot): the motors press down (`HOME_POWER` 0.2) until
  a switch clicks, save 0 there and hold the arm at 0; at INIT and after every shot. The switches are used for
  nothing else.

## Catapult: first Bench runs with homing (2026-12-19, logs catapultshots-1797707231853 and -1797707374715)

No benne, power 1, 12.9 V (fresh battery), 4 shots.

- **Shooting and homing work:** every shot starts at 1 deg (homed), READY came each time. Speed at push end
  **228-241 rpm**, the best yet (fresh battery).
- **The loop got about twice as slow: 11-17 ms instead of 6-7.** The Bench now reads the two rest switches every loop,
  each one a separate hub request (the Bench does not use bulk reads; A. TeleOp does). So the push ends later
  (125-127 deg for RELEASE_DEG 115) and the speed readings are coarser.
- **The brake ended too early again in 3 of 4 shots:** a reading of 0-19 rpm 26-36 ms into the brake (the gear
  slack, as before; with the slower loop it lands after BRAKE_MIN_MS 30). The hold took over and the arm went on to
  176-179 deg, about 30 deg past the door stop (148). Shot 1 braked to 160 (166 highest). The slack shows as a frozen
  angle, a real stop or bounce as a drop of 2+ deg: ending the brake on a 2 deg drop from the highest angle would
  have been right in every logged shot.
- The 0 is now where the switch clicks (arm pressed into the rubber), a few deg lower than the old resting point:
  the angles, door stop included, read a few deg higher than before. To re-check by hand.
- **Fixes (2026-12-19, user OK, compiled, not tested on the robot):** the Bench uses bulk reads (like A. TeleOp and
  the Autos), so the loop should be back to about 7 ms; the brake ends once the arm is `BRAKE_END_DROP_DEG` (2) below
  its highest angle of the shot (after `BRAKE_MIN_MS` 30, `BRAKE_MAX_MS` 150 at most), no longer on a slow speed
  reading (`STOPPED_RPM` removed).

## Catapult: Bench run after bulk reads and the angle brake end (2026-12-19, logs catapultshots-1797707676432)

No benne, power 1, 12.8 V, 3 shots.

- **The brake end works:** in all 3 shots it ran until the arm dropped 2 deg from its peak (45-65 ms), no early end
  on the slack's frozen readings (0-11 rpm readings 10-25 ms in were ignored).
- **The loop is back to about 8 ms, except ONE slow loop exactly when the push ends: 17-24 ms** in all 3 shots
  (144->162, 148->172, 149->166 ms). So the push ends 6-15 deg late and unevenly (121-130 deg for RELEASE_DEG 115):
  uneven release = uneven throws. Likely cause: startBrake() re-sends the zero-power mode to the 3 motors (one hub
  command each; SolversLib writes it every call) in the same loop as the first brake power.
- Speed at push end 229-264 rpm. Highest 155-178 deg, held at 155-171: still past the hand-measured door stop (148),
  peaks varying with the speed, so the door stop angle needs re-measuring by hand from the new 0 (switch click).
- **Slow loop fix (2026-12-19, user, compiled, not tested on the robot):** the zero-power mode is sent to the motors
  only when it changes. Read again: the slow loop is the one AFTER the release reading (its time is logged at its
  end): the motors keep full power until that loop's commands go out, so the brake starts 10-16 ms after the arm
  passed RELEASE_DEG. The 3 power commands of the brake are still needed; the 3 mode commands are gone. The release
  reading itself can still land up to one loop late (about 10 deg at 230 rpm and an 8 ms loop).
