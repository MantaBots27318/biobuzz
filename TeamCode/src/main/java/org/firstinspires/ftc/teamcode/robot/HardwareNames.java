package org.firstinspires.ftc.teamcode.robot;

/**
 * Every Driver Hub configuration name, in one place.
 * They must match the active configuration on the Control Hub exactly (case included).
 * The configuration file is TeamCode/src/main/res/xml/biobuzz_robot.xml; the wiring (port -> name)
 * is documented in TeamCode/README.md.
 */
public final class HardwareNames {
    private HardwareNames() {}

    // Drivetrain (mecanum)
    public static final String FRONT_LEFT = "frontLeft";
    public static final String FRONT_RIGHT = "frontRight";
    public static final String BACK_LEFT = "backLeft";
    public static final String BACK_RIGHT = "backRight";

    // Odometry
    public static final String PINPOINT = "pinpoint";

    // Vision
    public static final String LIMELIGHT = "limelight";
    // REV 2m Distance Sensors, one on each side plate, facing back (left/right seen from behind the robot)
    public static final String DISTANCE_LEFT = "distanceLeft";
    public static final String DISTANCE_RIGHT = "distanceRight";

    // Mechanisms
    public static final String INTAKE = "intake";
    public static final String FLOWER_INTAKE = "flowerIntake";
    public static final String SHOOTER_LEFT = "shooterLeft";
    public static final String SHOOTER_LEFT_2 = "shooterLeft2"; // chained to shooterLeft
    public static final String SHOOTER_RIGHT = "shooterRight";
    public static final String REST_SWITCH_LEFT = "restSwitchLeft";
    public static final String REST_SWITCH_RIGHT = "restSwitchRight";
}
