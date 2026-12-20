package org.firstinspires.ftc.teamcode.opmodes.teleop;

import static com.pedropathing.api.Paths.line;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.math.Pose;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.hardware.Gamepad;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.Command;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.DeferredCommand;
import com.seattlesolvers.solverslib.command.FunctionalCommand;
import com.seattlesolvers.solverslib.command.InstantCommand;
import com.seattlesolvers.solverslib.command.RunCommand;
import com.seattlesolvers.solverslib.command.SequentialCommandGroup;
import com.seattlesolvers.solverslib.command.StartEndCommand;
import com.seattlesolvers.solverslib.gamepad.GamepadEx;
import com.seattlesolvers.solverslib.gamepad.GamepadKeys;
import com.seattlesolvers.solverslib.pedroCommand.FollowPathCommand;

import org.firstinspires.ftc.teamcode.field.FieldPositions;
import org.firstinspires.ftc.teamcode.robot.Robot;
import org.firstinspires.ftc.teamcode.subsystems.HiveAim;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.subsystems.ShotSafety;
import org.firstinspires.ftc.teamcode.util.Alliance;
import org.firstinspires.ftc.teamcode.util.AllianceChoice;
import org.firstinspires.ftc.teamcode.util.CsvLog;
import org.firstinspires.ftc.teamcode.util.LoopTimer;
import org.firstinspires.ftc.teamcode.util.MatchState;
import org.firstinspires.ftc.teamcode.util.ShotTable;
import org.firstinspires.ftc.teamcode.util.StartHeadingChoice;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;
import org.firstinspires.ftc.teamcode.vision.WallSafetyLogic;

// The "A." prefix puts the OpMode at the top of the Driver Hub list
@Configurable
@TeleOp(name = "A. TeleOp", group = "Match")
public class MainTeleOp extends CommandOpMode {
    // Gamepad 2: R1 fires the catapult, hold L1 to bypass the wall safety. The buttons are read at INIT
    public static GamepadKeys.Button SHOOT_BUTTON = GamepadKeys.Button.RIGHT_BUMPER;
    // Hold it to shoot even when the safety says no (for when the position is wrong)
    public static GamepadKeys.Button BYPASS_BUTTON = GamepadKeys.Button.LEFT_BUMPER;
    public static long SHOT_SHOWN_MS = 1000;
    // Gamepad 2: L2 pressed further than this makes D-pad up collect at the normal power instead of full
    public static double SLOW_COLLECT_TRIGGER = 0.5;
    public static int REFUSED_RUMBLE_MS = 300;
    public static int UNKNOWN_RUMBLE_MS = 900;
    public static int READY_RUMBLE_MS = 200;
    // Go shoot (hold LEFT_BUMPER on gamepad 1): drives to the shoot spot of the half the robot is in
    // (the spots are in FieldPositions)
    public static long GO_SHOOT_TIMEOUT_MS = 5000;
    // Closer than this to the spot (and turned less than GO_SHOOT_SKIP_DEG), no path is built: it only aims. A tiny
    // path still starts at full power, which jolted the robot on every press at the spot (user, 2026-11-30)
    public static double GO_SHOOT_SKIP_IN = 2;
    public static double GO_SHOOT_SKIP_DEG = 5;
    // R1 takes the catapult push power from the shot table (piece 21) when it has rows and the position is trusted;
    // false = always Shooting.POWER
    public static boolean USE_SHOT_TABLE = true;

    // Protected: "Shot Table Tuner" is this TeleOp with a few more buttons
    protected Robot robot;
    protected GamepadEx operator;
    protected final ShotTable shotTable = new ShotTable();
    private Command goShoot;
    private boolean goShootReadyShown;
    private boolean goShootBlocked;
    private String aimSource = "";
    private final ElapsedTime shotTimer = new ElapsedTime();
    private boolean shotShown;
    private String shotText = "";
    private final AllianceChoice choice = new AllianceChoice();
    private final StartHeadingChoice headingChoice = new StartHeadingChoice();
    protected Alliance alliance = AllianceChoice.DEFAULT;
    private boolean poseFromAuto;
    // What the driver asked for with Triangle; field-centric is only used once the heading is known
    private boolean fieldCentricWanted = true;
    private String headingSource = "";
    private final LoopTimer loopTimer = new LoopTimer();

