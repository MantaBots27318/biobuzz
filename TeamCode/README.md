# MantaBots 27318 code: BIOBUZZ 2026-2027

All of the team's code lives in `TeamCode/`. We never edit `FtcRobotController/`, the Gradle files at the
root, or FIRST's `README.md`: they are replaced with every SDK update.

Libraries: [Pedro Pathing 3](https://pedropathing.com/docs/pathing) (paths) and
[SolversLib](https://docs.seattlesolvers.com) (commands and subsystems), declared in `TeamCode/build.gradle`.

What we learned from the best teams, and the priority list: [docs/top-teams-research.md](docs/top-teams-research.md).

## Structure

```
teamcode/
├── opmodes/
│   ├── teleop/MainTeleOp     "A. TeleOp", the match TeleOp
│   ├── auto/FarStartAuto     "A. Auto: far start", the match Auto (one for both alliances, Square = blue, Circle = red)
│   ├── auto/AudienceStartAuto "A. Auto: audience start", the close start (shoots right away, parks in the LOADING ZONE)
│   ├── auto/MainAuto         "Old Auto (placeholder)", group Test: the first template, placeholder poses
│   └── test/                 SystemCheck (pre-match check), SlothTest…
├── subsystems/               1 class = 1 mechanism (Drivetrain, Intake…)
├── robot/
│   ├── Robot                 creates every subsystem, enables bulk reads
│   ├── BatteryVoltage        battery voltage (re-read every 500 ms) and compensation
│   └── HardwareNames         every Driver Hub configuration name
├── field/FieldPositions      every start, shoot spot and park position (blue side, turned for red), editable in Panels
├── pedro/
│   ├── Constants             Pedro settings (AutoTune output)
│   ├── Tuning                registered AutoTune procedures
│   └── procedures/           copied from the Pedro Quickstart, do not edit
└── util/                     Alliance, MatchState, TelemetryUtil, LoopTimer…
```

The script `scripts/update-pedro-procedures.sh` replaces `pedro/procedures/` with the latest version of the
Pedro Quickstart and records the revision in `pedro/procedures/QUICKSTART_REV`. Run it when Pedro releases an
update, then make a separate commit.

## During a match

1. **Auto** ("A. Auto: far start"): choose the alliance during init (Square = blue, Circle = red). Until a button is
   pressed the screen shows `ALLIANCE NOT CHOSEN: RED by default`. On every loop, the Auto saves its pose and
   alliance (`MatchState`). Make sure the catapult is down before START; once our HIVE cell is seen up the Auto fires it (3 balls).
   Each path has a time limit (`PATH_TIMEOUT_MS`); at `PARK_START_BY_S` (26 s after
   START) at the latest the robot stops scoring and parks (at full speed if that late), and everything stops at
   `AUTO_END_S` (29.5 s).
2. **TeleOp** ("A. TeleOp", preselected at the end of the Auto): it reuses the Auto's pose and alliance if
   the Auto ran less than 3 minutes ago. Otherwise, place the robot facing away from the driver and choose
   the alliance during init (RED if nobody presses a button, with a warning). BACK (gamepad 1) resets the heading when the robot faces away from the driver.
3. After a Sloth reload or an app restart, `MatchState` is empty: the TeleOp falls back to the
   "robot facing away from the driver" case.

To set once on the field: `Drivetrain.RED_DRIVER_FORWARD_DEG`, the Pedro heading of a robot moving away from
the red driver (editable live in Panels, then copy it into the code).

**In the pits**: run "System Check" (Test group) to spin every motor and servo one by one and check that it
is plugged in correctly.

## Gamepad controls

Keep this up to date with every control change in `MainTeleOp`: it is the drivers' reference.

We drive with PlayStation controllers, so buttons go by their PlayStation names: Cross, Circle, Square, Triangle
(the Xbox A, B, X, Y). BACK is the SHARE button.

| Gamepad | Input | Action |
|---|---|---|
| 1 (driver) | Left stick | Movement: field-centric (forward = away from the driver) or robot-centric (forward = the robot's front) |
| 1 (driver) | Right stick (X axis) | Rotation |
| 1 (driver) | Press Triangle | Switch field-centric / robot-centric (field-centric at start; robot-centric until the heading is known) |
| 1 (driver) | BACK (SHARE) | Reset the heading: press it when the robot faces away from the driver |
| 1 (driver) | Hold RIGHT_BUMPER (R1) | Turn by itself to face our HIVE: with the camera when a tag is in view (the up CELL), else from the robot's position when it is known (the HIVE's centre); position unknown and no tag: the right stick turns as usual. The right stick turns again on release |
| 1 (driver) | Hold LEFT_BUMPER (L1) | Go shoot: drives to the shoot spot of the half of the field the robot is in (back edge 12 in. off the wall, in line with our HIVE, facing it), then turns to aim if a tag is in view; one short rumble when aimed. Letting go stops it and the sticks drive again. With the position not known yet (no Auto before, no tag seen), it does not drive: long rumble, it only aims |
| 1 (driver) | Square / Circle during init | Choose the blue / red alliance |
| 1 (driver) | D-pad during init (TeleOp with no Auto before it) | Which way the robot faces, from the driver's view: Up = away from me, Left = my left, Down = toward me, Right = my right. Nothing pressed: taken as facing away from you |
| 2 (operator) | Hold Cross | Intake: collect (half power) |
| 2 (operator) | Hold Circle | Intake: eject |
| 2 (operator) | Hold D-pad up | Intake: collect at full power; with L2 held too, at the normal power (switches at once) |
| 2 (operator) | Press D-pad left | Practice mat only: swap the red HIVE's two tag groups (30-33 and 34-37), for a mat where they are the other way round. Each press switches it; a warning line shows while it is on. Off at every start |
| 2 (operator) | RIGHT_BUMPER (R1) | Shoot: full power to the release angle, a brake, then the motors drive the arm back down by themselves; R1 is ignored until it is down. Refused (short rumble) if a back corner is or will be less than 10 in. from a wall; long rumble on gamepad 2 if the position is unknown. The driver's gamepad never rumbles for R1 |
| 2 (operator) | Hold LEFT_BUMPER (L1) | Bypass: while held, R1 fires right away with no check at all (not armed, wall safety, position) |
| 2 (operator) | Press Triangle | Defense: raises the catapult to the door stop and holds it there; press again to bring it back down. R1 does nothing while it is up |
| 2 (operator) | Press Square | FLOWER intake servo: switch between stowed and the FLOWER position (stowed at INIT) |

R1's catapult push power comes from the shot table (`/sdcard/FIRST/biobuzz/shottable.csv`) for the robot's distance
to our HIVE (scaled to the battery), when the table has rows and the position is known; else `Shooting.POWER`. The "Shot" line
on the Driver Hub says which. **"Shot Table Tuner"** (group Test) fills the table: it is A. TeleOp with the same
controls, except R1 always uses `POWER` from Panels, gamepad 2 D-pad right saves "this distance -> `POWER`" (with the
battery voltage), and gamepad 2 D-pad down deletes the row nearest to this distance.

## Rules

- **An OpMode never touches the `hardwareMap`.** It creates a `Robot` and calls the subsystems.
- **Every subsystem has a high-level API** (`intake.collect()`, not `motor.set(1.0)` in an OpMode).
  Settings (`public static`) are at the top of the class, with the unit in the name when useful.
- **Nothing blocks the loop**: no `sleep()`, no waiting `while`. Use commands
  (`WaitCommand`, `SequentialCommandGroup`, `StartEndCommand`…).
- **`follower.update()` is called in exactly one place**: `Drivetrain.periodic()`.
- **Watch the loop rate** ("Loop" telemetry). If it drops after a change, that change is the cause.
- **Java naming**: `PascalCase` for classes, `camelCase` for methods, `UPPER_SNAKE` for constants.
- **Code comments and telemetry are in English.**
- **PlayStation button names only** (`gamepad1.cross`, `Button.CIRCLE`…, never `a`/`b`/`x`/`y`): the "Build"
  check fails otherwise (`scripts/check-button-names.sh`).
- Old test OpModes get `@Disabled` or are deleted. Git keeps the history, so no commented-out code.

## Wiring

The configuration lives in the code: `TeamCode/src/main/res/xml/biobuzz_robot.xml`. After a full install,
activate "biobuzz_robot" on the Driver Hub (Configure Robot). It cannot be edited there: change the file,
this table and `robot/HardwareNames.java` together.

| Name (config)  | Type              | Hub              | Port |
|----------------|-------------------|------------------|------|
| `backLeft`     | Motor             | Expansion Hub    | 0    |
| `frontLeft`    | Motor             | Expansion Hub    | 1    |
| `shooterLeft`  | Motor             | Expansion Hub    | 2    |
| `shooterLeft2` | Motor             | Control Hub      | 3    |
| `intake`       | Motor             | Expansion Hub    | 3    |
| `shooterRight` | Motor             | Control Hub      | 0    |
| `frontRight`   | Motor             | Control Hub      | 1    |
| `backRight`    | Motor             | Control Hub      | 2    |
| `flowerIntake` | Servo             | Control Hub      | 5    |
| `pinpoint`     | goBILDA Pinpoint  | Control Hub I2C  | bus 1 |
| `limelight`    | Limelight 3A      | Control Hub USB  | -    |
| `distanceLeft` | REV 2M Distance Sensor, left plate, facing back (optional: the TeleOp starts without it) | Expansion Hub I2C | bus 2 |
| `distanceRight`| REV 2M Distance Sensor, right plate, facing back: **out of the configuration since 2026-11-29** (to add back later) | Control Hub I2C | bus 2 |
| `restSwitchLeft` | Digital (catapult rest switch) | Expansion Hub | digital 1 |
| `restSwitchRight`| Digital (catapult rest switch) | Control Hub   | digital 1 |

## Owners

Every mechanism has an owner: they know its code, review the PRs that touch it and can fix it at a
competition. Everyone can change any code, but with the owner's review.

| Part                           | Owner | Backup |
|--------------------------------|-------|--------|
| Drivetrain + Pedro tuning      |       |        |
| Intake                         |       |        |
| Auto (paths)                   |       |        |
| CI / Git / SDK updates         |       |        |

## Pedro tuning (once the drivetrain drives)

1. Create the configuration on the Driver Hub with the names from `HardwareNames`.
2. Run AutoTune in this order: **Mecanum Tuner, then Pinpoint Tuner, then Foresight Tuner, then Tests**
   (see the [Pedro docs](https://pedropathing.com/docs/pathing/tuning)).
3. Paste the code generated by each tuner into `pedro/Constants.java` (where it says `TODO`).

Until the Foresight Tuner has been run, the TeleOp and the Auto refuse to start with an explicit message.

## Panels and Sloth

- **Panels** (live tuning and telemetry): connect to the robot's Wi-Fi and open
  `http://192.168.43.1:8001` in the browser. Panels only shows the telemetry it is sent: every OpMode
  starts its init with `telemetry = TelemetryUtil.withPanels(telemetry);`, which sends each line to both the
  Driver Hub and Panels. Values changed in Panels are lost on the next deploy: copy the ones worth keeping
  into the code.
- **Sloth** (hot reload): after a full install, the `deploySloth` task (VS Code:
  **FTC: Hot Reload (Sloth)**) sends only the `teamcode` code in a second or two. Wait for the load to
  finish before pressing INIT.
- **A full install is required** after changing a library or a `build.gradle`, `FtcRobotController/`, the
  manifest or `res/` (including the hardware configuration), and before every competition.
- If old code keeps coming back: `adb shell rm -rf /storage/emulated/0/FIRST/dairy/sloth/*`.
- The Sloth version, the Load plugin version and the Panels prefix (`0.3.2+…`) must stay identical.

## Git workflow

1. Create a branch: `git switch -c feat/thing-name`
2. Make small commits with clear messages (`Add lift PID`, not `fix`)
3. Push, then open a pull request to `master`
4. Merge only when the "Build" check is green and someone else has reviewed it
5. Before every competition: `git tag competition-name`, then `git push --tags`

At a competition, only deploy committed code, so you always know what runs on the robot.

### Updating the FIRST SDK

```bash
git fetch upstream
git merge upstream/master
```

### Updating Pedro or SolversLib

Change the versions in `TeamCode/build.gradle`. For Pedro, also run `scripts/update-pedro-procedures.sh` to
refresh `pedro/procedures/` from the [Quickstart](https://github.com/Pedro-Pathing/Quickstart).


A. TeleOp writes a log of every run, `teleop-*.csv`, to `/sdcard/FIRST/biobuzz/` on the Control Hub: one row per loop with every button held and pressed on both gamepads, the catapult, the shot safety and the pose. Pull it with `adb pull /sdcard/FIRST/biobuzz`.
