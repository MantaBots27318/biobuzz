package org.firstinspires.ftc.teamcode.opmodes.teleop;

import static com.pedropathing.api.Paths.line;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.api.PoseFactory;
import com.pedropathing.math.Pose;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.Command;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.DeferredCommand;
import com.seattlesolvers.solverslib.command.InstantCommand;
import com.seattlesolvers.solverslib.command.RunCommand;
import com.seattlesolvers.solverslib.command.SequentialCommandGroup;
import com.seattlesolvers.solverslib.command.StartEndCommand;
import com.seattlesolvers.solverslib.gamepad.GamepadEx;
import com.seattlesolvers.solverslib.gamepad.GamepadKeys;
import com.seattlesolvers.solverslib.pedroCommand.FollowPathCommand;

import org.firstinspires.ftc.teamcode.robot.Robot;
import org.firstinspires.ftc.teamcode.subsystems.ShotSafety;
import org.firstinspires.ftc.teamcode.util.Alliance;
import org.firstinspires.ftc.teamcode.util.AllianceChoice;
import org.firstinspires.ftc.teamcode.util.LoopTimer;
import org.firstinspires.ftc.teamcode.util.MatchState;
import org.firstinspires.ftc.teamcode.util.StartHeadingChoice;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;
import org.firstinspires.ftc.teamcode.vision.TagMap;
import org.firstinspires.ftc.teamcode.vision.WallSafetyLogic;

// The "A." prefix puts the OpMode at the top of the Driver Hub list
@Configurable
@TeleOp(name = "A. TeleOp", group = "Match")
public class MainTeleOp extends CommandOpMode {
    // Gamepad 2 placeholders until the co-coder's mechanism list is final. The buttons are read at INIT
    public static GamepadKeys.Button SHOOT_BUTTON = GamepadKeys.Button.RIGHT_BUMPER;
    // Hold it to shoot even when the safety says no (for when the position is wrong)
    public static GamepadKeys.Button BYPASS_BUTTON = GamepadKeys.Button.LEFT_BUMPER;
    public static long SHOT_SHOWN_MS = 1000;
    public static int REFUSED_RUMBLE_MS = 300;
    public static int UNKNOWN_RUMBLE_MS = 900;
    public static int READY_RUMBLE_MS = 200;
    // Go shoot (hold LEFT_BUMPER on gamepad 1): the back edge ends this far off the wall of the half the robot is in
    public static double GO_SHOOT_BACK_GAP_IN = 12;
    public static long GO_SHOOT_TIMEOUT_MS = 5000;
    // Closer than this to the spot (and turned less than GO_SHOOT_SKIP_DEG), no path is built: it only aims. A tiny
    // path still starts at full power, which jolted the robot on every press at the spot (user, 2026-11-30)
    public static double GO_SHOOT_SKIP_IN = 2;
    public static double GO_SHOOT_SKIP_DEG = 5;

    private Robot robot;
    private GamepadEx operator;
    private Command goShoot;
    private boolean goShootReadyShown;
    private boolean goShootBlocked;
    private final ElapsedTime shotTimer = new ElapsedTime();
    private boolean shotShown;
    private final AllianceChoice choice = new AllianceChoice();
    private final StartHeadingChoice headingChoice = new StartHeadingChoice();
    private Alliance alliance = AllianceChoice.DEFAULT;
    private boolean poseFromAuto;
    // What the driver asked for with Triangle; field-centric is only used once the heading is known
    private boolean fieldCentricWanted = true;
    private String headingSource = "";
    private final LoopTimer loopTimer = new LoopTimer();

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        robot = new Robot(hardwareMap);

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
        // Operator: each press moves the FLOWER intake servo to its other position
        operator.getGamepadButton(GamepadKeys.Button.SQUARE)
                .whenPressed(new InstantCommand(robot.flower::cycle, robot.flower));

        // Servos go to their start position during INIT
        robot.flower.stow();

