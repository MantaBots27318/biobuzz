package org.firstinspires.ftc.teamcode.subsystems;

import com.bylazar.configurables.annotations.Configurable;
import com.qualcomm.robotcore.hardware.DigitalChannel;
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
 * Positions are encoder ticks of the first left motor, 0 = resting position (catapult down),
 * positive = towards the shot. Positive power must move the encoder in the positive direction.
 * Two switches at the bottom of the robot are pressed by the catapult at the right rest position:
 * when at least one of them is pressed, the catapult is armed (ready to shoot).
 *
 * Cycle: arm() (Cross) drives down at ARM_POWER until a switch is pressed, then keeps pushing down at
 * ARM_HOLD_POWER (ARMED) -> shoot() (R1) pushes at POWER for SHOOT_TIME_MS, then the motors are off and the arm
 * stays wherever it ends up -> arm() again. There is no PID. Without springs the motors alone make the shot.
 *
 * periodic() runs all of this, so the subsystem must be registered in Robot.
 */
@Configurable
public class Shooting extends SubsystemBase {
    // Direction of each motor, so that positive power moves the catapult towards the shot
    public static boolean LEFT_REVERSED = true;
    public static boolean LEFT_2_REVERSED = true;
    public static boolean RIGHT_REVERSED = false;

    // Shot. Starting value for the new three-motor, no-spring catapult: raise it once the directions are checked
    public static double POWER = 0.5;
    /** True when the encoder counts down while the catapult moves towards the shot. */
    public static boolean ENCODER_REVERSED = true;
    public static double SHOOT_TIME_MS = 180;

    // Arming: drives down at ARM_POWER until a rest switch is pressed, then holds at ARM_HOLD_POWER (ARMED).
    // No springs to push against, so both are low; a high hold power would stall and heat the motors
    public static double ARM_POWER = 0.35;
    public static double ARM_HOLD_POWER = 0.15;
    /**
     * If no rest switch clicks within this time, the catapult counts as ARMED anyway: it has had time to reach the
     * bottom (user, 2026-12-03). It keeps pushing down; the Driver Hub says the switch was not seen.
     */
    public static double ARM_TIMEOUT_MS = 1000;

    /** Most switches read false when pressed. Set to true if yours read true when pressed. */
    public static boolean SWITCH_PRESSED_WHEN_HIGH = false;

    private enum State { OFF, ARMING, ARMED, SHOOTING }

    private final MotorEx leftMotor;
    private final MotorEx leftMotor2;
    private final MotorEx rightMotor;
    private final DigitalChannel leftSwitch;
    private final DigitalChannel rightSwitch;
    private final ElapsedTime timer = new ElapsedTime();     // time in the current state
    private final ElapsedTime loopTimer = new ElapsedTime(); // time since the last periodic()
    private State state = State.OFF;
    private boolean armedByTimeout = false;
    private int zeroOffset = 0;
    private double lastPosition = 0;
    private double velocity = 0; // ticks per second
    private double lastPower = 0;
    // Which sides push during a shot: both, except for the Shooting Bench's one-side test shots
    private boolean shotLeftOn = true;
    private boolean shotRightOn = true;
    // Switches are read once per loop, at the start of periodic() (each read is a hub request).
    // The counters are for diagnosing missed presses: how many presses each switch showed us.
    private boolean leftRaw, rightRaw, leftPressed, rightPressed;
    private int leftPressCount = 0, rightPressCount = 0;
    private double loopHz = 0;

    public Shooting(HardwareMap hardwareMap) {
        leftMotor = new MotorEx(hardwareMap, HardwareNames.SHOOTER_LEFT);
        leftMotor2 = new MotorEx(hardwareMap, HardwareNames.SHOOTER_LEFT_2);
        rightMotor = new MotorEx(hardwareMap, HardwareNames.SHOOTER_RIGHT);
        leftSwitch = hardwareMap.get(DigitalChannel.class, HardwareNames.REST_SWITCH_LEFT);
        rightSwitch = hardwareMap.get(DigitalChannel.class, HardwareNames.REST_SWITCH_RIGHT);
        leftSwitch.setMode(DigitalChannel.Mode.INPUT);
        rightSwitch.setMode(DigitalChannel.Mode.INPUT);
        readSwitches();
        lastPosition = position();
    }

    /**
     * Arms the catapult: if a rest switch is already pressed it is armed at once, otherwise it
     * drives down until one is. Ignored while shooting, which it would cut short.
     */
    public void arm() {
        if (state == State.SHOOTING) return;
        readSwitches();
        if (restSwitchPressed()) {
            // Already on a switch: armed, exactly as when ARMING reaches the switch
            armedByTimeout = false;
            zeroHere();
            enter(State.ARMED);
            setPower(-ARM_HOLD_POWER);
        } else {
            enter(State.ARMING);
        }
    }

    /** Shoots for SHOOT_TIME_MS, then the motors go off. Ignored unless armed. */
    public void shoot() {
        if (!isArmed()) return;
        enter(State.SHOOTING);
    }

    /** Shoots right now, whatever the state (not armed, arming, off). Only the bypass uses it. Ignored while already shooting. */
    public void forceShoot() {
        if (state == State.SHOOTING) return;
        enter(State.SHOOTING);
    }

