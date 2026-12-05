package org.firstinspires.ftc.teamcode.subsystems;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.follower.Follower;
import com.pedropathing.follower.ManualDrive;
import com.pedropathing.math.Pose;
import com.pedropathing.math.Velocity;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.seattlesolvers.solverslib.command.SubsystemBase;

import org.firstinspires.ftc.teamcode.pedro.Constants;
import org.firstinspires.ftc.teamcode.pedro.ShiftedLocalizer;
import org.firstinspires.ftc.teamcode.util.Alliance;

/**
 * Drivetrain. The Pedro Follower handles both manual driving (TeleOp) and path following
 * (Auto, through FollowPathCommand). The CommandScheduler calls periodic() once per loop:
 * it is the only place where follower.update() is called.
 */
@Configurable
public class Drivetrain extends SubsystemBase {
    /**
     * TODO measure on the field: Pedro heading (degrees) of a robot moving away from the red driver.
     * The blue driver is on the opposite side (180° rotational symmetry), hence + 180° for them.
     */
    public static double RED_DRIVER_FORWARD_DEG = 0;

    public final Follower follower;
    private Alliance alliance = Alliance.BLUE;

    public Drivetrain(HardwareMap hardwareMap) {
        follower = Constants.create(hardwareMap);
    }

    @Override
    public void periodic() {
        follower.update();
    }

    /** Sets which side of the field the driver stands on, for field-centric driving. */
    public void setAlliance(Alliance alliance) {
        this.alliance = alliance;
    }

    /**
     * Field-centric driving: pushing the stick forward always moves the robot away from the driver,
     * whatever its orientation. Pedro frame: +x forward, +y left, positive rotation is
     * counter-clockwise.
     */
    public void driveFieldCentric(double forward, double lateral, double turn) {
        follower.manual(ManualDrive.fieldCentric(
                forward, lateral, turn, follower.pose().heading(), -driverForward()));
    }

    /** Robot-centric driving: pushing the stick forward moves the robot toward its own front. */
    public void driveRobotCentric(double forward, double lateral, double turn) {
        follower.manual(forward, lateral, turn);
    }

    /** Use when the robot faces away from the driver: resets the heading without changing x and y. */
    public void resetHeading() {
        setHeadingFromDriver(0);
    }

    /**
     * Sets the heading from which way the robot faces, seen by the driver: 0 = away from the driver, 90 = the
     * driver's left, 180 = toward the driver, -90 = the driver's right. Needs the alliance to be set first.
     */
    public void setHeadingFromDriver(double offsetDeg) {
        follower.setHeading(driverForward() + Math.toRadians(offsetDeg));
    }

    public void setPose(Pose pose) {
        follower.setPose(pose);
    }

    public Pose pose() {
        return follower.pose();
    }

    /** Field-frame speed: vx, vy in in/s and omega in rad/s (the Pinpoint's, so the camera does not matter). */
    public Velocity velocity() {
        return follower.velocity();
    }

    /**
     * Moves the position by (dx, dy) inches for the tag correction. Unlike setPose(), nothing is written to the
     * Pinpoint, so the heading and the motion since the last reading are kept.
     */
    public void shiftPosition(double dx, double dy) {
        ((ShiftedLocalizer) follower.localizer).shift(dx, dy);
    }

    /** Turns the heading by dRad for the tag correction, keeping x and y. Nothing is written to the Pinpoint. */
    public void shiftHeading(double dRad) {
        ((ShiftedLocalizer) follower.localizer).shiftHeading(dRad);
    }

    private double driverForward() {
        double deg = RED_DRIVER_FORWARD_DEG + (alliance == Alliance.BLUE ? 180 : 0);
        return Math.toRadians(deg);
    }
}
