package org.firstinspires.ftc.teamcode.opmodes.auto;

import static com.pedropathing.api.Paths.line;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.api.PoseFactory;
import com.pedropathing.math.Pose;
import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.Command;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.CommandScheduler;
import com.seattlesolvers.solverslib.command.ConditionalCommand;
import com.seattlesolvers.solverslib.command.InstantCommand;
import com.seattlesolvers.solverslib.command.SequentialCommandGroup;
import com.seattlesolvers.solverslib.command.WaitCommand;

import org.firstinspires.ftc.teamcode.field.FieldPositions;
import org.firstinspires.ftc.teamcode.robot.BulkCache;
import org.firstinspires.ftc.teamcode.subsystems.Drivetrain;
import org.firstinspires.ftc.teamcode.subsystems.FlowerIntake;
import org.firstinspires.ftc.teamcode.subsystems.HiveAim;
import org.firstinspires.ftc.teamcode.subsystems.Hives;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.subsystems.TagLocalizer;
import org.firstinspires.ftc.teamcode.subsystems.Vision;
import org.firstinspires.ftc.teamcode.util.Alliance;
import org.firstinspires.ftc.teamcode.util.AllianceChoice;
import org.firstinspires.ftc.teamcode.vision.TagMap;
import org.firstinspires.ftc.teamcode.util.CsvLog;
import org.firstinspires.ftc.teamcode.util.LoopTimer;
import org.firstinspires.ftc.teamcode.util.MatchState;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * "Far start": the partner shoots first and tips our HIVE; we wait for the Limelight to see our cell up, shoot the
 * 3 balls from the catapult (armed at INIT), and park. (The FLOWER pickup and a second shot were taken out on
 * 2026-11-14; the routes are in docs/AUTO-PLANNING-NOTES.md.)
 *
 * The poses come from field/FieldPositions (blue side, turned for red: the same Auto serves both alliances). The blue
 * start is on the audience side, which is the red "far" start rotated by 180 degrees. The shoot spot is the go-shoot
 * spot of the blue audience half.
 * The shooter is at the front: the front faces the HIVE to shoot.
 * Not tested on the final robot: the coordinates come from the co-coder's drawing and are not timed.
 */
@Configurable
@Autonomous(name = "A. Auto: far start", group = "Match", preselectTeleOp = "A. TeleOp")
public class FarStartAuto extends CommandOpMode {
    // 2026-12-03: camera mounted and measured, the fix works in A. TeleOp, user turned it on
    public static boolean USE_TAG_POSITION_FIX = true;
    // Both true in a match. For tests only: USE_CAMERA false = no Limelight and no aim, a plain wait; USE_AIM false =
    // the Limelight runs (HIVE watching, log) but the aim step is a plain wait
    public static boolean USE_CAMERA = true;
    public static boolean USE_AIM = true;
    public static long CAMERA_OFF_WAIT_MS = 3000;
    // Off (user, 2026-11-22): the camera stays on during the park. Stopping it was a workaround while the park ended
    // 15 to 20 deg turned; the real cause was the tag fix writing an old heading to the Pinpoint, now fixed (with the
    // camera on the park is parallel and the loop 7 to 19 ms). Kept as a switch
    public static boolean STOP_CAMERA_BEFORE_PARK = false;
    // Only what this Auto needs, so the configuration needs no intake
    private Drivetrain drivetrain;
    private Shooting shooting;
    private BulkCache bulkCache;
    private AutoSteps steps;
    private FlowerIntake flower;
    private Vision vision;
    private Hives hives;
    private HiveAim aim;
    private TagLocalizer localizer;
    private Hives.Cluster target = Hives.Cluster.BLUE_AUDIENCE;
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
        vision = new Vision(hardwareMap);
        hives = new Hives(vision);
        aim = new HiveAim(vision, hives);
        localizer = new TagLocalizer(drivetrain, vision, hives);
        // Servos go to their start position during INIT
        flower = new FlowerIntake(hardwareMap);
        flower.stow();
        // The catapult arms during INIT, as in A. TeleOp (initialize_loop keeps it running)
        shooting = new Shooting(hardwareMap);
        shooting.arm();
        steps = new AutoSteps(drivetrain, shooting, runTime);
        steps.applyDriveSpeedLimit();
        // Vision first, then Hives, then the others: each reads the one before it
        // The position correction stays off until the camera is mounted for real: with the taped Limelight it moved
        // the Pinpoint 5 in. wrong in y (2026-11-21) and the park ended past the zone
        // Every subsystem registers itself when it is created (SolversLib's SubsystemBase), so the ones not wanted are
        // taken out. Until 2026-11-22 the tag position fix ran in this Auto even with USE_TAG_POSITION_FIX false
        CommandScheduler scheduler = CommandScheduler.getInstance();
        if (!USE_CAMERA) scheduler.unregisterSubsystem(vision, hives, aim, localizer);
        else if (!USE_TAG_POSITION_FIX) scheduler.unregisterSubsystem(localizer);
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
        // Blue-side positions turned for red; the shoot spot is the go-shoot spot of the blue audience half
        Pose start = FieldPositions.farStart(alliance);
        Pose spot = FieldPositions.shootSpotFarStartSide(alliance);
        Pose park = FieldPositions.park(alliance);
        PoseFactory p = alliance.poses();
        // Where our HIVE is (its pivot), for facing it from the Pinpoint while the cell is not up
        Pose hive = p.of(TagMap.PIVOT_X_IN, TagMap.PIVOT_Y_IN, 0);