    /**
     * Test only (Shooting Bench): one shot with only the left side (true, both chained motors) or only the right
     * side (false), at POWER for SHOOT_TIME_MS, whatever the state. Ignored while shooting.
     */
    public void shootOneSide(boolean left) {
        if (state == State.SHOOTING) return;
        shotLeftOn = left;
        shotRightOn = !left;
        enter(State.SHOOTING);
    }

    /**
     * Test only (Catapult Motor Directions): raw power to each motor, ignoring the _REVERSED settings. The others
     * coast, so a chain partner can be turned by the one that is driven.
     */
    public void testRaw(double left, double left2, double right) {
        state = State.OFF;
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

    /** Motors off, also cancels arming. */
    public void stop() {
        shotLeftOn = true;
        shotRightOn = true;
        enter(State.OFF);
        setPower(0);
    }

    /** True when the motors are off and a rest switch is pressed right now: the only way a shot may start. */
    public boolean isArmed() {
        return state == State.ARMED;
    }


    /** True when the last arming ended on the timeout, without a switch click (check the switches). */
    public boolean armedByTimeout() {
        return armedByTimeout;
    }

    public boolean isArming() {
        return state == State.ARMING;
    }

    public boolean isShooting() {
        return state == State.SHOOTING;
    }

    /** True when at least one of the two rest switches is pressed (OR), as read this loop. */
    public boolean restSwitchPressed() {
        return leftPressed || rightPressed;
    }

    /** Diagnostics: presses seen by the code (rising edges) since the subsystem was created. */
    public int leftPressCount() {
        return leftPressCount;
    }

    public int rightPressCount() {
        return rightPressCount;
    }

    public boolean leftSwitchPressed() {
        return leftPressed;
    }

    public boolean rightSwitchPressed() {
        return rightPressed;
    }

    /** Diagnostics: how often periodic() runs. A low value means short presses can be missed. */
    public double loopHz() {
        return loopHz;
    }

    /**
     * For telemetry: each switch's raw reading (true / false) and what it means with the current
     * SWITCH_PRESSED_WHEN_HIGH. Use the raw value to find out which polarity your switches have.
     */
    public String switchesName() {
        return "left raw=" + leftRaw + " (" + (leftPressed ? "pressed" : "open")
                + "), right raw=" + rightRaw + " (" + (rightPressed ? "pressed" : "open") + ")";
    }

    public String stateName() {
        return state.name().toLowerCase();
    }

    public double velocity() {
        return velocity;
    }

    public double power() {
        return lastPower;
    }

    /** Ticks from the last place a rest switch was found pressed while arming (0). */
    public double position() {
        double ticks = leftMotor.getCurrentPosition() - zeroOffset;
        return ENCODER_REVERSED ? -ticks : ticks;
    }

    @Override
    public void periodic() {
        double dt = Math.max(loopTimer.seconds(), 1e-3);
        loopTimer.reset();
        loopHz = 1.0 / dt;
        readSwitches();
        double position = position();
        velocity = (position - lastPosition) / dt;
        lastPosition = position;

        switch (state) {
            case ARMING:
                if (restSwitchPressed() || timer.milliseconds() >= ARM_TIMEOUT_MS) {
                    armedByTimeout = !restSwitchPressed();
                    zeroHere();
                    enter(State.ARMED);
                    setPower(-ARM_HOLD_POWER);
                } else {
                    setPower(-ARM_POWER);
                }
                break;

            case SHOOTING:
                setShotPower(POWER);
                if (timer.milliseconds() >= SHOOT_TIME_MS) {
                    shotLeftOn = true;
                    shotRightOn = true;
                    enter(State.OFF);
                    setPower(0);
                }
                break;
            default:
                break;
        }
    }

    /** Calls the current position 0 (rest). Only for telemetry: nothing is controlled from it. */
    private void zeroHere() {
        zeroOffset = leftMotor.getCurrentPosition(); // the raw reading here is now 0
        lastPosition = 0;
    }

    private void readSwitches() {
        leftRaw = leftSwitch.getState();
        rightRaw = rightSwitch.getState();
        boolean wasLeft = leftPressed, wasRight = rightPressed;
        leftPressed = leftRaw == SWITCH_PRESSED_WHEN_HIGH;
        rightPressed = rightRaw == SWITCH_PRESSED_WHEN_HIGH;
        if (leftPressed && !wasLeft) leftPressCount++;
        if (rightPressed && !wasRight) rightPressCount++;
    }

    private void enter(State newState) {
        state = newState;
        timer.reset();
    }

    private void setPower(double power) {
        lastPower = power;
        drive(power, power);
    }

    /** Like setPower(), but a side left out of a one-side test shot gets 0. */
    private void setShotPower(double power) {
        lastPower = power;
        drive(shotLeftOn ? power : 0, shotRightOn ? power : 0);
    }

    /** Positive = towards the shot, for every motor. */
    private void drive(double left, double right) {
        leftMotor.set(LEFT_REVERSED ? -left : left);
        leftMotor2.set(LEFT_2_REVERSED ? -left : left);
        rightMotor.set(RIGHT_REVERSED ? -right : right);
    }
}