    // Log of every run: one row per loop, with every button held and pressed (teleop-*.csv)
    private static final String[] BUTTON_NAMES = {"CROSS", "CIRCLE", "SQUARE", "TRIANGLE", "DPAD_UP", "DPAD_DOWN",
            "DPAD_LEFT", "DPAD_RIGHT", "L1", "R1", "SHARE", "OPTIONS", "PS", "L3", "R3", "TOUCHPAD"};
    private final CsvLog log = new CsvLog();
    private final ElapsedTime logClock = new ElapsedTime();
    private long lastRowNs;
    private int lastHeld1, lastHeld2;
    // What the last R1 press did, written once into the next row
    private String shotResult = "";
    private String driveMode = "init";

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        robot = new Robot(hardwareMap);
        shotTable.load();
        // The tags nudge x and y and pull the heading by small steps (at most 20 deg off), but never set or replace it
        // in one go (user, 2026-12-05): a misread HIVE put its tags on the wrong side and the one-time check turned a
        // right D-pad heading by 180 deg
        robot.localizer.setHeadingSetAllowed(false);
        robot.localizer.setPullHeading(true);
        logClock.reset();
        log.open("teleop", "time_ms,phase,loop_ms,g1_held,g2_held,pressed,"
                + "g1_lx,g1_ly,g1_rx,g1_ry,g1_lt,g1_rt,g2_lx,g2_ly,g2_rx,g2_ry,g2_lt,g2_rt,"
                + "catapult_state,catapult_power,shot_result,"
                + "safety_status,safety_gap_in,bypass_held,intake_cmd,flower,"
                + "pose_x,pose_y,heading_deg,pose_trusted,drive_mode,go_shoot,limelight,battery_v,"
                + "heading_off_deg,heading_pull_deg,loc_status");

        // If an Auto just ran, reuse its alliance and pose
        poseFromAuto = MatchState.isFresh();
        // An alliance handed over by the Auto counts as chosen
        if (poseFromAuto) choice.preset(MatchState.alliance());
        alliance = choice.get();

        GamepadEx driver = new GamepadEx(gamepad1);
        operator = new GamepadEx(gamepad2);

        // Driver: use when the robot faces away from the driver
        driver.getGamepadButton(GamepadKeys.Button.BACK).whenPressed(new InstantCommand(() -> {
            robot.drivetrain.resetHeading();
            robot.localizer.setHeadingFromDriver();
            headingSource = "SHARE";
        }));
        // Driver: switches between field-centric and robot-centric
        driver.getGamepadButton(GamepadKeys.Button.TRIANGLE)
                .whenPressed(new InstantCommand(() -> fieldCentricWanted = !fieldCentricWanted));

        // Operator: the intake runs while the button is held
        operator.getGamepadButton(GamepadKeys.Button.CROSS)
                .whenHeld(new StartEndCommand(robot.intake::collect, robot.intake::stop, robot.intake));
        operator.getGamepadButton(GamepadKeys.Button.CIRCLE)
                .whenHeld(new StartEndCommand(robot.intake::eject, robot.intake::stop, robot.intake));
        // Operator: D-pad up collects while held: full power, or the normal power while L2 is held, switching at once
        // when L2 changes (user, 2026-12-05)
        operator.getGamepadButton(GamepadKeys.Button.DPAD_UP).whenHeld(new FunctionalCommand(
                () -> { },
                () -> {
                    if (isSlowCollectHeld()) robot.intake.collect();
                    else robot.intake.collectFast();
                },
                interrupted -> robot.intake.stop(),
                () -> false,
                robot.intake));
        // Operator: D-pad left swaps the red HIVE's two tag groups, for the practice mat where they are the other way
        // round (user, 2026-12-05). Off at every start; never press it on a real field
        operator.getGamepadButton(GamepadKeys.Button.DPAD_LEFT).whenPressed(
                () -> robot.vision.setRedHiveSwapped(!robot.vision.isRedHiveSwapped()));
        // Operator: each press moves the FLOWER intake servo to its other position
        operator.getGamepadButton(GamepadKeys.Button.SQUARE)
                .whenPressed(new InstantCommand(robot.flower::cycle, robot.flower));

        // Operator: defense (user, 2026-12-19): each press raises the catapult to the door stop and holds it there, or
        // drives it back down. No shot while it is up
        operator.getGamepadButton(GamepadKeys.Button.TRIANGLE)
                .whenPressed(new InstantCommand(robot.shooting::toggleDefense, robot.shooting));

