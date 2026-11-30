package org.firstinspires.ftc.teamcode.subsystems;

import com.bylazar.configurables.annotations.Configurable;
import com.qualcomm.robotcore.hardware.DigitalChannel;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.qualcomm.robotcore.util.Range;
import com.seattlesolvers.solverslib.command.SubsystemBase;
import com.seattlesolvers.solverslib.hardware.motors.MotorEx;

import org.firstinspires.ftc.teamcode.robot.HardwareNames;

/**
 * Catapult shooter: two motors driven together, with springs.
 *
 * Positions are encoder ticks of the left motor, 0 = resting position (catapult down),
 * positive = towards the shot. Positive power must move the encoder in the positive direction.
 * Two switches at the bottom of the robot are pressed by the catapult at the right rest position:
 * when at least one of them is pressed, the catapult is at rest, and the encoder is set to 0.
 *
 * Sequence: home() goes down gently until a switch is pressed -> a PID holds the catapult at rest
 * all the time -> shoot() pushes at POWER for SHOOT_TIME_MS -> the catapult is stopped by the bar
 * at the top -> the target then slides down to rest at a limited speed, so it does not slam on the
 * floor, until a switch is pressed -> the PID holds it at rest again.
 *
 * periodic() runs all of this, so the subsystem must be registered in Robot.
 */
@Configurable
public class Shooting extends SubsystemBase {
    // Shot
    public static double POWER = 1;
    /** True when the encoder counts down while the catapult moves towards the shot. */
    public static boolean ENCODER_REVERSED = true;
    public static double SHOOT_TIME_MS = 160;

    // Position PID (ticks -> power). Start with kP only, then add kD to damp, kI only if needed
    public static double KP = 0.1;
    public static double KI = 0.0;
    public static double KD = 0.0;
    /** Constant power added while holding, to fight the springs (negative if they pull up). */
    public static double HOLD_FEEDFORWARD = -2.0;
    public static double HOLD_MAX_POWER = 0.56;

    // Return to rest: the target slides down instead of jumping, which gives a soft landing
    public static double RETURN_SPEED_TICKS_PER_S = 300;
    public static double RETURN_MAX_POWER = 0.3;
    /** The catapult counts as at rest within this many ticks of 0. */
    public static double REST_TOLERANCE_TICKS = 10;

    // Homing: drives down gently until a rest switch is pressed
    public static double HOME_POWER = 0.65;
    public static double HOME_TIMEOUT_MS = 4000;

    /** Most switches read false when pressed. Set to true if yours read true when pressed. */
    public static boolean SWITCH_PRESSED_WHEN_HIGH = false;

    private enum State { OFF, HOMING, HOLDING, SHOOTING, RETURNING }

    private final MotorEx leftMotor;
    private final MotorEx rightMotor;
    private final DigitalChannel leftSwitch;
    private final DigitalChannel rightSwitch;
    private final ElapsedTime timer = new ElapsedTime();     // time in the current state
    private final ElapsedTime loopTimer = new ElapsedTime(); // time since the last periodic()
    private State state = State.OFF;
    private boolean homed = false;
    private int zeroOffset = 0;
    private double target = 0;
    private double integral = 0;
    private double lastPosition = 0;
    private double velocity = 0; // ticks per second
    private double lastPower = 0;
    // Switches are read once per loop, at the start of periodic() (each read is a hub request).
    // The counters are for diagnosing missed presses: how many presses each switch showed us.
    private boolean leftRaw, rightRaw, leftPressed, rightPressed;
    private int leftPressCount = 0, rightPressCount = 0;
    private double loopHz = 0;

    public Shooting(HardwareMap hardwareMap) {
        leftMotor = new MotorEx(hardwareMap, HardwareNames.SHOOTER_LEFT);
        rightMotor = new MotorEx(hardwareMap, HardwareNames.SHOOTER_RIGHT);
        leftSwitch = hardwareMap.get(DigitalChannel.class, HardwareNames.REST_SWITCH_LEFT);
        rightSwitch = hardwareMap.get(DigitalChannel.class, HardwareNames.REST_SWITCH_RIGHT);
        leftSwitch.setMode(DigitalChannel.Mode.INPUT);
        rightSwitch.setMode(DigitalChannel.Mode.INPUT);
        readSwitches();
        lastPosition = position();
    }

