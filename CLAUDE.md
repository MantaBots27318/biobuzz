# CLAUDE.md: repo guide for Claude

Claude Code loads this file automatically at the start of every session. It explains everything you need
to change this repo **without breaking the team's rules**, even if you know nothing about FTC.
Read it in full before touching the code. When in doubt, ask the person instead of guessing.

Write everything in the code in English: class, method and variable names, code comments, telemetry
text and error messages.

---

## 1. The context in 2 minutes

- **FTC** (FIRST Tech Challenge): a robotics competition for high school students. Two alliances (red
  and blue) of two robots each play on a square field of 144 × 144 inches (~3.66 m).
- **The team**: MantaBots, team number 27318. GitHub repo: `MantaBots27318/biobuzz`.
- **The season**: **BIOBUZZ** (2026-2027). Game elements: POLLEN (yellow balls) and NECTAR (red and
  blue balls), launched into the HIVES or placed into the FLOWERS. The official manual is the authority:
  https://ftc-resources.firstinspires.org/ftc/game/manual
- **A match**: 30 s of **Autonomous** (the robot runs alone, no drivers), an 8 s transition, then
  2 min of **TeleOp** (two drivers with gamepads).
- **The BIOBUZZ field has 180° rotational symmetry** around its center (it is not mirrored): a red
  position is the blue position rotated by 180° (see `util/Alliance.java`).

### The hardware

| Item | Role |
|---|---|
| **Control Hub** | The robot's Android computer. Our code runs on it. Ports for motors, servos and sensors (I2C, analog, digital) |
| **Expansion Hub** | A second hub connected to the Control Hub, for more ports |
| **Driver Hub** (or Driver Station) | The drivers' tablet. You pick the OpMode, press INIT then START, and see the telemetry. The gamepads plug into it |
| **Hardware configuration** | Stored on the Driver Hub: the name given to each device on each port. The code finds devices by that name |
| **goBILDA Pinpoint** | A small board that tracks the robot's position on the field (odometry) |

### Code vocabulary

| Term | Meaning |
|---|---|
| **OpMode** | A program started from the Driver Hub: `@TeleOp` (driven) or `@Autonomous` |
| **INIT / START / STOP** | The 3 stages of an OpMode, triggered by the Driver Hub buttons |
| **`hardwareMap`** | The object that gives access to devices by their configuration name |
| **Telemetry** | The lines of text shown on the Driver Hub (and in Panels for us) |
| **Loop** | An OpMode runs in a loop (often 50 to 200 times per second). The faster the loop, the more precise the robot |
| **Bulk read** | Reading all of a hub's values in a single request instead of one request per sensor |
| **Pose** | The robot's position: `x`, `y` (inches) and `heading` (radians in Pedro) |

---

## 2. The tech stack

| Tool | Version | What it is for |
|---|---|---|
| FTC SDK | 12.0 | The base provided by FIRST (the `FtcRobotController/` module) |
| Android Gradle Plugin / Gradle | 8.13.2 / 9.1 | Building |
| **Java 8** (language level) | set by the SDK | See the restrictions below |
| **Pedro Pathing** | `revhub` 3.0.1, `tuning` 1.0.1 | Path following and driving the drivetrain |
| **SolversLib** | 0.3.6 | Command and subsystem architecture, gamepads (`GamepadEx`) |
| **Panels** | `com.bylazar.sloth:fullpanels:0.3.2+1.0.13` | Live tuning and telemetry in the browser |
| **Sloth** | 0.3.2 (`Load` plugin 0.3.2) | Hot reload of the code in ~1 s |

The team's libraries are declared **only** in `TeamCode/build.gradle`.

### Version traps: very important

Your training data most likely contains older versions of these libraries. **Their APIs have changed.**

- **Pedro Pathing 3 is nothing like Pedro 1 or 2.** Never use `PathChain`, building `BezierLine` or
  `BezierCurve` directly, `follower.followPath(...)`, `follower.getPose()`,
  `follower.startTeleopDrive()`, `FollowerConstants` or `PathConstraints`: they no longer exist.
  In Pedro 3:
  - poses: `PoseFactory.degrees().of(x, y, headingDeg)` or `new Pose(x, y, headingRad)`; read them
    with `pose.x()`, `pose.y()`, `pose.heading()` (a `Pose` is immutable);
  - paths: `Paths.line(a, b)` or `Paths.curve(a, control, b)`, **always** followed by a heading
    interpolation such as `.linear(a, b)`, otherwise Pedro throws an exception;
  - follower: `follower.update()`, `follower.pose()`, `follower.setPose(p)`, `follower.isBusy()`,
    `follower.manual(DrivePowers)` or `follower.manual(forward, lateral, turn)`.