        // Servos go to their start position during INIT
        robot.flower.stow();

        // Operator: shoot fires the catapult; the wall safety decides, the bypass overrides it
        operator.getGamepadButton(SHOOT_BUTTON).whenPressed(this::shoot);
        addExtraBindings(driver, operator);

        // Driver: while held, drive to the shoot spot of our half and aim. Letting go cancels it at once
        goShoot = new SequentialCommandGroup(
                new InstantCommand(() -> {
                    goShootReadyShown = false;
                    goShootBlocked = false;
                }),
                new DeferredCommand(this::pathToShootSpot, null),
                new RunCommand(this::aimAtHive, robot.drivetrain));
        driver.getGamepadButton(GamepadKeys.Button.LEFT_BUMPER).whenHeld(goShoot);
    }

    @Override
    public void initialize_loop() {
        choice.update(gamepad1);
        alliance = choice.get();
        telemetry.addLine(choice.line());
        // The scheduler does not run in INIT: this clears the bulk cache
        robot.initLoop();
        telemetry.addData("Log", log.getStatus());
        writeLogRow("init");
        if (poseFromAuto) {
            Pose auto = MatchState.pose();
            telemetry.addData("Pose", "taken from the Auto: x %.1f, y %.1f, heading %.0f deg (%s)", auto.x(), auto.y(),
                    Math.toDegrees(auto.heading()), MatchState.alliance());
        } else if (robot.localizer.hasTeleOpStart()) {
            telemetry.addData("Pose", "set to the TeleOp start spot (see the settings)");
        } else {
            headingChoice.update(gamepad1);
            telemetry.addLine(headingChoice.line());
        }
        telemetry.update();
    }

    @Override
    public void preRun() {
        robot.drivetrain.setAlliance(alliance);
        robot.aim.setAlliance(alliance);
        robot.vision.start();
        if (poseFromAuto) {
            robot.drivetrain.setPose(MatchState.pose());
            // The tags check the Auto's heading once, as they check SHARE
            robot.localizer.checkHeadingWithTags();
            robot.localizer.setPoseKnown(true);
            headingSource = "the Auto";
        } else if (robot.localizer.hasTeleOpStart()) {
            robot.drivetrain.setPose(robot.localizer.teleOpStartPose(alliance));
            robot.localizer.setHeadingKnown(true);
            robot.localizer.setPoseKnown(true);
            headingSource = "the start spot";
        } else if (headingChoice.isChosen()) {
            // Heading told by the driver; the first good tag reading sets the position
            robot.drivetrain.setHeadingFromDriver(headingChoice.offsetDeg());
            robot.localizer.setHeadingFromDriver();
            robot.localizer.setPoseKnown(false);
            headingSource = "the D-pad";
        } else {
            // Nothing chosen: the robot is taken as facing away from the driver (user, 2026-12-05), as a SHARE press
            // at START. The Pinpoint still holds the last run's x and y, so the position is not known
            robot.drivetrain.resetHeading();
            robot.localizer.setHeadingFromDriver();
            robot.localizer.setPoseKnown(false);
            headingSource = "default: facing away from the driver";
        }
    }

    @Override
    public void run() {
        if (headingSource.isEmpty() && robot.localizer.isHeadingKnown()) headingSource = "the tags";
        boolean fieldCentric = fieldCentricWanted && robot.localizer.isHeadingKnown();
        driveMode = fieldCentric ? "field" : "robot";

        // The gamepad axes are inverted relative to Pedro's frame, hence the minus signs.
        // Set the input before super.run() so follower.update() applies it in the same loop.
        // Driver: while RIGHT_BUMPER is held and a tag of our HIVE is in view, the robot turns by itself to face it
        // While go shoot runs, its command drives and the sticks are ignored
        if (!goShoot.isScheduled()) {
            double turn = -gamepad1.right_stick_x;
            if (gamepad1.right_bumper) {
                // The camera when a tag is in view, else the pose when it is trusted, else the stick as usual
                if (robot.aim.hasTarget()) {
                    turn = robot.aim.turnPower();
                    aimSource = "camera";
                } else if (HiveAim.POSE_AIM_ENABLED && robot.localizer.isPoseTrusted()) {
                    turn = robot.aim.turnPowerFromPose(robot.drivetrain.pose());
                    aimSource = "pose";
                } else {
                    aimSource = "none (no tag, position unknown)";
                }
            } else {
                aimSource = "";
            }
            if (fieldCentric) {
                robot.drivetrain.driveFieldCentric(-gamepad1.left_stick_y, -gamepad1.left_stick_x, turn);
            } else {
                robot.drivetrain.driveRobotCentric(-gamepad1.left_stick_y, -gamepad1.left_stick_x, turn);
            }
        }
        super.run();

        loopTimer.tick();
        telemetry.addData("Drive", fieldCentric ? "FIELD-CENTRIC (Triangle to switch)"
                : fieldCentricWanted ? "ROBOT-CENTRIC (field-centric waits for the heading: press SHARE facing away)"
                : "ROBOT-CENTRIC (Triangle to switch)");
        telemetry.addData("Heading", headingSource.isEmpty() ? "UNKNOWN" : "from " + headingSource);
        telemetry.addData("Catapult", robot.shooting.stateName());
        telemetry.addData("Loop", "%.0f Hz", loopTimer.hz());
        telemetry.addData("Battery", "%.1f V", robot.battery.volts());
        // The Pinpoint keeps counting between OpModes, so an unknown position would show the last run's numbers
        telemetry.addData("Pose", robot.localizer.isPoseTrusted() ? robot.drivetrain.pose().toString()
                : (robot.localizer.isHeadingKnown() ? "NOT KNOWN YET: no tag seen yet" : "NOT KNOWN: heading unknown")
                + " (shows " + robot.drivetrain.pose() + ")");
        // The localizer's status is the last thing that happened: after an unplug it would keep saying "corrected"
        telemetry.addData("Tags", robot.vision.isConnected() ? robot.localizer.getStatus()
                : "LIMELIGHT NOT CONNECTED (no camera aim)");
        telemetry.addData("Shot safety", isBypassHeld() ? "BYPASS (safety off, " + robot.shotSafety.line() + ")"
                : robot.shotSafety.line());
        telemetry.addData("Sensors", robot.shotSafety.sensorsLine());
        String sensorNotes = robot.shotSafety.sensorNotes();
        if (!sensorNotes.isEmpty()) telemetry.addLine(sensorNotes);
        telemetry.addData("Sensor read", "%.1f ms (worst %.1f)", robot.shotSafety.sensorReadMs(),
                robot.shotSafety.worstSensorReadMs());
        if (shotShown && shotTimer.milliseconds() < SHOT_SHOWN_MS) telemetry.addLine(shotText);
        if (goShoot.isScheduled()) {
            telemetry.addData("Go shoot", goShootBlocked ? "POSITION NOT KNOWN: not driving, aiming only (let a tag in)"
                    : goShootReadyShown ? "aimed" : "driving or aiming");
        }
        telemetry.addData("Aim", "%s, error %.1f deg%s", robot.aim.getTargetName(), robot.aim.getErrorDeg(),
                robot.aim.isAimed() ? " (aimed)" : "");
        if (aimSource.equals("pose")) {
            telemetry.addData("R1 aim", "from the pose (no tag in view), error %.1f deg", robot.aim.getPoseErrorDeg());
        } else if (!aimSource.isEmpty()) {
            telemetry.addData("R1 aim", aimSource);
        }
        if (robot.vision.isRedHiveSwapped()) {
            telemetry.addLine("RED HIVE TAGS SWAPPED (practice mat only; gamepad 2 D-pad left to undo)");
        }
        telemetry.addData("Flower intake", robot.flower.status());
        telemetry.addData("Shot", shotLine());
        addExtraTelemetry();
        telemetry.addData("Log", log.getStatus());
        telemetry.update();
        writeLogRow("run");
    }

    @Override
    public void end() {
        robot.vision.stop();
        log.close();
    }

    private boolean isBypassHeld() {
        return operator.getGamepadButton(BYPASS_BUTTON).get();
    }

    /** Fires the catapult. A refused shot rumbles the operator's gamepad (only the one who pressed R1). */
    private void shoot() {
        if (isBypassHeld()) {
            // The bypass skips the wall safety: it just fires
            double power = powerForShot();
            robot.shooting.shoot(power);
            showShot(String.format("SHOT (bypass), power %.2f", power));
            shotResult = String.format("SHOT (bypass) power %.2f", power);
        } else if (robot.shotSafety.isSafe()) {
            double power = powerForShot();
            robot.shooting.shoot(power);
            showShot(String.format("SHOT, power %.2f", power));
            shotResult = String.format("SHOT power %.2f", power);
        } else if (robot.shotSafety.status() == ShotSafety.Status.POSITION_UNKNOWN) {
            gamepad2.rumble(UNKNOWN_RUMBLE_MS);
            shotResult = "refused: position unknown";
        } else {
            gamepad2.rumble(REFUSED_RUMBLE_MS);
            shotResult = "refused: too close to a wall";
        }
    }

    private static int heldMask(Gamepad g) {
        boolean[] b = {g.cross, g.circle, g.square, g.triangle, g.dpad_up, g.dpad_down, g.dpad_left, g.dpad_right,
                g.left_bumper, g.right_bumper, g.share, g.options, g.ps, g.left_stick_button, g.right_stick_button,
                g.touchpad};
        int mask = 0;
        for (int i = 0; i < b.length; i++) if (b[i]) mask |= 1 << i;
        return mask;
    }

    private static void appendNames(StringBuilder out, int mask, String prefix) {
        for (int i = 0; i < BUTTON_NAMES.length; i++) {
            if ((mask & (1 << i)) == 0) continue;
            if (out.length() > 0) out.append(' ');
            out.append(prefix).append(BUTTON_NAMES[i]);
        }
    }

    private static double r2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    /** One row per loop. Cheap on purpose: the text is built only from two bit masks. */
    private boolean isSlowCollectHeld() {
        return gamepad2.left_trigger > SLOW_COLLECT_TRIGGER;
    }

    private void writeLogRow(String phase) {
        long now = System.nanoTime();
        double loopMs = lastRowNs == 0 ? 0 : (now - lastRowNs) / 1e6;
        lastRowNs = now;
        int held1 = heldMask(gamepad1), held2 = heldMask(gamepad2);
        StringBuilder h1 = new StringBuilder(), h2 = new StringBuilder(), pressed = new StringBuilder();
        appendNames(h1, held1, "");
        appendNames(h2, held2, "");
        appendNames(pressed, held1 & ~lastHeld1, "g1:");
        appendNames(pressed, held2 & ~lastHeld2, "g2:");
        lastHeld1 = held1;
        lastHeld2 = held2;
        Pose pose = robot.drivetrain.pose();
        boolean poseOk = pose != null;
        String intakeCmd = gamepad2.dpad_up ? (isSlowCollectHeld() ? "collect (L2)" : "collect fast") : gamepad2.cross ? "collect" : gamepad2.circle ? "eject" : "off";
        log.row(Math.round(logClock.milliseconds()), phase, r2(loopMs),
                h1, h2, pressed,
                r2(gamepad1.left_stick_x), r2(gamepad1.left_stick_y), r2(gamepad1.right_stick_x),
                r2(gamepad1.right_stick_y), r2(gamepad1.left_trigger), r2(gamepad1.right_trigger),
                r2(gamepad2.left_stick_x), r2(gamepad2.left_stick_y), r2(gamepad2.right_stick_x),
                r2(gamepad2.right_stick_y), r2(gamepad2.left_trigger), r2(gamepad2.right_trigger),
                robot.shooting.stateName(), r2(robot.shooting.power()),
                shotResult, robot.shotSafety.status(), r2(robot.shotSafety.gapIn()), isBypassHeld(), intakeCmd,
                robot.flower.status(),
                poseOk ? r2(pose.x()) : "", poseOk ? r2(pose.y()) : "",
                poseOk ? r2(Math.toDegrees(pose.heading())) : "", robot.localizer.isPoseTrusted(), driveMode,
                goShoot != null && goShoot.isScheduled(), robot.vision.isConnected(), r2(robot.battery.volts()),
                r2(robot.localizer.getHeadingDisagreementDeg()), r2(robot.localizer.getLastHeadingPullDeg()),
                robot.localizer.getStatus());
        shotResult = "";
    }

    /** Distance from the robot to our HIVE's centre, from the trusted position; NaN while it is not trusted. */
    protected double hiveDistanceIn() {
        if (!robot.localizer.isPoseTrusted()) return Double.NaN;
        Pose here = robot.drivetrain.pose();
        if (here == null || Double.isNaN(here.x()) || Double.isNaN(here.y())) return Double.NaN;
        return ShotTable.distanceToHive(here.x(), here.y(), alliance);
    }

    /** The push power R1 uses: the shot table's for this distance and battery, else Shooting.POWER. */
    protected double powerForShot() {
        if (!USE_SHOT_TABLE || shotTable.isEmpty()) return Shooting.POWER;
        double fromTable = shotTable.powerFor(hiveDistanceIn(), robot.battery.volts());
        return Double.isNaN(fromTable) ? Shooting.POWER : fromTable;
    }

    /** Where R1's power comes from right now, for the Driver Hub. */
    protected String shotLine() {
        if (!USE_SHOT_TABLE) return String.format("power %.2f (shot table off)", Shooting.POWER);
        if (shotTable.isEmpty()) {
            return String.format("power %.2f (shot table %s)", Shooting.POWER, shotTable.status());
        }
        double d = hiveDistanceIn();
        if (Double.isNaN(d)) {
            return String.format("power %.2f (position not known: shot table not used)", Shooting.POWER);
        }
        return String.format("power %.2f from the shot table, %.0f in from the HIVE%s", powerForShot(), d,
                shotTable.batteryTooLow(d, robot.battery.volts()) ? " (BATTERY TOO LOW for this distance)" : "");
    }

    /** "Shot Table Tuner" adds its buttons here. */
    protected void addExtraBindings(GamepadEx driver, GamepadEx operator) {
    }

    /** "Shot Table Tuner" adds its lines here, before the log line. */
    protected void addExtraTelemetry() {
    }

    private void showShot(String text) {
        shotText = text;
        shotShown = true;
        shotTimer.reset();
    }

    /** The shoot spot of the half the robot is in, as a path from where it is now. */
    private Command pathToShootSpot() {
        // The Pinpoint keeps the last run's numbers until a tag (or an Auto) gives the position: never drive from
        // them. It still aims with the camera, which needs no position
        if (!robot.localizer.isPoseTrusted()) {
            goShootBlocked = true;
            gamepad1.rumble(UNKNOWN_RUMBLE_MS);
            return new InstantCommand();
        }
        Pose here = robot.drivetrain.pose();
        if (here == null || Double.isNaN(here.x()) || Double.isNaN(here.y())) return new InstantCommand();
        // The spots are written for blue and turned for red; red's field is blue's rotated by 180 degrees
        double blueY = alliance == Alliance.BLUE ? here.y() : WallSafetyLogic.FIELD_SIZE_IN - here.y();
        Pose spot = blueY < WallSafetyLogic.FIELD_SIZE_IN / 2
                ? FieldPositions.shootSpotFarStartSide(alliance)
                : FieldPositions.shootSpotAudienceStartSide(alliance);
        double distance = Math.hypot(spot.x() - here.x(), spot.y() - here.y());
        double turnDeg = Math.abs(Math.toDegrees(Math.atan2(Math.sin(spot.heading() - here.heading()),
                Math.cos(spot.heading() - here.heading()))));
        if (distance < GO_SHOOT_SKIP_IN && turnDeg < GO_SHOOT_SKIP_DEG) return new InstantCommand();
        // Full speed on every trip (user, 2026-11-30): Pedro brakes by itself, and short trips never reach top speed
        // holdEnd false: when cancelled or timed out the follower stops, then the sticks take over
        return new FollowPathCommand(robot.drivetrain.follower, line(here, spot).linear(here, spot), false)
                .withTimeout(GO_SHOOT_TIMEOUT_MS);
    }

    /** Turns toward the HIVE while a tag is in view; without one the robot stays still where the path left it. */
    private void aimAtHive() {
        // The last manual power stays applied, so losing the tag mid-turn must send a stop, not nothing. With no tag,
        // the pose finishes the turn (the path can end before its heading is reached)
        double turn = robot.aim.hasTarget() ? robot.aim.turnPower()
                : robot.localizer.isPoseTrusted() ? robot.aim.turnPowerFromPose(robot.drivetrain.pose()) : 0;
        robot.drivetrain.driveFieldCentric(0, 0, turn);
        if (!robot.aim.hasTarget()) return;
        if (robot.aim.isAimed() && !goShootReadyShown) {
            goShootReadyShown = true;
            gamepad1.rumble(READY_RUMBLE_MS);
        }
    }
}
