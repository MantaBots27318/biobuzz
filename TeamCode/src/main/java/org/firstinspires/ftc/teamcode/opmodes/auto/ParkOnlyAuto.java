package org.firstinspires.ftc.teamcode.opmodes.auto;

import static com.pedropathing.api.Paths.line;

import com.pedropathing.math.Pose;
import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.Autonomous;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.CommandScheduler;
import com.seattlesolvers.solverslib.command.SequentialCommandGroup;

import org.firstinspires.ftc.teamcode.field.FieldPositions;
import org.firstinspires.ftc.teamcode.robot.BulkCache;
import org.firstinspires.ftc.teamcode.subsystems.Drivetrain;
import org.firstinspires.ftc.teamcode.subsystems.FlowerIntake;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.util.Alliance;
import org.firstinspires.ftc.teamcode.util.AllianceChoice;
import org.firstinspires.ftc.teamcode.util.CsvLog;
import org.firstinspires.ftc.teamcode.util.LoopTimer;
import org.firstinspires.ftc.teamcode.util.MatchState;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * "Park only" (user, 2026-12-05, competition morning): starts at the far start, drives to the far start's shoot spot
 * and parks in the LOADING ZONE, with no shot and no camera. The same legs as "A. Auto: far start", which have run on
 * the robot, without the HIVE wait and the shot. The camera stays off: parking does not need it, and a misread HIVE
 * could move the position. The catapult arms at START, as in the other Autos, so the TeleOp starts armed.
 */
@Autonomous(name = "A. Auto: park only", group = "Match", preselectTeleOp = "A. TeleOp")
public class ParkOnlyAuto extends CommandOpMode {
    private Drivetrain drivetrain;
    private Shooting shooting;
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
        CommandScheduler.getInstance().setBulkReading(hardwareMap, LynxModule.BulkCachingMode.MANUAL);
        bulkCache = new BulkCache(hardwareMap);
        drivetrain = new Drivetrain(hardwareMap);
        // Servos go to their start position during INIT
        new FlowerIntake(hardwareMap).stow();
        // The catapult arms at START (preRun), never during INIT (user, 2026-12-05)
        shooting = new Shooting(hardwareMap);
        steps = new AutoSteps(drivetrain, shooting, runTime);
        steps.applyDriveSpeedLimit();
    }

    @Override
    public void initialize_loop() {
        choice.update(gamepad1);
        alliance = choice.get();
        // The scheduler does not run in INIT: clear the bulk cache and run the catapult by hand
        bulkCache.clear();
        shooting.periodic();
        telemetry.addLine(choice.line());
        telemetry.addData("Start", "far start: %s", FieldPositions.farStart(alliance));
        telemetry.addData("Catapult", steps.catapultLine());
        telemetry.update();
    }

    @Override
    public void preRun() {
        Pose start = FieldPositions.farStart(alliance);
        Pose spot = FieldPositions.shootSpotFarStartSide(alliance);
        Pose park = FieldPositions.park(alliance);

        if (!shooting.isArmed() && !shooting.isArming()) shooting.arm();
        drivetrain.setAlliance(alliance);
        drivetrain.setPose(start);
        log.open("parkonly", "t_ms,alliance,step,x,y,heading_deg,follower_busy,loop_ms");
        runTime.reset();

        // Off the wall first (the far start's first leg), then the far start's park legs
        schedule(steps.matchSequence(
                new SequentialCommandGroup(
                        steps.label("off the wall"),
                        steps.follow(line(start, spot).linear(start, spot))),
                new SequentialCommandGroup(steps.parkLeg(park), steps.parkLeg(park), steps.parkLeg(park)),
                () -> { }));
    }

    @Override
    public void run() {
        super.run();
        // Every loop, so the TeleOp gets the right pose; not once STOP is requested, as the last loop can read the
        // hardware as zeros
        if (!isStopRequested()) MatchState.save(alliance, drivetrain.pose());
        logRow();

        loopTimer.tick();
        telemetry.addData("Alliance", alliance);
        telemetry.addData("Step", steps.step);
        telemetry.addData("Pose", drivetrain.pose());
        telemetry.addData("Catapult", steps.catapultLine());
        telemetry.addData("Log", log.getStatus());
        telemetry.addData("Loop", "%.0f Hz", loopTimer.hz());
        telemetry.update();
    }

    @Override
    public void end() {
        log.close();
        // The limit lives in a shared setting: give it back so the next OpMode is not slowed
        steps.clearSpeedLimit();
    }

    private void logRow() {
        long now = (long) runTime.milliseconds();
        if (now - lastLogMs < AutoSteps.LOG_PERIOD_MS) return;
        lastLogMs = now;
        Pose pose = drivetrain.pose();
        log.row(now, alliance, steps.step, String.format("%.1f", pose.x()), String.format("%.1f", pose.y()),
                String.format("%.1f", Math.toDegrees(pose.heading())), drivetrain.follower.isBusy(),
                String.format("%.0f", loopTimer.ms()));
    }
}
