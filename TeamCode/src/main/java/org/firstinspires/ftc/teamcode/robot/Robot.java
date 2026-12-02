package org.firstinspires.ftc.teamcode.robot;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.seattlesolvers.solverslib.command.CommandScheduler;

import java.util.List;

import org.firstinspires.ftc.teamcode.subsystems.BackDistance;
import org.firstinspires.ftc.teamcode.subsystems.Drivetrain;
import org.firstinspires.ftc.teamcode.subsystems.FlowerIntake;
import org.firstinspires.ftc.teamcode.subsystems.HiveAim;
import org.firstinspires.ftc.teamcode.subsystems.Hives;
import org.firstinspires.ftc.teamcode.subsystems.Intake;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.subsystems.ShotSafety;
import org.firstinspires.ftc.teamcode.subsystems.TagLocalizer;
import org.firstinspires.ftc.teamcode.subsystems.Vision;

/**
 * The whole robot: creates every subsystem once, shared by the TeleOp and the Auto.
 * An OpMode never touches the hardwareMap directly, it goes through this class.
 * Create it in initialize(), after the CommandScheduler's reset().
 */
public class Robot {
    public final BatteryVoltage battery;
    public final Drivetrain drivetrain;
    public final Intake intake;
    public final FlowerIntake flower;
    public final Vision vision;
    public final Hives hives;
    public final HiveAim aim;
    public final TagLocalizer localizer;
    public final ShotSafety shotSafety;
    /** The catapult. Required in the configuration. */
    public final Shooting shooting;
    private final List<LynxModule> hubs;
    /** The back distance sensors; null when not in the configuration (the robot works without them). */
    public final BackDistance distanceLeft;
    public final BackDistance distanceRight;

    public Robot(HardwareMap hardwareMap) {
        // Bulk reads: one grouped read per hub per loop; the CommandScheduler clears the cache
        // at the end of each run()
        CommandScheduler.getInstance().setBulkReading(hardwareMap, LynxModule.BulkCachingMode.MANUAL);

        hubs = hardwareMap.getAll(LynxModule.class);

        battery = new BatteryVoltage(hardwareMap);
        drivetrain = new Drivetrain(hardwareMap);
        intake = new Intake(hardwareMap, battery);
        flower = new FlowerIntake(hardwareMap);
        vision = new Vision(hardwareMap);
        hives = new Hives(vision);
        aim = new HiveAim(vision, hives);
        localizer = new TagLocalizer(drivetrain, vision, hives);
        distanceLeft = BackDistance.tryCreate(hardwareMap, HardwareNames.DISTANCE_LEFT);
        distanceRight = BackDistance.tryCreate(hardwareMap, HardwareNames.DISTANCE_RIGHT);
        shotSafety = new ShotSafety(drivetrain, localizer, distanceLeft, distanceRight);

        shooting = new Shooting(hardwareMap);

        CommandScheduler.getInstance().registerSubsystem(drivetrain, intake, flower, vision, hives, aim, localizer,
                shotSafety, shooting);
    }

    /**
     * Call once per loop during INIT only. The scheduler does not run in INIT, so nobody clears the bulk cache
     * (the readings would freeze) and nobody calls the catapult's periodic(). After START the scheduler does both.
     */
    public void catapultInitLoop() {
        for (LynxModule hub : hubs) hub.clearBulkCache();
        shooting.periodic();
    }
}
