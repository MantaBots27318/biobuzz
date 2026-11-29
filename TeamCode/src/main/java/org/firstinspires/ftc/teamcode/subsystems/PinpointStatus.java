package org.firstinspires.ftc.teamcode.subsystems;

import com.qualcomm.hardware.gobilda.GoBildaPinpointDriver;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.seattlesolvers.solverslib.command.SubsystemBase;

import org.firstinspires.ftc.teamcode.robot.HardwareNames;

/**
 * What the Pinpoint says about itself: its status (it notices a pod that is not plugged in), each pod's raw count and
 * its update rate. For the "Pinpoint Check" test. Only reads what Pedro's localizer already fetched in this loop
 * (it calls the Pinpoint's update() every loop), so it costs no extra I2C request. Create the Drivetrain first.
 */
public class PinpointStatus extends SubsystemBase {
    private final GoBildaPinpointDriver pinpoint;

    public PinpointStatus(HardwareMap hardwareMap) {
        pinpoint = hardwareMap.get(GoBildaPinpointDriver.class, HardwareNames.PINPOINT);
    }

    /** Raw count of the forward pod (the one in the X socket). */
    public int xPodTicks() {
        return pinpoint.getEncoderX();
    }

    /** Raw count of the strafe pod (the one in the Y socket). */
    public int yPodTicks() {
        return pinpoint.getEncoderY();
    }

    /** How many times a second the Pinpoint updates itself. */
    public double frequencyHz() {
        return pinpoint.getFrequency();
    }

    /** The Pinpoint's status in plain words, with what to do when it is a fault. */
    public String statusLine() {
        GoBildaPinpointDriver.DeviceStatus status = pinpoint.getDeviceStatus();
        if (status == null) return "unknown";
        switch (status) {
            case READY:
                return "READY";
            case CALIBRATING:
                return "CALIBRATING: keep the robot still";
            case NOT_READY:
                return "NOT READY: wait, or restart the robot";
            case FAULT_X_POD_NOT_DETECTED:
                return "X POD NOT DETECTED: plug the forward pod into the X socket";
            case FAULT_Y_POD_NOT_DETECTED:
                return "Y POD NOT DETECTED: plug the strafe pod into the Y socket";
            case FAULT_NO_PODS_DETECTED:
                return "NO PODS DETECTED: check both pod cables";
            case FAULT_IMU_RUNAWAY:
                return "IMU FAULT: heading is drifting, restart the robot while it stands still";
            case FAULT_BAD_READ:
                return "BAD READ: check the Pinpoint's I2C cable";
            default:
                return status.toString();
        }
    }

    public boolean isReady() {
        return pinpoint.getDeviceStatus() == GoBildaPinpointDriver.DeviceStatus.READY;
    }
}