- **SolversLib replaces FTCLib.** Imports are `com.seattlesolvers.solverslib...`, never
  `com.arcrobotics.ftclib...`. The two cannot be installed together.
- **Panels**: use the Sloth build (`com.bylazar.sloth:fullpanels`), never `com.bylazar:fullpanels` or
  the old name `ftcontrol`. The `0.3.2+` prefix must stay equal to the Sloth and Load plugin versions.
- If you are not sure a method exists, compile (`./gradlew :TeamCode:assembleDebug`) instead of
  assuming. A compile error is better than an invented API.

### Java 8: not allowed

No `var`, no `record`, no `switch` expressions (`->` returning a value), no `"""` text blocks, no
`List.of()` / `Map.of()`. Lambdas, method references (`robot.intake::collect`) and
`java.util.function` are fine.

---

## 3. Where things are

All of our code is in `TeamCode/src/main/java/org/firstinspires/ftc/teamcode/`:

```
teamcode/
├── opmodes/
│   ├── teleop/MainTeleOp.java   "A. TeleOp": the match TeleOp
│   ├── auto/FarStartAuto.java   "A. Auto: far start": the match Auto, one for both alliances
│   ├── auto/AudienceStartAuto.java "A. Auto: audience start": the close start: 3 shots, intake feed, garden pick-up, park (no HIVE check)
│   ├── auto/ParkOnlyAuto.java   "A. Auto: park only": far start, off the wall, park in the LOADING ZONE; no shot, no camera (2026-12-05)
│   ├── auto/AutoSteps.java      what both match Autos share: the shot, park legs, match clock and their settings
│   ├── auto/MainAuto.java       "Old Auto (placeholder)", group Test: the first template, placeholder poses
│   └── test/                    ShootingPidTuner ("Shooting Bench": arm, shoot, stop the catapult), ShootingTest (catapult test), SystemCheck (pre-match check), SlothTest, VisionTest, TagMapCheck, HiveStateTest, AimTest, LocalizationTest, DistanceSensorTest (the two back distance sensors), PinpointCheck (pod status, sockets, directions), Inspection (arms the catapult at INIT, nothing else)
├── subsystems/                  1 class = 1 mechanism
│   ├── Drivetrain.java          drivetrain (holds the Pedro Follower)
│   ├── Intake.java              example mechanism, the template to copy
│   ├── FlowerIntake.java        the FLOWER intake servo: stowed or FLOWER position (optional, stowed at INIT)
│   ├── Vision.java              the Limelight: AprilTags in view
│   ├── Shooting.java            the catapult: arm() drives down to the rest switches then motors off, shoot() when armed, no hold (required in Robot)
│   ├── Hives.java               which CELL of each HIVE is up (from the tags)
│   ├── HiveAim.java             how much to turn to face the up CELL (Limelight only)
│   ├── TagLocalizer.java        nudges the Pinpoint x and y toward what the tags say
│   ├── ShotSafety.java          is a shot safe? both back corners at least 10 in. from the four walls, now and 0.3 s ahead; asks the sensors
│   ├── BackDistance.java        one back distance sensor (two on the robot; read on demand by ShotSafety, optional in Robot)
│   └── PinpointStatus.java      the Pinpoint's own status and raw pod counts (Pinpoint Check only)
├── robot/
│   ├── Robot.java               creates and registers every subsystem, enables bulk reads
│   ├── HardwareNames.java       ALL hardware configuration names (the file itself: res/xml/biobuzz_robot.xml)
│   ├── BatteryVoltage.java      battery voltage (re-read every 500 ms) and compensation
│   └── BulkCache.java           clears every hub's bulk cache (INIT loops only: the scheduler does not run then)
├── vision/
│   ├── TagMap.java              where each AprilTag is on the field + camera position from a tag
│   ├── HiveLogic.java           the maths behind "is this CELL up?" (no hardware)
│   ├── AimLogic.java            the maths behind aiming at tags (no hardware)
│   ├── WallSafetyLogic.java     the maths behind the back-wall shot safety and the sensor beams (no hardware)
│   ├── SensorTrack.java         median, frozen and lost checks for one distance sensor (no hardware)
│   └── LocalizerLogic.java      the maths behind the position correction (no hardware)
├── field/
│   └── FieldPositions.java      EVERY start, shoot spot and park position (blue side, turned for red), editable in Panels
├── pedro/
│   ├── Constants.java           Pedro settings (TODO values to fill in after AutoTune)
│   ├── Tuning.java              registers the AutoTune procedures
│   └── procedures/              copied from the Pedro Quickstart: DO NOT EDIT
└── util/
    ├── Alliance.java            BLUE / RED, turns blue poses into red ones
    ├── MatchState.java          alliance and pose handed from the Auto to the TeleOp
    ├── StartHeadingChoice.java  TeleOp with no Auto: which way the robot faces, from the D-pad at INIT
    ├── TelemetryUtil.java       withPanels(): telemetry to the Driver Hub + Panels
    └── LoopTimer.java           measures the loop rate
```

