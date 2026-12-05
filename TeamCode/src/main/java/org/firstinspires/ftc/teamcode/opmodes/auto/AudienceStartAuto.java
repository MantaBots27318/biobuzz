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
 * third time, then curves into the LOADING ZONE. Piece 18: before shot 3 it looks at its HIVE up to CHECK_MS; if the
 * near cell is up it shoots there and curves to the park, otherwise it crosses under the HIVE to the far-side spot,
 * shoots there and parks with straight legs. The intake never runs before the catapult is armed, and is stopped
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
    public static long GARDEN_INTAKE_MS = 300;
    /**
     * The half turn from the shoot spot's heading to the garden's heading happens over this first part of the garden
     * curve (0 to 1); the heading is constant after that. My choice, not tuned: 0.5 = about half the curve.
     */
    public static double GARDEN_TURN_FRACTION = 0.5;
    /** After the garden the robot looks at our HIVE for at most this long (piece 18, user 2026-12-03). */
    public static long CHECK_MS = 2000;
    /** A cluster of our HIVE must be MOVING this long without a break before we give up and cross (piece 18). */
    public static long TIP_CONFIRM_MS = 250;
    /**
     * Time limit of the drive to the garden. The balls stop the robot a few inches short of the garden point, so
     * Pedro kept pushing until the usual 5 s limit (run of 2026-12-03: 6.1 s for this step); user OK for a shorter one.
     */
    public static long GARDEN_DRIVE_TIMEOUT_MS = 3500;
    /** Slow arrival at the garden (user, 2026-12-03): this speed limit within this distance of the garden point. */
    public static double GARDEN_SLOW_ZONE_IN = 20;
    public static double GARDEN_ARRIVAL_SPEED_IN_PER_S = 15;
    /** Wait on arriving at the far side, before turning to face the HIVE (user, 2026-12-03). */
    public static long FAR_ARRIVAL_WAIT_MS = 1000;
    /** Turning in place at the far spot: done when within this, or after TURN_TIMEOUT_MS per quarter turn. */
    public static double TURN_TOLERANCE_DEG = 4;
    public static long TURN_TIMEOUT_MS = 1500;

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

    // The HIVE check (piece 18)
    private final ElapsedTime checkTimer = new ElapsedTime();
    private final ElapsedTime movingTimer = new ElapsedTime();
    private boolean movingActive = false;
    private boolean checkDecided = false;
    private boolean cross = true;
    private Hives.Cluster nearCluster = Hives.Cluster.RED_AUDIENCE;
    private String check = "";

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
        Pose farSpot = FieldPositions.shootSpotFarStartSide(alliance);
        // FieldPositions builds blue-side poses and turns them; give it the blue heading of the audience-start spot
        double blueSpotHeadingDeg = 270;
        Pose laneStart = FieldPositions.crossLaneStart(alliance, blueSpotHeadingDeg);
        Pose laneEnd = FieldPositions.crossLaneEnd(alliance, blueSpotHeadingDeg);
        Pose farSpotSameHeading = new Pose(farSpot.x(), farSpot.y(), spot.heading());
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
                + "intake,shot_number,loc_x,loc_y,loc_error_in,loc_status,check,blue_far,blue_aud,red_far,red_aud,near_info");
        runTime.reset();
        // The blue audience start is on the far wall, so its near cell is the far one
        nearCluster = alliance == Alliance.RED ? Hives.Cluster.RED_AUDIENCE : Hives.Cluster.BLUE_FAR;
        check = "";

        // Quarter turns: to the garden 90 -> 180 for red (to face the red wall, then held), back 180 -> 90; blue is the
        // same turned by 180 degrees
        double turnToGarden = Math.PI / 2 + Math.toRadians(10);
        double turnBack = -Math.PI / 2;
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
                                .heading(turnThenHold(spot.heading(), turnToGarden, GARDEN_TURN_FRACTION)),
                                GARDEN_DRIVE_TIMEOUT_MS),
                        intakeWhenArmed(),
                        // Slow arrival: within GARDEN_SLOW_ZONE_IN of the garden point, a lower speed limit
                        new SequentialCommandGroup(
                                new WaitUntilCommand(() -> {
                                    Pose p = drivetrain.pose();
                                    return Math.hypot(p.x() - garden.x(), p.y() - garden.y()) <= GARDEN_SLOW_ZONE_IN;
                                }),
                                new InstantCommand(() -> steps.setSpeedLimit(GARDEN_ARRIVAL_SPEED_IN_PER_S)))),
                // Back to the usual speed limit for the rest of the route
                new InstantCommand(steps::applyDriveSpeedLimit),
                // At the garden the servo goes out a little to help the balls in; it comes back when the intake stops
                new InstantCommand(flower::toGarden, flower),
                // If the drive ended before the catapult was armed, the intake still waits for it
                intakeWhenArmed(),
                steps.label("at the garden"),
                // new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                new InstantCommand(flower::stow, flower),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                new InstantCommand(flower::toGarden, flower),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                new InstantCommand(flower::stow, flower),
                new DeferredCommand(() -> new WaitCommand(GARDEN_INTAKE_MS), null),
                steps.label("back to the shoot spot"),
                steps.follow(line(garden, spot).heading(turnThenHold(garden.heading(), turnBack, 1.0))),
                stopIntake(),
                // Look at our HIVE: shoot here if the near cell is up, otherwise cross under the HIVE
                steps.label("checking the HIVE"),
                new InstantCommand(this::beginCheck),
                new WaitUntilCommand(this::checkFinished),
                new ConditionalCommand(
                        shot(3),
                        new SequentialCommandGroup(
                                steps.label("crossing under the HIVE"),
                                // Shift into the crossing lane, cross under the HIVE, shift back onto the far spot,
                                // all still facing the same way; turn only once there (user, 2026-12-03)
                                steps.follow(line(spot, laneStart).constant(spot.heading())),
                                steps.follow(line(laneStart, laneEnd).constant(spot.heading())),
                                steps.follow(line(laneEnd, farSpotSameHeading).constant(spot.heading())),
                                steps.label("arrived on the far side"),
                                new DeferredCommand(() -> new WaitCommand(FAR_ARRIVAL_WAIT_MS), null),
                                steps.label("turning to face the HIVE"),
                                // Two quarter turns in place, so the half turn always goes through 180 degrees (the
                                // front swings toward the wall on that side) instead of Pedro's shortest-way guess
                                turnInPlace(farSpot, spot.heading() + Math.PI / 2),
                                turnInPlace(farSpot, spot.heading() + Math.PI),
                                shot(3)),
                        () -> !cross));

        // Park from the actual pose, since a timeout can cut the sequence anywhere. Chosen at park time: after
        // "shoot here" (or a cut before the decision while still on the audience half): one curve past the HIVE, then
        // straight retries. After a crossing, or a cut after it started: straight legs only, since the curve's control
        // point is on the audience side
        Command curvePark = new SequentialCommandGroup(steps.parkCurveLeg(park, control), steps.parkLeg(park),
                steps.parkLeg(park));
        Command straightPark = new SequentialCommandGroup(steps.parkLeg(park), steps.parkLeg(park),
                steps.parkLeg(park));
        schedule(steps.matchSequence(scoring,
                new DeferredCommand(() -> {
                    boolean audienceHalf = (drivetrain.pose().y() < 72) == (spot.y() < 72);
                    boolean stay = checkDecided ? !cross : audienceHalf;
                    return stay ? curvePark : straightPark;
                }, null),
                () -> {
                    // The clock can cut the scoring part anywhere: the intake must be off before the park
                    intake.stop();
                    intakeOn = false;
                    flower.stow();
                }));
    }

    /** Holds the spot's x and y and turns to the given heading (Pedro's hold turns in place). */
    private Command turnInPlace(Pose at, double headingRad) {
        Pose target = new Pose(at.x(), at.y(), headingRad);
        return new ParallelRaceGroup(
                new SequentialCommandGroup(
                        new InstantCommand(() -> drivetrain.follower.hold(target)),
                        new WaitUntilCommand(() -> Math.abs(Math.toDegrees(Angle.normalize(
                                drivetrain.pose().heading() - target.heading() + Math.PI) - Math.PI))
                                <= TURN_TOLERANCE_DEG)),
                new DeferredCommand(() -> new WaitCommand(TURN_TIMEOUT_MS), null));
    }

    /** A shot, remembering its number for the log. */
    private Command shot(int number) {
        return new SequentialCommandGroup(
                new InstantCommand(() -> shotNumber = number),
                steps.shoot());
    }

    /** Starts the HIVE check. No camera: decided at once, never waits. */
    private void beginCheck() {
        checkTimer.reset();
        movingTimer.reset();
        movingActive = false;
        checkDecided = false;
        cross = true;
        boolean connected;
        try {
            connected = vision.isConnected();
        } catch (RuntimeException e) {
            connected = false;
        }
        if (connected) check = "checking the HIVE";
        else decide(true, "no camera: cross");
    }

    private void decide(boolean crossNow, String text) {
        cross = crossNow;
        checkDecided = true;
        check = text;
    }

    /**
     * Called every loop until true: stay as soon as the near cell is up and still; cross when a cell of our HIVE has
     * been MOVING for TIP_CONFIRM_MS without a break, or when CHECK_MS is up. A lost camera gives NOT_SEEN, so it ends
     * at CHECK_MS.
     */
    /** The other cell of our HIVE, on the far side of it from this start. */
    private Hives.Cluster farCluster() {
        for (Hives.Cluster c : Hives.Cluster.values()) {
            if (c.hive == nearCluster.hive && c != nearCluster) return c;
        }
        return nearCluster;
    }

    private boolean checkFinished() {
        if (checkDecided) return true;
        // The two cells of a HIVE move opposite each other: untipped = near cell UP and far cell DOWN. From the shoot
        // spot the near cell is above the camera's view (run of 2026-12-03), so the far cell usually decides
        Hives.CellState near = hives.getState(nearCluster), far = hives.getState(farCluster());
        if (hives.isCellUp(nearCluster) || far == Hives.CellState.DOWN) {
            decide(false, "HIVE not tipped: shoot here");
            return true;
        }
        if (far == Hives.CellState.UP || near == Hives.CellState.DOWN) {
            decide(true, "HIVE tipped: cross");
            return true;
        }
        boolean moving = false;
        for (Hives.Cluster c : Hives.Cluster.values()) {
            if (c.hive == nearCluster.hive && hives.getState(c) == Hives.CellState.MOVING) moving = true;
        }
        if (!moving) {
            movingActive = false;
        } else {
            if (!movingActive) {
                movingActive = true;
                movingTimer.reset();
            }
            if (movingTimer.milliseconds() >= TIP_CONFIRM_MS) {
                decide(true, "HIVE moving: cross");
                return true;
            }
        }
        if (checkTimer.milliseconds() >= CHECK_MS) {
            decide(true, "not sure: cross");
            return true;
        }
        return false;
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
        // Every loop, so the TeleOp gets the right pose even if the Auto is stopped early; not once STOP is
        // requested, as the last loop can read the hardware as zeros
        if (!isStopRequested()) MatchState.save(alliance, drivetrain.pose());

        logRow();

        loopTimer.tick();
        telemetry.addData("Alliance", alliance);
        telemetry.addData("Step", steps.step);
        telemetry.addData("Pose", drivetrain.pose());
        telemetry.addData("Tags", localizer.getStatus());
        telemetry.addData("Catapult", steps.catapultLine());
        if (!check.isEmpty()) telemetry.addData("HIVE check", check);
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
                localizer.getStatus(), check, hives.getState(Hives.Cluster.BLUE_FAR),
                hives.getState(Hives.Cluster.BLUE_AUDIENCE), hives.getState(Hives.Cluster.RED_FAR),
                hives.getState(Hives.Cluster.RED_AUDIENCE), hives.getInfo(nearCluster));
    }
}