        // Operator: shoot is a placeholder (no shooter yet); the wall safety decides, the bypass overrides it
        operator.getGamepadButton(SHOOT_BUTTON).whenPressed(this::shoot);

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
        if (poseFromAuto) {
            telemetry.addData("Pose", "taken from the Auto");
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
            robot.localizer.setHeadingKnown(true);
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
            // Nothing known: robot-centric until agreeing tag readings set the heading and the position. The
            // Pinpoint still holds the last run's x and y, so they are not known either
            robot.localizer.setHeadingKnown(false);
            robot.localizer.setPoseKnown(false);
        }
    }

    @Override
    public void run() {
        if (headingSource.isEmpty() && robot.localizer.isHeadingKnown()) headingSource = "the tags";
        boolean fieldCentric = fieldCentricWanted && robot.localizer.isHeadingKnown();

        // The gamepad axes are inverted relative to Pedro's frame, hence the minus signs.
        // Set the input before super.run() so follower.update() applies it in the same loop.
        // Driver: while RIGHT_BUMPER is held and a tag of our HIVE is in view, the robot turns by itself to face it
        // While go shoot runs, its command drives and the sticks are ignored
        if (!goShoot.isScheduled()) {
            boolean aiming = gamepad1.right_bumper && robot.aim.hasTarget();
            double turn = aiming ? robot.aim.turnPower() : -gamepad1.right_stick_x;
            if (fieldCentric) {
                robot.drivetrain.driveFieldCentric(-gamepad1.left_stick_y, -gamepad1.left_stick_x, turn);
            } else {
                robot.drivetrain.driveRobotCentric(-gamepad1.left_stick_y, -gamepad1.left_stick_x, turn);
            }
        }
        super.run();

        loopTimer.tick();
        telemetry.addData("Drive", fieldCentric ? "FIELD-CENTRIC (Triangle to switch)"
                : fieldCentricWanted ? "ROBOT-CENTRIC (field-centric waits for the heading: show a tag)"
                : "ROBOT-CENTRIC (Triangle to switch)");
        telemetry.addData("Heading", headingSource.isEmpty() ? "UNKNOWN" : "from " + headingSource);
        telemetry.addData("Loop", "%.0f Hz", loopTimer.hz());
        telemetry.addData("Battery", "%.1f V", robot.battery.volts());
        // The Pinpoint keeps counting between OpModes, so an unknown position would show the last run's numbers
        telemetry.addData("Pose", robot.localizer.isPoseTrusted() ? robot.drivetrain.pose().toString()
                : (robot.localizer.isHeadingKnown() ? "NOT KNOWN YET: no tag seen yet" : "NOT KNOWN YET: heading unknown")
                + " (shows " + robot.drivetrain.pose() + ")");
        // The localizer's status is the last thing that happened: after an unplug it would keep saying "corrected"
        telemetry.addData("Tags", robot.vision.isConnected() ? robot.localizer.getStatus()
                : "LIMELIGHT NOT CONNECTED (Pinpoint only)");
        telemetry.addData("Shot safety", isBypassHeld() ? "BYPASS (safety off, " + robot.shotSafety.line() + ")"
                : robot.shotSafety.line());
        telemetry.addData("Sensors", robot.shotSafety.sensorsLine());
        String sensorNotes = robot.shotSafety.sensorNotes();
        if (!sensorNotes.isEmpty()) telemetry.addLine(sensorNotes);
        telemetry.addData("Sensor read", "%.1f ms (worst %.1f)", robot.shotSafety.sensorReadMs(),
                robot.shotSafety.worstSensorReadMs());
        if (shotShown && shotTimer.milliseconds() < SHOT_SHOWN_MS) telemetry.addLine("SHOT (placeholder)");
        if (goShoot.isScheduled()) {
            telemetry.addData("Go shoot", goShootBlocked ? "POSITION NOT KNOWN: not driving, aiming only (let a tag in)"
                    : goShootReadyShown ? "aimed" : "driving or aiming");
        }
        telemetry.addData("Aim", "%s, error %.1f deg%s", robot.aim.getTargetName(), robot.aim.getErrorDeg(),
                robot.aim.isAimed() ? " (aimed)" : "");
        telemetry.addData("Flower intake", robot.flower.status());
        telemetry.update();
    }

    @Override
    public void end() {
        robot.vision.stop();
    }

    private boolean isBypassHeld() {
        return operator.getGamepadButton(BYPASS_BUTTON).get();
    }

    /** The shot is a placeholder: a line on the Driver Hub. A refused shot rumbles both controllers. */
    private void shoot() {
        if (isBypassHeld() || robot.shotSafety.isSafe()) {
            shotShown = true;
            shotTimer.reset();
        } else if (robot.shotSafety.status() == ShotSafety.Status.POSITION_UNKNOWN) {
            rumbleBoth(UNKNOWN_RUMBLE_MS);
        } else {
            rumbleBoth(REFUSED_RUMBLE_MS);
        }
    }

    private void rumbleBoth(int ms) {
        gamepad1.rumble(ms);
        gamepad2.rumble(ms);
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
        double backToCentre = GO_SHOOT_BACK_GAP_IN + ShotSafety.BACK_EDGE_BEHIND_TRACKED_IN;
        PoseFactory p = alliance.poses();
        Pose spot = blueY < WallSafetyLogic.FIELD_SIZE_IN / 2
                ? p.of(TagMap.PIVOT_X_IN, backToCentre, 90)
                : p.of(TagMap.PIVOT_X_IN, WallSafetyLogic.FIELD_SIZE_IN - backToCentre, 270);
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
        // The last manual power stays applied, so losing the tag mid-turn must send a stop, not nothing
        double turn = robot.aim.hasTarget() ? robot.aim.turnPower() : 0;
        robot.drivetrain.driveFieldCentric(0, 0, turn);
        if (!robot.aim.hasTarget()) return;
        if (robot.aim.isAimed() && !goShootReadyShown) {
            goShootReadyShown = true;
            gamepad1.rumble(READY_RUMBLE_MS);
        }
    }
}