        // Arm again if INIT left it neither armed nor arming
        if (!shooting.isArmed() && !shooting.isArming()) shooting.arm();
        drivetrain.setAlliance(alliance);
        aim.setAlliance(alliance);
        drivetrain.setPose(start);
        localizer.setPoseKnown(true);
        if (USE_CAMERA) vision.start();
        log.open("farstart", "t_ms,alliance,step,x,y,heading_deg,target,target_state,blue_far,blue_aud,red_far,red_aud,"
                + "aim_target,aim_has_target,aim_error_deg,turn_power,tags_seen,tag_age_ms,hive_info,hive_rule,far_info,aud_info,"
                + "loc_x,loc_y,loc_error_in,loc_gain,loc_status,heading_disagreement_deg,speed_in_s,follower_busy,loop_ms,"
                + "catapult_state,armed,switch_left,switch_right,catapult_power,shot_result");
        runTime.reset();

        // The cell nearest to our start side is the one the partner's shot brings up: red starts far, blue audience
        target = alliance == Alliance.RED ? Hives.Cluster.RED_FAR : Hives.Cluster.BLUE_AUDIENCE;
        AimAndWaitForCell firstWait = new AimAndWaitForCell(drivetrain, hives, aim, target,
                hive.x(), hive.y(), Long.MAX_VALUE); // no own limit: the match clock ends the wait

        Command scoring = new SequentialCommandGroup(
                steps.label("to the shoot spot"),
                steps.follow(line(start, spot).linear(start, spot)),
                steps.label("waiting for the HIVE to tip"),
                USE_CAMERA && USE_AIM ? new SequentialCommandGroup(
                        firstWait,
                        // Never shoot without having seen the cell up: otherwise go straight to PARK
                        new ConditionalCommand(steps.shoot(), new InstantCommand(), firstWait::succeeded))
                        : new SequentialCommandGroup(new WaitCommand(CAMERA_OFF_WAIT_MS), steps.shoot())
        );

        // Park from the actual pose, since a timeout can cut the sequence anywhere. A cut wait step counts as
        // interrupted, so it never shoots
        schedule(steps.matchSequence(scoring,
                new SequentialCommandGroup(steps.parkLeg(park), steps.parkLeg(park), steps.parkLeg(park)),
                () -> {
                    if (STOP_CAMERA_BEFORE_PARK) vision.stop();
                }));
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
        telemetry.addData("Aim", "%s, error %.1f deg%s", aim.getTargetName(), aim.getErrorDeg(),
                aim.isAimed() ? " (aimed)" : "");
        telemetry.addData("Target cell", "%s: %s", target, hives.getState(target));
        telemetry.addData("All cells", "BLUE_FAR %s, BLUE_AUD %s, RED_FAR %s, RED_AUD %s",
                hives.getState(Hives.Cluster.BLUE_FAR), hives.getState(Hives.Cluster.BLUE_AUDIENCE),
                hives.getState(Hives.Cluster.RED_FAR), hives.getState(Hives.Cluster.RED_AUDIENCE));
        telemetry.addData("Log", log.getStatus());
        telemetry.addData("Loop", "%.0f Hz", loopTimer.hz());
        telemetry.update();
    }

    @Override
    public void end() {
        log.close();
        vision.stop();
        // The limit lives in a shared setting: give it back so the next OpMode is not slowed
        steps.clearSpeedLimit();
    }

    private void logRow() {
        long now = (long) runTime.milliseconds();
        if (now - lastLogMs < AutoSteps.LOG_PERIOD_MS) return;
        lastLogMs = now;
        Pose pose = drivetrain.pose();
        StringBuilder ids = new StringBuilder();
        for (Vision.Tag tag : vision.getTags()) ids.append(tag.id).append(' ');
        log.row(now, alliance, steps.step, String.format("%.1f", pose.x()), String.format("%.1f", pose.y()),
                String.format("%.1f", Math.toDegrees(pose.heading())), target, hives.getState(target),
                hives.getState(Hives.Cluster.BLUE_FAR), hives.getState(Hives.Cluster.BLUE_AUDIENCE),
                hives.getState(Hives.Cluster.RED_FAR), hives.getState(Hives.Cluster.RED_AUDIENCE),
                aim.getTargetName(), aim.hasTarget(), String.format("%.1f", aim.getErrorDeg()),
                String.format("%.2f", aim.turnPower()), ids.toString().trim(), vision.getAgeMs(),
                hives.getInfo(target), hives.getRule(target.hive),
                hives.getInfo(Hives.Cluster.valueOf(target.hive + "_FAR")),
                hives.getInfo(Hives.Cluster.valueOf(target.hive + "_AUDIENCE")),
                String.format("%.1f", localizer.getMeasuredX()),
                String.format("%.1f", localizer.getMeasuredY()), String.format("%.1f", localizer.getLastErrorIn()),
                String.format("%.2f", localizer.getLastGain()), localizer.getStatus(),
                String.format("%.1f", localizer.getHeadingDisagreementDeg()),
                String.format("%.1f", Math.hypot(drivetrain.follower.velocity().vx, drivetrain.follower.velocity().vy)),
                drivetrain.follower.isBusy(), String.format("%.0f", loopTimer.ms()),
                shooting.stateName(), shooting.isArmed(), shooting.leftSwitchPressed(),
                shooting.rightSwitchPressed(), String.format("%.2f", shooting.power()), steps.shotResult);
    }
}