    /** Finds the rest position: goes down gently until a switch is pressed, calls that 0, then holds it. */
    public void home() {
        if(state == State.HOLDING)
            return;
        readSwitches();
        if (restSwitchPressed())
            zeroHere();
        else 
            enter(State.HOMING);
    }

    /** Calls the current position 0 (rest) and holds it. Also used when a switch is pressed. */
    public void zeroHere() {
        zeroOffset = leftMotor.getCurrentPosition(); // the raw reading here is now 0
        lastPosition = 0;
        homed = true;
        target = 0;
        enter(State.HOLDING);
    }

    /** Shoots for SHOOT_TIME_MS, then comes back to rest by itself. Ignored until homed. */
    public void shoot() {
        if (!homed || state == State.HOMING) return;
        enter(State.SHOOTING);
    }

    /** Goes back to rest now, softly, without shooting. Ignored until homed. */
    public void returnToRest() {
        if (!homed || state == State.HOMING) return;
        startReturn();
    }

    /** Motors off. The springs are no longer held: use only to stop everything. */
    public void stop() {
        enter(State.OFF);
        setPower(0);
    }

    public boolean isHomed() {
        return homed;
    }

    public boolean isBusy() {
        return state == State.HOMING || state == State.SHOOTING || state == State.RETURNING;
    }

    public boolean atRest() {
        return homed && Math.abs(position()) <= REST_TOLERANCE_TICKS;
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

    /** For tuning and telemetry. */
    public double target() {
        return target;
    }

    public double velocity() {
        return velocity;
    }

    public double power() {
        return lastPower;
    }

    /** Ticks from the rest position (0). */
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
            case HOMING:
                if (restSwitchPressed()) {
                    zeroHere();
                } else if (timer.milliseconds() >= HOME_TIMEOUT_MS) {
                    stop(); // never found the switches: do not keep pushing
                } else {
                    setPower(-HOME_POWER);
                }
                break;
            case SHOOTING:
                setPower(POWER);
                if (timer.milliseconds() >= SHOOT_TIME_MS) startReturn();
                break;
            case RETURNING:
                // A switch pressed means the catapult is at rest: stop here and hold
                if (restSwitchPressed()) {
                    zeroHere();
                    break;
                }
                // The target slides towards 0 at a limited speed, the PID follows it
                double step = RETURN_SPEED_TICKS_PER_S * dt;
                if (Math.abs(target) <= step) target = 0;
                else target -= Math.signum(target) * step;
                setPower(pid(position, dt, RETURN_MAX_POWER));
                if (target == 0 && Math.abs(position) <= REST_TOLERANCE_TICKS) enter(State.HOLDING);
                break;
            case HOLDING:
                target = 0;
                setPower(pid(position, dt, HOLD_MAX_POWER));
                break;
            default:
                break;
        }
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

    private void startReturn() {
        // Start from where the catapult really is (against the bar), not from a far-away target
        target = position();
        integral = 0;
        enter(State.RETURNING);
    }

    private double pid(double position, double dt, double maxPower) {
        double error = target - position;
        integral = KI == 0 ? 0 : Range.clip(integral + error * dt, -maxPower / KI, maxPower / KI);
        // Derivative on the measurement (not the error), so a moving target does not kick the output
        double output = KP * error + KI * integral - KD * velocity + HOLD_FEEDFORWARD;
        return Range.clip(output, -maxPower, maxPower);
    }

    private void enter(State newState) {
        state = newState;
        timer.reset();
    }

    private void setPower(double power) {
        lastPower = power;
        // Same sign on both motors, as in ShootingTest: they face each other, so the direction
        // of each one is set in the Driver Hub configuration
        leftMotor.set(-power);
        rightMotor.set(power);
    }
}
