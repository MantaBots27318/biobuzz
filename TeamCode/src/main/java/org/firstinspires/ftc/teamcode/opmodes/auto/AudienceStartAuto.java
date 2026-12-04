package org.firstinspires.ftc.teamcode.opmodes.auto;

import static com.pedropathing.api.Paths.curve;
import static com.pedropathing.api.Paths.line;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.math.Pose;
import com.pedropathing.paths.interpolator.Interpolator;
import com.pedropathing.utils.Angle;
import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.Command;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.CommandScheduler;
import com.seattlesolvers.solverslib.command.ConditionalCommand;
import com.seattlesolvers.solverslib.command.DeferredCommand;
import com.seattlesolvers.solverslib.command.InstantCommand;
import com.seattlesolvers.solverslib.command.ParallelDeadlineGroup;
import com.seattlesolvers.solverslib.command.ParallelRaceGroup;
import com.seattlesolvers.solverslib.command.SequentialCommandGroup;
import com.seattlesolvers.solverslib.command.WaitCommand;
import com.seattlesolvers.solverslib.command.WaitUntilCommand;

import org.firstinspires.ftc.teamcode.field.FieldPositions;
import org.firstinspires.ftc.teamcode.robot.BatteryVoltage;
import org.firstinspires.ftc.teamcode.robot.BulkCache;
import org.firstinspires.ftc.teamcode.subsystems.Drivetrain;
import org.firstinspires.ftc.teamcode.subsystems.FlowerIntake;
import org.firstinspires.ftc.teamcode.subsystems.Hives;
import org.firstinspires.ftc.teamcode.subsystems.Intake;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.subsystems.TagLocalizer;
import org.firstinspires.ftc.teamcode.subsystems.Vision;
import org.firstinspires.ftc.teamcode.util.Alliance;
import org.firstinspires.ftc.teamcode.util.AllianceChoice;
import org.firstinspires.ftc.teamcode.util.CsvLog;
import org.firstinspires.ftc.teamcode.util.LoopTimer;
import org.firstinspires.ftc.teamcode.util.MatchState;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * "Audience start" (the close start, from the teammate's AutoPath): the robot starts with its back on the audience
 * wall (red x = 56) with 2 balls in the armed catapult and 2 in the intake. It drives to the shoot spot and fires
 * (no HIVE check, user 2026-12-03); arms, runs the intake FEED_INTAKE_MS to feed the 2 waiting balls and fires again;
 * arms and curves to the garden (the corner of the red and audience walls for red) with the intake running once the
 * catapult is armed, stops there GARDEN_INTAKE_MS, drives back to the shoot spot (intake still running), fires a
 * third time, then curves into the LOADING ZONE. The intake never runs before the catapult is armed, and is stopped
 * before every shot and before parking. The Limelight only feeds the tag position fix (no aiming).
 *
 * Positions come from field/FieldPositions. Written for blue and turned for red: the red start on the audience wall is
 * the blue start on the FAR wall, so the shoot spot is the one of the blue far half.
 * Not tested on the robot.
 */
@Configurable
@Autonomous(name = "A. Auto: audience start", group = "Match", preselectTeleOp = "A. TeleOp")
public class AudienceStartAuto extends CommandOpMode {
    // 2026-12-03: camera mounted and measured, the fix works in A. TeleOp, user turned it on (shifts x and y in
    // software only, never the heading or the Pinpoint)
    public static boolean USE_TAG_POSITION_FIX = true;
    /** The intake runs this long after arming, to feed the 2 waiting balls to the catapult (user, 2026-12-03). */
    public static long FEED_INTAKE_MS = 1000;
    /** Wait after shot 1 before arming for the feed (user, 2026-12-03). */
    public static long WAIT_BEFORE_FEED_ARM_MS = 1000;
    /** Stop at the garden this long with the intake running (user, 2026-12-03). */
    public static long GARDEN_INTAKE_MS = 1000;
    /**
     * The half turn from the shoot spot's heading to the garden's heading happens over this first part of the garden
     * curve (0 to 1); the heading is constant after that. My choice, not tuned: 0.5 = about half the curve.
     */
    public static double GARDEN_TURN_FRACTION = 0.5;

    private Drivetrain drivetrain;
    private Shooting shooting;
    private Intake intake;
    private FlowerIntake flower;
    private Vision vision;
    private Hives hives;
    private TagLocalizer localizer;
    private int shotNumber = 0;
    private boolean intakeOn = false;
    private BulkCache bulkCache;
    private AutoSteps steps;
    private final AllianceChoice choice = new AllianceChoice();
    private Alliance alliance = AllianceChoice.DEFAULT;
    private final LoopTimer loopTimer = new LoopTimer();
    private final CsvLog log = new CsvLog();
    private final ElapsedTime runTime = new ElapsedTime();
    private long lastLogMs = Long.MIN_VALUE / 2;

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        // Bulk reads, as in Robot: one grouped read per hub per loop, the scheduler clears the cache each run()
        CommandScheduler.getInstance().setBulkReading(hardwareMap, LynxModule.BulkCachingMode.MANUAL);
        bulkCache = new BulkCache(hardwareMap);
        drivetrain = new Drivetrain(hardwareMap);
        // The catapult arms during INIT, as in A. TeleOp (initialize_loop keeps it running)
        shooting = new Shooting(hardwareMap);
        shooting.arm();
        intake = new Intake(hardwareMap, new BatteryVoltage(hardwareMap));
        // Servos go to their start position during INIT
        flower = new FlowerIntake(hardwareMap);
        flower.stow();
        // Vision first, then Hives, then the localizer: each reads the one before it
        vision = new Vision(hardwareMap);
        hives = new Hives(vision);
        localizer = new TagLocalizer(drivetrain, vision, hives);
        // Every subsystem registers itself when created: take the localizer out when the fix is off
        if (!USE_TAG_POSITION_FIX) CommandScheduler.getInstance().unregisterSubsystem(localizer);
        steps = new AutoSteps(drivetrain, shooting, runTime);
        steps.applyDriveSpeedLimit();
    }

    @Override
    public void initialize_loop() {
        choice.update(gamepad1);
        alliance = choice.get();
        // The scheduler does not run in INIT: clear the bulk cache and run the catapult by hand (only here)
        bulkCache.clear();
        shooting.periodic();
        telemetry.addLine(choice.line());
        telemetry.addData("Catapult", steps.catapultLine());
        telemetry.update();
    }

    @Override
    public void preRun() {
        Pose start = FieldPositions.audienceStart(alliance);
        Pose spot = FieldPositions.shootSpotAudienceStartSide(alliance);
        Pose park = FieldPositions.audiencePark(alliance);
        Pose control = FieldPositions.audienceParkControl(alliance);
        Pose garden = FieldPositions.garden(alliance);
        Pose gardenControl = FieldPositions.gardenControl(alliance);

        // Arm again if INIT left it neither armed nor arming
        if (!shooting.isArmed() && !shooting.isArming()) shooting.arm();
        drivetrain.setAlliance(alliance);
        drivetrain.setPose(start);
        // Position and heading are known at START, so the tags only shift x and y
        localizer.setPoseKnown(true);
        vision.start();
        log.open("audiencestart", "t_ms,alliance,step,x,y,heading_deg,speed_in_s,follower_busy,loop_ms,"
                + "catapult_state,armed,switch_left,switch_right,catapult_power,shot_result,"
                + "intake,shot_number,loc_x,loc_y,loc_error_in,loc_status");
        runTime.reset();

        // The half turns are forced: from the shoot spot to the garden the heading goes 90 -> 0 -> -90 for red (the
        // front swings toward the blue wall), and back -90 -> 0 -> 90; blue is the same turned by 180 degrees
        double turnToGarden = -Math.PI;
        double turnBack = Math.PI;
        Command scoring = new SequentialCommandGroup(
                steps.label("to the shoot spot"),
                steps.follow(line(start, spot).linear(start, spot)),
                // Fire right away: no HIVE check in this Auto
                shot(1),
                // Feed for shot 2: the intake only starts once the catapult is armed
                steps.label("arming to feed"),
                new DeferredCommand(() -> new WaitCommand(WAIT_BEFORE_FEED_ARM_MS), null),
                new InstantCommand(shooting::arm),
                intakeWhenArmed(),
                steps.label("feeding"),
                new WaitCommand(FEED_INTAKE_MS),
                stopIntake(),
                shot(2),
                // To the garden: arm, and the intake starts as soon as the catapult is armed
                steps.label("to the garden"),
                new DeferredCommand(() -> new WaitCommand(WAIT_BEFORE_FEED_ARM_MS), null),
                new InstantCommand(shooting::arm),
                new ParallelDeadlineGroup(
                        steps.follow(curve(spot, gardenControl, garden)
                                .heading(turnThenHold(spot.heading(), turnToGarden, GARDEN_TURN_FRACTION))),
                        intakeWhenArmed()),
                // At the garden the servo goes out a little to help the balls in; it comes back when the intake stops
                new InstantCommand(flower::toGarden, flower),
                // If the drive ended before the catapult was armed, the intake still waits for it
                intakeWhenArmed(),
                steps.label("at the garden"),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                new InstantCommand(flower::toGarden, flower),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                new InstantCommand(flower::stow, flower),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                new InstantCommand(flower::toGarden, flower),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                new InstantCommand(flower::stow, flower),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                new InstantCommand(flower::toGarden, flower),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                steps.label("back to the shoot spot"),
                steps.follow(line(garden, spot).heading(turnThenHold(garden.heading(), turnBack, 1.0))),
                stopIntake(),
                shot(3));

        // Park from the actual pose, since a timeout can cut the sequence anywhere: one curve past the HIVE, then
        // straight retries if it stopped short
        schedule(steps.matchSequence(scoring,
                new SequentialCommandGroup(steps.parkCurveLeg(park, control), steps.parkLeg(park),
                        steps.parkLeg(park)),
                () -> {
                    // The clock can cut the scoring part anywhere: the intake must be off before the park
                    intake.stop();
                    intakeOn = false;
                    flower.stow();
                }));
    }

    /** A shot, remembering its number for the log. */
    private Command shot(int number) {
        return new SequentialCommandGroup(
                new InstantCommand(() -> shotNumber = number),
                steps.shoot());
    }

    private Command stopIntake() {
        return new InstantCommand(() -> {
            intake.stop();
            intakeOn = false;
            flower.stow();
        }, intake, flower);
    }

    /**
     * Waits until the catapult is armed (at most ARM_WAIT_MS), then starts the intake. If it never arms, the intake
     * stays off. Starting it twice is harmless.
     */
    private Command intakeWhenArmed() {
        return new SequentialCommandGroup(
                new ParallelRaceGroup(
                        new WaitUntilCommand(shooting::isArmed),
                        new DeferredCommand(() -> new WaitCommand(AutoSteps.ARM_WAIT_MS), null)),
                new ConditionalCommand(
                        new InstantCommand(() -> {
                            intake.collect();
                            intakeOn = true;
                        }, intake),
                        new InstantCommand(),
                        shooting::isArmed));
    }

    /**
     * A turn of exactly deltaRad (positive = counter-clockwise) from fromRad, spread over the first turnFraction of
     * the path, then constant. Pedro's linear() takes the shortest way, which is ambiguous at exactly 180 degrees
     * (and longLinear() picks its way from the same ambiguous test), so the direction is given here.
     */
    private static Interpolator turnThenHold(double fromRad, double deltaRad, double turnFraction) {
        return (curve, t) -> {
            double done = turnFraction <= 0 ? 1 : Math.min(1, curve.pathCompletion(t) / turnFraction);
            return Angle.normalize(fromRad + deltaRad * done);
        };
    }

    @Override
    public void run() {
        super.run();
        // Every loop, so the TeleOp gets the right pose even if the Auto is stopped early
        MatchState.save(alliance, drivetrain.pose());

        logRow();

        loopTimer.tick();
        telemetry.addData("Alliance", alliance);
        telemetry.addData("Step", steps.step);
        telemetry.addData("Pose", drivetrain.pose());
        telemetry.addData("Tags", localizer.getStatus());
        telemetry.addData("Catapult", steps.catapultLine());
        telemetry.addData("Intake", intakeOn ? "collect" : "off");
        telemetry.addData("Log", log.getStatus());
        telemetry.addData("Loop", "%.0f Hz", loopTimer.hz());
        telemetry.update();
    }

    @Override
    public void end() {
        log.close();
        intake.stop();
        vision.stop();
        steps.clearSpeedLimit();
    }

    private void logRow() {
        long now = (long) runTime.milliseconds();
        if (now - lastLogMs < AutoSteps.LOG_PERIOD_MS) return;
        lastLogMs = now;
        Pose pose = drivetrain.pose();
        log.row(now, alliance, steps.step, String.format("%.1f", pose.x()), String.format("%.1f", pose.y()),
                String.format("%.1f", Math.toDegrees(pose.heading())),
                String.format("%.1f", Math.hypot(drivetrain.follower.velocity().vx, drivetrain.follower.velocity().vy)),
                drivetrain.follower.isBusy(), String.format("%.0f", loopTimer.ms()),
                shooting.stateName(), shooting.isArmed(), shooting.leftSwitchPressed(),
                shooting.rightSwitchPressed(), String.format("%.2f", shooting.power()), steps.shotResult,
                intakeOn ? "collect" : "off", shotNumber, String.format("%.1f", localizer.getMeasuredX()),
                String.format("%.1f", localizer.getMeasuredY()), String.format("%.1f", localizer.getLastErrorIn()),
                localizer.getStatus());
    }
}