### Files to read for each task

| Task | Read first |
|---|---|
| Anything | `TeamCode/README.md` (rules, wiring, gamepad controls, Git workflow) |
| TeleOp / gamepads | `opmodes/teleop/MainTeleOp.java`, the "Gamepad controls" section of the README, section 6 below |
| New mechanism | `subsystems/Intake.java` (template), `robot/Robot.java`, `robot/HardwareNames.java` |
| Autonomous | `opmodes/auto/FarStartAuto.java`, `opmodes/auto/AudienceStartAuto.java`, `field/FieldPositions.java`, `util/Alliance.java`, `util/AllianceChoice.java`, `util/MatchState.java` |
| Anything with the Limelight / AprilTags (aiming, shooting only when the HIVE cell is up, position correction, an Auto that uses them) | `docs/AUTO-HANDOVER.md` first, then `docs/NOTES.md` (what the tests showed), `PLAN.md` (dated decisions), section 8 below |
| Drivetrain / Pedro | `subsystems/Drivetrain.java`, `pedro/Constants.java`, the Pedro section of `TeamCode/docs/top-teams-research.md` |
| Roadmap, best practices | `TeamCode/docs/top-teams-research.md` (priority checklist, Pedro 3.0.1 pitfalls, Sloth) |
| Setup, deploying, VS Code | `VSCODE_SETUP.md` |
| Official FTC examples | `FtcRobotController/src/main/java/org/firstinspires/ftc/robotcontroller/external/samples/` (copy into `teamcode`, never edit in place) |
| Pull requests | `.github/PULL_REQUEST_TEMPLATE.md` |
| CI | `.github/workflows/build.yml` |

---

## 4. The team's rules (follow them on every change)

### Architecture

1. **An OpMode never touches the `hardwareMap`.** It creates a `Robot` (`new Robot(hardwareMap)`) and
   calls the subsystems' methods. Only subsystems (and `Robot`, `BatteryVoltage`) call
   `hardwareMap.get(...)`.
2. **One mechanism = one subsystem** in `subsystems/`, extending `SubsystemBase` (SolversLib).
   It exposes a **high-level API**: `intake.collect()`, `lift.goTo(LiftPosition.HIGH)`, never
   `motor.setPower(0.8)` from an OpMode.
3. **Hardware configuration names live in `HardwareNames.java`** and nowhere else. A name that is
   added or changed must also be updated in the "Wiring" table of `TeamCode/README.md` and in the
   configuration file `TeamCode/src/main/res/xml/biobuzz_robot.xml` (what the Driver Hub activates).
4. **Settings** (powers, servo positions, gains, timeouts) are `public static` (not `final`) fields
   **at the top of the class**, with `@Configurable` on the class so they can be changed live in
   Panels. Put the unit in the name when useful (`..._MS`, `..._DEG`).
5. **Nothing blocks the loop**: never `sleep()`, `Thread.sleep()`, a waiting `while`, or
   `waitForStart()` in our OpModes. Waiting is done with commands (`WaitCommand`, `WaitUntilCommand`,
   `SequentialCommandGroup`) or state machines (`enum` + `ElapsedTime`).
6. **`follower.update()` is called in exactly one place**: `Drivetrain.periodic()`.
7. **Every new OpMode starts its init with** `telemetry = TelemetryUtil.withPanels(telemetry);`,
   otherwise its telemetry does not show up in Panels.
8. **One single Auto for both alliances**: poses are written for the **blue** side and transformed by
   `alliance.poses()`. Do not create copy-pasted `AutoRed` / `AutoBlue`.
9. **OpMode names**: `@TeleOp(name = "A. ...", group = "Match")` for match OpModes (the "A." puts them at
   the top of the list), `group = "Test"` for tests. An old, useless test is deleted (git keeps the
   history), not commented out.

### Files you must never edit

