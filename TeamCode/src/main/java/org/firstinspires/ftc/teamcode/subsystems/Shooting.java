package org.firstinspires.ftc.teamcode.subsystems;

import com.bylazar.configurables.annotations.Configurable;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.SubsystemBase;
import com.seattlesolvers.solverslib.hardware.motors.Motor;
import com.seattlesolvers.solverslib.hardware.motors.MotorEx;

import org.firstinspires.ftc.teamcode.robot.HardwareNames;

/**
 * Catapult shooter: three motors driven together, no springs (2026-12-13). One on the right, two on the left
 * linked by a chain. The two chained motors MUST turn the chain the same way, or they fight each other: check with
 * "Catapult Motor Directions" after any wiring or mechanical change.
 *
 * shoot() runs all three at POWER for SHOOT_TIME_MS, then turns them off. The catapult is put back down by hand.
 * Nothing checks where it is, so shooting while it is still up drives the motors into the end stop.
 *
 * periodic() ends the shot, so the subsystem must be registered in Robot.
 */
@Configurable
public class Shooting extends SubsystemBase {
    // Direction of each motor, so that positive power moves the catapult towards the shot
    public static boolean LEFT_REVERSED = true;
    public static boolean LEFT_2_REVERSED = true;
    public static boolean RIGHT_REVERSED = false;

    // Starting values for the three-motor, no-spring catapult: raise them once the directions are checked
    public static double POWER = 0.5;
    public static double SHOOT_TIME_MS = 180;

    private final MotorEx leftMotor;
    private final MotorEx leftMotor2;
    private final MotorEx rightMotor;
    private final ElapsedTime timer = new ElapsedTime();
    private boolean shooting = false;
    private double lastPower = 0;
    // Which sides push during a shot: both, except for the Shooting Bench's one-side test shots
    private boolean shotLeftOn = true;
    private boolean shotRightOn = true;

    public Shooting(HardwareMap hardwareMap) {
        leftMotor = new MotorEx(hardwareMap, HardwareNames.SHOOTER_LEFT);
        leftMotor2 = new MotorEx(hardwareMap, HardwareNames.SHOOTER_LEFT_2);
        rightMotor = new MotorEx(hardwareMap, HardwareNames.SHOOTER_RIGHT);
    }

    /** One shot. Ignored while already shooting. */
    public void shoot() {
        start(true, true);
    }

    /** Test only (Shooting Bench): one shot with only the left side (both chained motors) or only the right side. */
    public void shootOneSide(boolean left) {
        start(left, !left);
    }

    private void start(boolean left, boolean right) {
        if (shooting) return;
        shotLeftOn = left;
        shotRightOn = right;
        shooting = true;
        timer.reset();
    }

    /** Motors off. */
    public void stop() {
        shooting = false;
        lastPower = 0;
        drive(0, 0);
    }

    /**
     * Test only (Catapult Motor Directions): raw power to each motor, ignoring the _REVERSED settings. The others
     * coast, so a chain partner can be turned by the one that is driven.
     */
    public void testRaw(double left, double left2, double right) {
        shooting = false;
        leftMotor.setZeroPowerBehavior(Motor.ZeroPowerBehavior.FLOAT);
        leftMotor2.setZeroPowerBehavior(Motor.ZeroPowerBehavior.FLOAT);
        rightMotor.setZeroPowerBehavior(Motor.ZeroPowerBehavior.FLOAT);
        leftMotor.set(left);
        leftMotor2.set(left2);
        rightMotor.set(right);
    }

    /** Test only: raw encoder ticks of the left, second left and right motor. */
    public int[] rawTicks() {
        return new int[] {leftMotor.getCurrentPosition(), leftMotor2.getCurrentPosition(),
                rightMotor.getCurrentPosition()};
    }

    public boolean isShooting() {
        return shooting;
    }

    public String stateName() {
        return shooting ? "shooting" : "off";
    }

    public double power() {
        return lastPower;
    }

    @Override
    public void periodic() {
        if (!shooting) return;
        if (timer.milliseconds() >= SHOOT_TIME_MS) {
            stop();
            return;
        }
        lastPower = POWER;
        drive(shotLeftOn ? POWER : 0, shotRightOn ? POWER : 0);
    }

    /** Positive = towards the shot, for every motor. */
    private void drive(double left, double right) {
        leftMotor.set(LEFT_REVERSED ? -left : left);
        leftMotor2.set(LEFT_2_REVERSED ? -left : left);
        rightMotor.set(RIGHT_REVERSED ? -right : right);
    }
}