- `FtcRobotController/` (FIRST's SDK)
- `build.gradle`, `build.common.gradle`, `build.dependencies.gradle`, `settings.gradle` at the root
- `README.md` at the root (FIRST's, rewritten with every SDK release)
- `TeamCode/src/main/java/org/firstinspires/ftc/teamcode/pedro/procedures/`: updated only by
  `scripts/update-pedro-procedures.sh`

These files are replaced when the SDK or Pedro is updated: editing them causes merge conflicts.

### Style

- Standard Java: `PascalCase` for classes, `camelCase` for methods and variables, `UPPER_SNAKE` for
  constants and `public static` settings.
- Comments in English, few of them: explain **why**, not what the line does.
- Telemetry text (what the drivers read on the Driver Hub) and error messages are in English too.
- No commented-out code left in files.
- 4-space indentation (see `.editorconfig`).
- Match the style of the neighbouring files.

---

## 5. How a loop works (SolversLib's CommandOpMode)

Our OpModes extend `CommandOpMode`:

| Method | When | What goes in it |
|---|---|---|
| `initialize()` | once, at INIT | `withPanels`, `reset()`, `new Robot(...)`, button bindings |
| `initialize_loop()` | in a loop during INIT | alliance selection, display. No driving or intake; servos may go to their start position (decided 2026-11-28). The catapult arms at START, never during INIT (user, 2026-12-05; it armed during INIT from 2026-12-01). The OpMode still calls `robot.catapultInitLoop()` each INIT loop (clears the bulk cache, runs the catapult) so its state shows |
| `preRun()` | once, at START | set the starting pose, schedule the Auto's sequence |
| `run()` | in a loop after START | continuous inputs (sticks), then `super.run()`, then telemetry |

`super.run()` runs the `CommandScheduler`, which, in this order:
1. calls `periodic()` on every registered subsystem (including `follower.update()`);
2. reads the gamepad buttons and starts or stops the bound commands;
3. runs the active commands;
4. clears the bulk read cache.

**Always** call `reset()` at the start of `initialize()` (the scheduler is a singleton shared by all
OpModes) and **always** call `super.run()` in `run()`.

---

## 6. Writing TeleOp code and gamepad controls

### Principles

- **Gamepad 1 = driver** (moving the robot), **gamepad 2 = operator** (mechanisms). Do not mix them
  without the team's agreement.
- **Continuous inputs** (sticks, proportional triggers): read in `run()`, before `super.run()`.
- **Actions triggered by a button**: bound **once** in `initialize()` with `GamepadEx`. Do not test
  `gamepad2.cross` in `run()` to start an action: it would restart it on every loop while the button is held.
- **Stick axes**: pushing up gives a **negative** value. Hence `-gamepad1.left_stick_y` to drive forward.
- **Pedro's frame**: +x forward, +y left, positive rotation is counter-clockwise.
  Hence `driveFieldCentric(-left_stick_y, -left_stick_x, -right_stick_x)`.
- Every new control goes into the **"Gamepad controls" table of `TeamCode/README.md`**. Before using a button,
  check in that table that it is free.

### Binding a button (SolversLib)

```java
GamepadEx operator = new GamepadEx(gamepad2);

// Once, on press
operator.getGamepadButton(GamepadKeys.Button.TRIANGLE).whenPressed(robot.lift::goHigh);

// While held: one action at the start, another on release
operator.getGamepadButton(GamepadKeys.Button.CROSS)
        .whenHeld(new StartEndCommand(robot.intake::collect, robot.intake::stop, robot.intake));

// A longer command (sequence)
operator.getGamepadButton(GamepadKeys.Button.SQUARE).whenPressed(new SequentialCommandGroup(
        new InstantCommand(robot.claw::open, robot.claw),
        new WaitCommand(200),
        new InstantCommand(robot.lift::goDown, robot.lift)
));
```

Other options on `getGamepadButton(...)`: `whenReleased`, `whileHeld`, `toggleWhenPressed`.
Buttons: `GamepadKeys.Button.CROSS`, `CIRCLE`, `SQUARE`, `TRIANGLE`, `LEFT_BUMPER`, `RIGHT_BUMPER`, `DPAD_UP`,
`DPAD_DOWN`, `DPAD_LEFT`, `DPAD_RIGHT`, `BACK`, `START`, `LEFT_STICK_BUTTON`, `RIGHT_STICK_BUTTON`
(`BACK` is the PS SHARE button).

**We drive with PlayStation controllers (decided 2026-11-22): use only the PlayStation names**, `gamepad1.cross`,
`.circle`, `.square`, `.triangle` and `Button.CROSS`... (same physical buttons as A, B, X, Y). Never `gamepad1.a`/`b`/`x`/`y`
or `Button.A`/`B`/`X`/`Y`: they still work on the robot, but the "Build" check (`scripts/check-button-names.sh`)
fails the PR.

The **last argument** of the commands (`robot.intake`) is the subsystem they use: two commands using
the same subsystem never run at the same time, the new one interrupts the old one. Always pass it.

### Adding a gamepad control: the recipe

1. Check that the mechanism has a high-level method in its subsystem. If not, add it there (not in
   the TeleOp).
2. Check in the "Gamepad controls" table that the button is free.
3. Add the binding in `MainTeleOp.initialize()`, with a short comment in English.
4. Update the "Gamepad controls" table in the README.
5. Compile: `./gradlew :TeamCode:assembleDebug`.

---

## 7. Adding a mechanism (subsystem): the recipe

1. Add the configuration name to `robot/HardwareNames.java` and to the "Wiring" table of the README.
2. Create `subsystems/MyMechanism.java` based on `Intake.java`:

```java
@Configurable
public class Lift extends SubsystemBase {
    public static double HIGH_POWER = 0.8;   // editable live in Panels

    private final MotorEx motor;             // MotorEx only writes when the value changes
    private final BatteryVoltage battery;

    public Lift(HardwareMap hardwareMap, BatteryVoltage battery) {
        motor = new MotorEx(hardwareMap, HardwareNames.LIFT);
        this.battery = battery;
    }

    public void goUp() { motor.set(battery.compensate(HIGH_POWER)); }
    public void stop() { motor.set(0); }
}
```

3. In `robot/Robot.java`: add the field `public final Lift lift;`, create it in the constructor and
   add it to `registerSubsystem(...)`. **A subsystem that is not registered never gets its
   `periodic()` called.**
4. Use it in the OpModes (buttons in `MainTeleOp`, steps in the Auto).
5. It shows up automatically in "System Check" (which tests every motor and servo in the configuration).

For a mechanism with several states (an arm, a lift with set positions), use an `enum` of positions
and a `goTo(Position p)` method. Any computation that must run on every loop (PID, state machine) goes
in `periodic()`.

---

## 8. Autonomous and the handover to TeleOp

- Every OpMode picks the alliance during INIT with `util/AllianceChoice` (Square = blue, Circle = red; RED by default with an
  "ALLIANCE NOT CHOSEN" warning, decided 2026-11-22). The match Autos are "A. Auto: far start" and "A. Auto: audience start"; `MainAuto` ("Old Auto
  (placeholder)", group Test) is the first template. In `preRun()`, poses are created
  with `alliance.poses().of(x, y, degrees)` (blue-side coordinates) and the sequence is scheduled with
  `schedule(...)`.
- Paths: `new FollowPathCommand(follower, Paths.line(a, b).linear(a, b))`, always with a time limit
  (`.withTimeout(...)`, see `PATH_TIMEOUT_MS`).
- A pose computed at run time (for example "from where I am now") goes through
  `new DeferredCommand(() -> ..., null)`.
- The Auto saves its pose and alliance to `MatchState` on every loop; the TeleOp reuses them if the
  Auto ran less than 3 minutes ago. `MatchState` (like every `static` field) is cleared when the app
  restarts and on every Sloth reload.
- The poses in `MainAuto` are placeholders (`TODO`). An Auto must park before 30 s by the match clock (see
  `AutoSteps.PARK_START_BY_S` and `AUTO_END_S`), not by adding up time limits.

### Using the Limelight (AprilTags) in an Auto or the TeleOp

Built and tested on a test robot (branch `feat/apriltags`); **read `docs/AUTO-HANDOVER.md` before using it**: it
lists what exists, what is verified, what is still a placeholder, and the traps. In short:

- `robot.vision` (the Limelight), `robot.hives` (`isCellUp(cluster)`: our target cell is up and still, the
  condition to shoot), `robot.aim` (`turnPower()` / `isAimed()`: how much to turn to face the up cell),
  `robot.localizer` (corrects the Pinpoint's x and y from the tags by itself).
- **An OpMode must call `robot.vision.start()` at START and `robot.vision.stop()` at the end**, and give the
  alliance to `robot.aim` as well as to the drivetrain. `MainTeleOp` does this; `MainAuto` does not yet.
- `HiveAim` only computes a number: the OpMode (or a command) passes `aim.turnPower()` to
  `drivetrain.driveFieldCentric(...)`.
- Never trust one tag alone (single tags are sometimes wrong); the code takes medians. Never shoot without having
  seen the cell up (except the audience start, user 2026-12-03): `NOT_SEEN` means "not up yet".
- The camera mount (tilt, height, offsets) and all gains are placeholders until measured on the final robot.
- Field frame for all tag code: Pedro, (0, 0) at the corner where the audience wall meets the red wall, +x toward
  the blue wall, +y away from the audience, heading 0 toward the blue wall.
- Tests: Vision Test, Tag Map Check, Hive State Test, Aim Test, Localization Test (group "Test").
- **SolversLib's `SubsystemBase` registers every subsystem with the scheduler when it is created.** Creating a
  subsystem is enough for its periodic() to run; to keep one from running, call
  `CommandScheduler.getInstance().unregisterSubsystem(...)`. Calling periodic() by hand as well runs it twice.
- **The tag fix never writes to the Pinpoint** (since 2026-11-22): `pedro/ShiftedLocalizer` wraps it and adds an x/y
  shift in software (`Drivetrain.shiftPosition`). In A. TeleOp (2026-12-05, user) the tags nudge x and y and pull the heading by small steps, but never set or replace the heading in one go (`setHeadingSetAllowed(false)`: a misread HIVE once replaced a right heading by one 180 deg off; BACKLOG) (`Drivetrain.shiftHeading`, `TagLocalizer.PULL_HEADING`, piece 19, 2026-12-04; the Autos never pull). The Autos stop
  saving the handover pose once STOP is requested and `MatchState` ignores impossible jumps: the last loop often read (0, 0, 0). Writing a full pose every camera picture put back an old heading
  (the far-start park ended 15 to 20 deg turned) and slowed the loop (20 to 39 ms). Use `setPose` only for a start
  pose. Loop now: about 8 ms standing, 14 ms driving with the camera on ("Loop Check").
- The Limelight is asked 50 times a second (`Vision.POLL_RATE_HZ`), its frame rate.

## 8b. The far-start Auto and the Pinpoint test tools (2026-11-22)

- "A. Auto: far start" (`opmodes/auto/FarStartAuto.java`): the catapult arms at START, the robot drives to the
  shoot spot, `AimAndWaitForCell`, then once the cell is seen up it fires the 3 balls for real (if not armed it tries
  to arm for `ARM_WAIT_MS`, else it skips the shot), then parks in the LOADING ZONE. The start, the shoot spot and the park
  come from `field/FieldPositions` (see below). Writes a CSV log per run to `/sdcard/FIRST/biobuzz/` (pull it with
  `adb pull /sdcard/FIRST/biobuzz`; the pulled folder is git-ignored). Tuned on the test robot only.
- "A. Auto: audience start" (`opmodes/auto/AudienceStartAuto.java`, 2026-12-03, from the teammate's AutoPath; not tested on
  the robot): the close start, red with its back on the audience wall (x = 56). Drives to the shoot spot, fires right
  away (no HIVE check), then (piece 17, 2026-12-03, compiled, not tested on the robot) it starts with 2 balls in the
  catapult and 2 in the intake: shot 1; arms and runs the intake `FEED_INTAKE_MS` (2000) to feed; shot 2; arms and curves
  to the garden (red: corner of the red and audience walls) with the intake starting once the catapult is armed;
  arrives facing the red wall (red), the FLOWER servo goes out to `GARDEN_POS`, stops `GARDEN_INTAKE_MS` (1000)
  there; drives back turning a quarter turn (custom heading in `AudienceStartAuto`); stops the intake and stows the
  servo; (piece 18, 2026-12-03, compiled, not tested on the robot) looks at its HIVE up to `CHECK_MS` (2000): near cell up and still
  (red `RED_AUDIENCE`, blue `BLUE_FAR`) -> shot 3 there and the curve park; a cell of our HIVE MOVING for `TIP_CONFIRM_MS` (250), nothing
  sure at `CHECK_MS`, or no camera -> crosses under the HIVE in a straight line to the far-side spot (heading forced through
  180 deg), shot 3, straight park legs. Log column `check`. The intake never runs before the catapult is
  armed and is stopped before every shot and before the park (also when the clock cuts the route). Log
  `audiencestart-*.csv` (with intake, shot number and the tag fix columns).
- **Both Autos now run the AprilTag position fix** (`USE_TAG_POSITION_FIX` = true in each Auto, switchable in Panels,
  2026-12-03; the camera is mounted and measured and the fix works in A. TeleOp). The Auto sets the pose known at START
  and starts/stops the Limelight; the fix only shifts x and y in software.
  It shares the shot, the park legs, the match clock and their settings with the far start in `opmodes/auto/AutoSteps`.
- **`field/FieldPositions.java` holds every position the robot drives to** (both starts, the two shoot spots, the park,
  the curve's control point), written for blue, turned for red, `@Configurable` so Panels can change them. The shoot
  spot is the same in both Autos and in A. TeleOp's go shoot. Names say the situation, never a colour (one entry
  serves both colours, turned): "far-start side" (red far wall, blue audience wall) and "audience-start side" (red
  audience wall, blue far wall); every comment gives both colours' values. Do not type a position anywhere else.
- "A. TeleOp" also writes `teleop-*.csv` there (2026-12-01): one row per loop, in INIT and after START, with every
  button held and newly pressed on both gamepads, the catapult, the shot safety, the pose and the battery.
- "Odometry Check" (half turns, checks the Pinpoint pod offsets) and "Path Check" (straight and turning moves, and a
  replay of the Auto's moves) in `opmodes/test/`. Both showed the Pinpoint accurate to 0.2 in. and 0.1 deg.
- "Loop Check" (`opmodes/test/LoopCheck.java`): drives back and forth and shows the time of each part of the loop,
  with gamepad switches (camera, ask rate, tag processing, log, bulk reads).
- After a deploy, check the new code really runs (for example new log columns): several test runs used old code.

---

## 9. Pedro Pathing: current state

- Pedro is tuned (AutoTune, PR #6, 2026-10-24): `pedro/Constants.java` has no `TODO` left. A. TeleOp and the Old Auto
  start as long as every device `Robot` needs is in the active configuration (`frontLeft`, `frontRight`,
  `backLeft`, `backRight`, `pinpoint`, `intake`, `limelight`, `shooterLeft`, `shooterRight`, `restSwitchLeft`, `restSwitchRight`). The two back distance sensors (`distanceLeft`,
  `distanceRight`) are optional: without them A. TeleOp starts and the shot safety uses the position alone. To test one mechanism without the others, make
  a test OpMode that builds only the subsystems it needs (see `opmodes/test/`).
- A `@Tuner` method in `Tuning.java` must be `static`, take no arguments and return exactly
  `Procedure`, otherwise the app crashes at startup.
- `Drivetrain.RED_DRIVER_FORWARD_DEG` (the Pedro heading of a robot moving away from the red driver)
  still has to be measured on the field.
- Known Pedro 3.0.1 pitfalls: see `TeamCode/docs/top-teams-research.md`.

---

## 10. Building, deploying, checking

| Command | Effect | Robot needed? |
|---|---|---|
| `./gradlew :TeamCode:assembleDebug` | Compiles everything. **Run it after every change** | No |
| `./gradlew :TeamCode:removeSlothRemote installDebug` (VS Code: `Cmd+Shift+B`) | Full install (~40 s) | Yes |
| `./gradlew :TeamCode:deploySloth` (VS Code task "FTC: Hot Reload (Sloth)") | Hot reload (~1 s) | Yes |

On Windows: `.\gradlew.bat` instead of `./gradlew`.

- **Sloth only reloads code in `org.firstinspires.ftc.teamcode`.** After changing a library,
  `build.gradle`, the manifest, `res/` (including the hardware configuration) or `FtcRobotController/`,
  a full install is required. Before a competition: full install, then no more Sloth.
- Values changed in Panels are lost on the next deploy: copy the ones worth keeping into the code.
- Panels: `http://192.168.43.1:8001` (robot Wi-Fi). Pedro AutoTune: `http://192.168.43.1:10158`.
- The computer has no internet while it is connected to the robot's Wi-Fi.

**Never claim a change works on the robot if it has not been tested there.**
"It compiles" and "it works on the robot" are two different things: say which one you checked.

---

## 11. Git and GitHub

- **Never commit directly to `master`.** Create a branch from an up-to-date `master`:
  `feat/...` (feature), `fix/...` (bug fix), `docs/...` (documentation).
- **Only commit, push or open a PR when the person asks for it.**
- Commit messages: a single-line subject in English, in the imperative mood (`Add lift subsystem`),
  like the existing history.
- **The repo is a fork of `FIRST-Tech-Challenge/FtcRobotController`.** A PR must target
  `MantaBots27318/biobuzz`, never FIRST's repo:
  `gh pr create --repo MantaBots27318/biobuzz --base master ...`
- PR descriptions follow `.github/PULL_REQUEST_TEMPLATE.md`.
- The "Build" check (GitHub Actions) must be green, and someone else must review before merging.
- Never commit `.vscode/settings.json`, `local.properties`, or `build/` folders.
- Updating FIRST's SDK: `git fetch upstream`, then `git merge upstream/master`.

### 11b. Keeping the repo healthy (decided 2026-12-16)

GitHub enforces part of this: `master` is protected (a PR, one approving review and the `build` check
are required; no force-push), and a branch is deleted automatically when its PR is merged.

**The team's habits:**

1. **Short-lived branches.** One branch = one piece of work, merged within about a week. A big piece is
   split into several small PRs rather than one branch that lives for a month.
2. **Start fresh.** Before new work: `git switch master && git pull`, then create the branch from there.
   Never keep working on a branch whose PR is already merged: start a new one.
3. **Stay close to `master`.** If `master` moves while a branch is open, merge it into the branch
   (`git merge origin/master`) every few days, not once at the end.
4. **Clear names.** `feat/...`, `fix/...`, `docs/...`, `test/...` plus a few words saying what it is
   (`feat/catapult-three-motors`, not `new-catapult` or `testing`).
5. **Small PRs that say what changed and what was tested on the robot** (template:
   `.github/PULL_REQUEST_TEMPLATE.md`). "Compiles" and "tested on the robot" are two different claims.
6. **Paused or abandoned work.** A branch set aside on purpose is written in `PLAN.md` ("Set aside", with the
   branch name). A dead branch is not kept around: tag it `archive/<branch-name>`, push the tag, then delete
   the branch. The work can still be found from the tag.
7. **Other people's branches belong to them.** Never delete, rebase or push to a teammate's branch without
   asking them.
8. **A rename or clean-up gets its own commit.** Renaming a method (for example `catapultInit` to `init`),
   moving code or reformatting changes many files but no behaviour: commit it alone, with a message that
   says so (`Rename catapultInit to init, no behaviour change`), then commit the real change separately.
   The reviewer skims the rename and reads the feature commit closely (GitHub's "Commits" tab shows one
   commit at a time). Each commit must still build on its own: use the editor's rename tool so every use
   changes at once. A very large rename goes in its own small PR, merged first.

**What Claude does: recommend, never act alone.** At the start of a session and before committing, Claude
checks `git status`, the current branch and how it compares with `origin/master` (`git fetch` first), and
**says so in one or two plain lines** when one of these is true:

- the current branch is `master` and there are changes to commit → suggest a new branch first;
- the current branch's PR is merged, or its remote is gone → suggest switching to an up-to-date `master`;
- local `master` is behind `origin/master` → suggest `git pull`;
- the branch is more than ~7 days old, or more than ~20 commits behind `master` → suggest merging `master`
  in, or splitting the work into a PR now;
- the changes on the branch mix unrelated pieces → suggest separate branches or PRs;
- the changes to commit mix a rename or clean-up with a real change → suggest two commits, the rename first;
- the branch name does not follow the naming habit → mention it, once.

Claude gives the recommendation and the command, then waits: it never deletes branches, rewrites
history, or changes GitHub settings without the person saying yes. A "repo health" request means: list every
local and remote branch, say which are fully merged (safe to delete), which hold unmerged work, and which
belong to someone else, then ask before deleting anything.

---

## 12. Common mistakes to avoid

- Using the Pedro 1/2 API or FTCLib imports (see section 2).
- Calling `hardwareMap.get(...)` in an OpMode.
- Hard-coding a configuration name (`"intake"`) instead of `HardwareNames.INTAKE`.
- Forgetting `registerSubsystem(...)` in `Robot`, `reset()` at the start of `initialize()`, or
  `super.run()` in `run()`.
- Forgetting `TelemetryUtil.withPanels(telemetry)` at the start of a new OpMode's init.
- Calling `follower.update()` anywhere other than `Drivetrain.periodic()`.
- Putting `sleep()` or a waiting `while` loop in an OpMode.
- Testing a button in `run()` to trigger a one-off action instead of using `GamepadEx`.
- Using the Xbox button names (`gamepad1.a`, `Button.X`) instead of the PlayStation ones (`cross`, `square`).
- Making a setting `final` (Panels can no longer change it) or forgetting `@Configurable`.
- Adding a dependency anywhere other than the `dependencies` block of `TeamCode/build.gradle`
  (the `buildscript` block only accepts plugin `classpath` entries).
- Duplicating an OpMode for the red alliance.
- Editing a file from the "Files you must never edit" list.
- Using a Java 9+ feature.

---

## 13. Resources

In the repo:
- `TeamCode/README.md`: rules, wiring, gamepad controls, how a match runs, Git workflow
- `TeamCode/docs/top-teams-research.md`: what the best teams do, roadmap, Sloth in detail,
  Pedro 3.0.1 pitfalls
- `VSCODE_SETUP.md`: setup, deploying, VS Code shortcuts
- `FtcRobotController/src/main/java/org/firstinspires/ftc/robotcontroller/external/samples/`:
  official examples for every sensor and concept

Online:
- Official FTC documentation: https://ftc-docs.firstinspires.org
- SDK Javadoc: https://javadoc.io/doc/org.firstinspires.ftc
- Game Manual 0, a community guide (mechanical and programming): https://gm0.org
- BIOBUZZ manual: https://ftc-resources.firstinspires.org/ftc/game/manual
- Pedro Pathing 3: https://pedropathing.com/docs/pathing and the Quickstart
  https://github.com/Pedro-Pathing/Quickstart
- SolversLib: https://docs.seattlesolvers.com and examples in https://github.com/FTC-23511/SolversLib
  (`examples/` folder)
- Sloth: https://github.com/Dairy-Foundation/Sloth
- Code from top teams (links in `TeamCode/docs/top-teams-research.md`), for example
  https://github.com/6165-MSET-Cuttlefish/BioBuzz (BIOBUZZ, Pedro 3) and
  https://github.com/FTC-23511/Decode-2026 (the SolversLib authors)
