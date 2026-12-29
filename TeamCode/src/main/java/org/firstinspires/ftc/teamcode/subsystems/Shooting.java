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
 * "Catapult Motor Directions" after any wiring or mechanical change. Left 2 has no encoder cable: the arm angle comes
 * from left 1 and right.
 *
 * A shot (2026-12-19): full POWER until the arm reaches RELEASE_DEG (the balls have left by then: slow-motion
 * videos show they leave before the door stop), then a short backward push (BRAKE_POWER) until the arm has almost
 * stopped, so it hits the door stop softer and never reaches the Limelight bar. The brake never shortens the push: the
 * door stop takes what is left (user, 2026-12-19). MAX_PUSH_MS ends the push if the angle is
 * never reached. While RELEASE_DEG is 0 (not measured yet), the shot is the old one: POWER for SHOOT_TIME_MS, no brake.
 *
 * Rest and homing (user, 2026-12-19): the two rest switches only zero the encoders. The rubber at the bottom pushes
 * the arm back up a little, so a switch reads open with the arm simply lying down: to reach them the motors press
 * down gently (HOME_POWER) until one clicks (left OR right); that position is saved as 0 deg and the motors then hold
 * the arm at 0 (REST, REST_KP). OpModes call initLoop() in INIT to home there (allowed for the catapult, PLAN.md
 * 2026-12-01). If no switch clicks within HOME_MAX_MS, it holds where it is (homeFailed()).
 *
 * Return (2026-12-19, user): after the brake the arm stays up, and gravity alone does not bring it down reliably, so
 * the motors do: a target angle glides from where the arm is to 0 in RETURN_TIME_MS, slow at the start and the end
 * (user: 0.5 to 0.75 s, "not a frightening split second"), and the motors keep the arm on it (power = RETURN_KP x the
 * error), so gravity cannot make it run ahead (steering by speed was jerky). Then it homes again (new 0 after every
 * shot) and holds. The shot is over (isShooting() false) only once it is back at REST, so the next shot waits.
 *
 * Brake end (2026-12-19, Bench logs): right after the brake starts, the motors swing back through the slack of the
 * gears or chain for 12-36 ms while the arm keeps going: the readings freeze (and the speed reads about 0), so the
 * speed cannot tell when the arm stops. A real stop or a bounce off the door stop makes the angle DROP: the brake
 * ends once the arm is BRAKE_END_DROP_DEG below the highest angle of the shot (right in every shot logged
 * 2026-12-19). Braking on after the arm hits the door stop pulls it off the stop and makes it bounce. Past about 150 deg gravity pulls the arm toward the Limelight bar, so the arm is never
 * left with the motors off up there: after the brake it either comes back down or is held.
 *
 * The Shooting Bench turns the return off after a shot (setAutoReturn(false), user 2026-12-19) to see where the arm
 * stops: it is held pressed gently against the highest point it reached (the door stop), STOP_PRESS_DEG beyond it,
 * so it does not sag and bounce (user, 2026-12-19). Its shot button (user, 2026-12-19: two presses, never both at once):
 * bringDown() while the arm is not readyToShoot() (not at REST), else shootSides().
 *
 * Defense (2026-12-19, user): toggleDefense() raises the arm to DEFENSE_DEG (the door stop) and holds it there; the
 * next toggle brings it back down through the return. No shot while it is up.
 *
 * The angle is in motor degrees from where a rest switch last clicked (before the first homing: from the lowest
 * position seen). periodic() runs the shot, so the subsystem must be registered.
 */
@Configurable
public class Shooting extends SubsystemBase {
    // Direction of each motor, so that positive power moves the catapult towards the shot (checked 2026-12-19; right
    // turned the other way after the rewiring, re-checked 2026-12-29 with "Catapult Motor Directions")
    public static boolean LEFT_REVERSED = true;
    public static boolean LEFT_2_REVERSED = true;
    public static boolean RIGHT_REVERSED = true;

    // Test values (2026-12-19, no benne): raise POWER step by step in the Bench; set the final values before merging
    public static double POWER = 1;
    // Motor degrees from rest where the push stops: the door stop (148 by hand; the balls leave before it, slow-motion
    // videos), user 2026-12-19: only the balls' speed matters. Limelight bar 243. 0 = old time mode below, no brake
    public static double RELEASE_DEG = 148;
    // Backup end of the push in angle mode: 235 ms broke the benne (2026-12-19)
    public static double MAX_PUSH_MS = 220;
    // Backward push after the release, until the arm is BRAKE_END_DROP_DEG below its highest angle (BRAKE_MIN_MS at
    // least, BRAKE_MAX_MS at most)
    public static double BRAKE_POWER = 1;
    public static double BRAKE_END_DROP_DEG = 2;
    public static double BRAKE_MIN_MS = 30;
    public static double BRAKE_MAX_MS = 150;
    // Return after the brake (and after defense): see the class comment. RETURN_MAX_MS ends it anyway
    public static double RETURN_TIME_MS = 600;
    public static double RETURN_KP = 0.03;
    public static double RETURN_MAX_POWER = 0.6;
    // Already this close to 0 when the return starts: no glide, straight to homing
    public static double READY_DEG = 3;
    // Homing: press down at HOME_POWER until a rest switch clicks (HOME_MAX_MS at most), then hold 0 with REST_KP
    public static double HOME_POWER = 0.2;
    public static double HOME_MAX_MS = 1500;
    public static double REST_KP = 0.03;
    public static double REST_MAX_POWER = 0.3;
    /** Most switches read false when pressed. Set to true if yours read true when pressed. */
    public static boolean SWITCH_PRESSED_WHEN_HIGH = false;
    public static double RETURN_MAX_MS = 1500;
    // Defense: arm held at DEFENSE_DEG. Power = HOLD_KP x the angle error, at most HOLD_MAX_POWER either way
    public static double DEFENSE_DEG = 148;
    public static double HOLD_KP = 0.02;
    public static double HOLD_MAX_POWER = 0.6;
    // Bench, after a shot: hold target this far beyond the highest angle reached, so the arm presses on the door stop
    // (HOLD_KP x 5 = 0.1 power there); if the stop were not there, it would only go this far
    public static double STOP_PRESS_DEG = 5;
    // Time mode only (RELEASE_DEG = 0): the push length, then motors off
    public static double SHOOT_TIME_MS = 180;
    // Motors off: true = they resist (the arm comes down slowly), false = they let go (it falls freely)
    public static boolean BRAKE_WHEN_OFF = true;
    // goBILDA 5203 435 RPM: 384.5 encoder counts per output turn
    public static double TICKS_PER_REV = 384.5;

    public enum Phase { OFF, HOMING, REST, PUSH, BRAKE, RETURN, HOLD }

    private final MotorEx leftMotor;
    private final MotorEx leftMotor2;
    private final MotorEx rightMotor;
    private final ElapsedTime shotTimer = new ElapsedTime();
    private final ElapsedTime brakeTimer = new ElapsedTime();
    private final ElapsedTime returnTimer = new ElapsedTime();
    private final ElapsedTime readTimer = new ElapsedTime();

    private Phase phase = Phase.OFF;
    // The zero-power mode last sent to the motors: each send is one hub command per motor, so it is sent only when it
    // changes (re-sending it at the release made that loop 17-24 ms instead of 8, logs 2026-12-19)
    private Motor.ZeroPowerBehavior currentBehavior = null;
    private double lastPower = 0;
    // Which sides push during a shot: both, except for the Shooting Bench's one-side test shots
    private boolean shotLeftOn = true;
    private boolean shotRightOn = true;
    // False in the Shooting Bench: the arm stays where the brake left it
    private boolean autoReturn = true;
    private final DigitalChannel leftSwitch;
    private final DigitalChannel rightSwitch;
    private boolean leftPressed = false;
    private boolean rightPressed = false;
    private boolean homed = false;
    private boolean homeFailed = false;
    private boolean initHomingStarted = false;
    private final ElapsedTime homeTimer = new ElapsedTime();
    // Target of the HOLD phase, and whether it is the defense (else: the Bench holding the arm after a shot)
    private double holdDeg = 0;
    private boolean holdIsDefense = false;
    private double returnFromDeg = 0;
    // The push power of the shot in progress (POWER, or the shot table's)
    private double shotPower = POWER;

    // Encoder readings, positive = toward the shot: [left 1, left 2, right]
    private final int[] ticks = new int[3];
    private final int[] restTicks = new int[3];
    private final double[] rpm = new double[3];
    private boolean firstRead = true;
    private double armDeg = 0;
    private double armRpm = 0;

    // What the last shot did, for the Bench and the logs
    private double releaseMs = -1;
    private double releaseDeg = 0;
    private double releaseRpm = 0;
    private boolean releaseByAngle = false;
    private double highestDeg = 0;
    private double backDownMs = -1;
    private boolean returnTimedOut = false;

    public Shooting(HardwareMap hardwareMap) {
        leftMotor = new MotorEx(hardwareMap, HardwareNames.SHOOTER_LEFT);
        leftMotor2 = new MotorEx(hardwareMap, HardwareNames.SHOOTER_LEFT_2);
        rightMotor = new MotorEx(hardwareMap, HardwareNames.SHOOTER_RIGHT);
        leftSwitch = hardwareMap.get(DigitalChannel.class, HardwareNames.REST_SWITCH_LEFT);
        rightSwitch = hardwareMap.get(DigitalChannel.class, HardwareNames.REST_SWITCH_RIGHT);
        leftSwitch.setMode(DigitalChannel.Mode.INPUT);
        rightSwitch.setMode(DigitalChannel.Mode.INPUT);
        setOffBehavior();
        readEncoders();
    }

    /**
     * Call once per INIT loop (the scheduler does not run in INIT): homes the arm on the first call, then runs it.
     * Not needed after START: periodic() runs then.
     */
    public void initLoop() {
        if (!initHomingStarted) {
            initHomingStarted = true;
            if (phase == Phase.OFF) startHoming();
        }
        periodic();
    }

    /** One shot at POWER. Ignored while already shooting. */
    public void shoot() {
        start(true, true, POWER);
    }

    /** One shot at its own push power (from the shot table, piece 21), clipped to 0..1. RELEASE_DEG is the same. */
    public void shoot(double power) {
        start(true, true, Math.max(0, Math.min(1, power)));
    }

    /** Test only (Shooting Bench): glides the arm down and homes it, from held up after a shot, or from off. */
    public void bringDown() {
        if (phase == Phase.HOLD && !holdIsDefense) phase = Phase.OFF;
        if (phase != Phase.OFF) return;
        startReturn();
    }

    /** True when the arm is homed and held at 0, ready for a shot. */
    public boolean readyToShoot() {
        return phase == Phase.REST;
    }

    /** True if the last homing ended on HOME_MAX_MS with no switch click (0 not refreshed). */
    public boolean homeFailed() {
        return homeFailed;
    }

    /** True once a rest switch has clicked during a homing: angles are from there. */
    public boolean homed() {
        return homed;
    }

    /** True when at least one rest switch is pressed, as read this loop (display only: see the class comment). */
    public boolean restSwitchPressed() {
        return leftPressed || rightPressed;
    }

    public boolean leftSwitchPressed() {
        return leftPressed;
    }

    public boolean rightSwitchPressed() {
        return rightPressed;
    }

    /** Test only (Shooting Bench): one shot with both sides, only the left (both chained motors) or only the right. */
    public void shootSides(boolean left, boolean right) {
        start(left, right, POWER);
    }

    /** True: after the brake the motors drive the arm back down (match use). False: it stays up (Bench). */
    public void setAutoReturn(boolean on) {
        autoReturn = on;
    }

    private void start(boolean left, boolean right, double power) {
        if (phase != Phase.OFF && phase != Phase.REST) return;
        shotPower = power;
        shotLeftOn = left;
        shotRightOn = right;
        releaseMs = -1;
        releaseDeg = 0;
        releaseRpm = 0;
        backDownMs = -1;
        returnTimedOut = false;
        highestDeg = armDeg;
        phase = Phase.PUSH;
        shotTimer.reset();
    }

    /** Motors off. */
    public void stop() {
        phase = Phase.OFF;
        lastPower = 0;
        setOffBehavior();
        drive(0, 0);
    }

    /**
     * Defense: raises the arm to DEFENSE_DEG and holds it there; called again, drives it back down. Ignored during a
     * shot.
     */
    public void toggleDefense() {
        if (phase == Phase.HOLD) {
            startReturn();
        } else if (phase == Phase.OFF || phase == Phase.REST) {
            startHold(DEFENSE_DEG, true);
        }
    }

    public boolean isDefending() {
        return phase == Phase.HOLD && holdIsDefense;
    }

    /**
     * Test only (Catapult Motor Directions): raw power to each motor, ignoring the _REVERSED settings. The others
     * coast, so a chain partner can be turned by the one that is driven.
     */
    public void testRaw(double left, double left2, double right) {
        phase = Phase.OFF;
        setBehavior(Motor.ZeroPowerBehavior.FLOAT);
        leftMotor.set(left);
        leftMotor2.set(left2);
        rightMotor.set(right);
    }

    /** Test only: raw encoder ticks of the left, second left and right motor. */
    public int[] rawTicks() {
        return new int[] {leftMotor.getCurrentPosition(), leftMotor2.getCurrentPosition(),
                rightMotor.getCurrentPosition()};
    }

    /** True from the press until the arm is back at REST (or, in the Bench, held up after the brake); also homing. */
    public boolean isShooting() {
        return phase == Phase.PUSH || phase == Phase.BRAKE || phase == Phase.RETURN || phase == Phase.HOMING;
    }

    public Phase phase() {
        return phase;
    }

    public String stateName() {
        switch (phase) {
            case HOMING: return "homing (pressing down to the switches)";
            case REST: return homeFailed ? "at rest (NO SWITCH CLICK: 0 not refreshed)" : "at rest, held at 0";
            case PUSH: return "pushing";
            case BRAKE: return "braking";
            case RETURN: return "coming back down";
            case HOLD: return holdIsDefense ? "DEFENSE (held up)" : "held where it stopped";
            default: return "off";
        }
    }

    public double power() {
        return lastPower;
    }

    /** True when the push stops at RELEASE_DEG, false in the old time mode (RELEASE_DEG not measured). */
    public static boolean angleMode() {
        return RELEASE_DEG > 0;
    }

    /** Arm angle in motor degrees from rest (average of left 1 and right). */
    public double armDeg() {
        return armDeg;
    }

    /** Arm speed in motor RPM, positive toward the shot (average of left 1 and right). */
    public double armRpm() {
        return armRpm;
    }

    /** Speed of one motor in RPM, positive toward the shot: 0 = left 1, 1 = left 2 (no encoder), 2 = right. */
    public double motorRpm(int motor) {
        return rpm[motor];
    }

    /** Angle of one motor in degrees from rest: 0 = left 1, 1 = left 2 (no encoder), 2 = right. */
    public double motorDeg(int motor) {
        return (ticks[motor] - restTicks[motor]) / TICKS_PER_REV * 360;
    }

    /** Ms after the press when the push ended in the last shot, -1 if it has not ended yet. */
    public double releaseMs() {
        return releaseMs;
    }

    public double releaseDeg() {
        return releaseDeg;
    }

    /** The push power of the last shot (POWER or the shot table's). */
    public double shotPower() {
        return shotPower;
    }

    /** Arm speed when the push ended: what sets the throw. */
    public double releaseRpm() {
        return releaseRpm;
    }

    /** True if the last push ended at RELEASE_DEG, false if it ended on time (time mode or MAX_PUSH_MS). */
    public boolean releaseByAngle() {
        return releaseByAngle;
    }

    /** Highest arm angle since the last shot started: how far the arm went. */
    public double highestDeg() {
        return highestDeg;
    }

    /** Ms after the press when the arm was back at REST after the last shot, -1 if not yet. */
    public double backDownMs() {
        return backDownMs;
    }

    /** True if the last return or homing ran out of time (RETURN_MAX_MS or HOME_MAX_MS). */
    public boolean returnTimedOut() {
        return returnTimedOut;
    }

    /** Ms since the last shot started. */
    public double shotMs() {
        return shotTimer.milliseconds();
    }

    @Override
    public void periodic() {
        readEncoders();
        highestDeg = Math.max(highestDeg, armDeg);

        if (phase == Phase.PUSH) {
            double ms = shotTimer.milliseconds();
            boolean byAngle = angleMode();
            boolean done = byAngle ? armDeg >= RELEASE_DEG || ms >= MAX_PUSH_MS : ms >= SHOOT_TIME_MS;
            if (done) {
                releaseMs = ms;
                releaseDeg = armDeg;
                releaseRpm = armRpm;
                releaseByAngle = byAngle && armDeg >= RELEASE_DEG;
                if (byAngle) {
                    startBrake();
                } else {
                    stop();
                }
            } else {
                lastPower = shotPower;
                drive(shotLeftOn ? shotPower : 0, shotRightOn ? shotPower : 0);
            }
        }

        if (phase == Phase.BRAKE) {
            double ms = brakeTimer.milliseconds();
            boolean dropped = armDeg <= highestDeg - BRAKE_END_DROP_DEG;
            if ((ms >= BRAKE_MIN_MS && dropped) || ms >= BRAKE_MAX_MS) {
                if (autoReturn) {
                    startReturn();
                } else {
                    startHold(highestDeg + STOP_PRESS_DEG, false);
                }
            } else {
                lastPower = -BRAKE_POWER;
                drive(shotLeftOn ? -BRAKE_POWER : 0, shotRightOn ? -BRAKE_POWER : 0);
            }
        }

        if (phase == Phase.RETURN) {
            double ms = returnTimer.milliseconds();
            // Already down at the start: no glide, only the pull to the switch
            double glideMs = returnFromDeg <= READY_DEG ? 0 : RETURN_TIME_MS;
            if (ms >= glideMs || restSwitchPressed()) {
                startHoming();
            } else if (ms >= RETURN_MAX_MS) {
                returnTimedOut = true;
                startHoming();
            } else {
                double target = returnFromDeg * (1 + Math.cos(Math.PI * ms / glideMs)) / 2;
                double power = Math.max(-RETURN_MAX_POWER, Math.min(RETURN_MAX_POWER, RETURN_KP * (target - armDeg)));
                lastPower = power;
                drive(power, power);
            }
        }

        if (phase == Phase.HOMING) {
            if (restSwitchPressed()) {
                // The click: this is 0 from now on
                for (int i = 0; i < 3; i++) restTicks[i] = ticks[i];
                armDeg = 0;
                homed = true;
                homeFailed = false;
                startRest();
            } else if (homeTimer.milliseconds() >= HOME_MAX_MS) {
                homeFailed = true;
                returnTimedOut = true;
                startRest();
            } else {
                lastPower = -HOME_POWER;
                drive(-HOME_POWER, -HOME_POWER);
            }
        }

        if (phase == Phase.REST) {
            double power = Math.max(-REST_MAX_POWER, Math.min(REST_MAX_POWER, REST_KP * -armDeg));
            lastPower = power;
            drive(power, power);
        }

        if (phase == Phase.HOLD) {
            double power = Math.max(-HOLD_MAX_POWER, Math.min(HOLD_MAX_POWER, HOLD_KP * (holdDeg - armDeg)));
            lastPower = power;
            drive(power, power);
        }
    }

    private void startHoming() {
        phase = Phase.HOMING;
        homeTimer.reset();
        setBehavior(Motor.ZeroPowerBehavior.BRAKE);
    }

    private void startRest() {
        phase = Phase.REST;
        if (backDownMs < 0 && releaseMs >= 0) backDownMs = shotTimer.milliseconds();
    }

    private void startHold(double deg, boolean defense) {
        phase = Phase.HOLD;
        holdDeg = deg;
        holdIsDefense = defense;
        setBehavior(Motor.ZeroPowerBehavior.BRAKE);
    }

    private void startReturn() {
        phase = Phase.RETURN;
        returnFromDeg = armDeg;
        returnTimer.reset();
        setBehavior(Motor.ZeroPowerBehavior.BRAKE);
    }

    private void startBrake() {
        phase = Phase.BRAKE;
        brakeTimer.reset();
        setBehavior(Motor.ZeroPowerBehavior.BRAKE);
    }

    private void readEncoders() {
        boolean leftHigh = leftSwitch.getState();
        boolean rightHigh = rightSwitch.getState();
        leftPressed = leftHigh == SWITCH_PRESSED_WHEN_HIGH;
        rightPressed = rightHigh == SWITCH_PRESSED_WHEN_HIGH;
        int[] raw = rawTicks();
        int[] now = {
                LEFT_REVERSED ? -raw[0] : raw[0],
                LEFT_2_REVERSED ? -raw[1] : raw[1],
                RIGHT_REVERSED ? -raw[2] : raw[2]};
        double dtMs = readTimer.milliseconds();
        readTimer.reset();
        for (int i = 0; i < 3; i++) {
            if (!firstRead && dtMs > 0) {
                rpm[i] = (now[i] - ticks[i]) / TICKS_PER_REV / (dtMs / 60000.0);
            }
            // Before the first homing: the lowest position seen is 0. After: only a homing click sets 0
            if (firstRead || (!homed && now[i] < restTicks[i])) restTicks[i] = now[i];
            ticks[i] = now[i];
        }
        firstRead = false;
        armDeg = (motorDeg(0) + motorDeg(2)) / 2;
        armRpm = (rpm[0] + rpm[2]) / 2;
    }

    private void setOffBehavior() {
        setBehavior(BRAKE_WHEN_OFF ? Motor.ZeroPowerBehavior.BRAKE : Motor.ZeroPowerBehavior.FLOAT);
    }

    private void setBehavior(Motor.ZeroPowerBehavior behavior) {
        if (behavior == currentBehavior) return;
        currentBehavior = behavior;
        leftMotor.setZeroPowerBehavior(behavior);
        leftMotor2.setZeroPowerBehavior(behavior);
        rightMotor.setZeroPowerBehavior(behavior);
    }

    /** Positive = towards the shot, for every motor. */
    private void drive(double left, double right) {
        leftMotor.set(LEFT_REVERSED ? -left : left);
        // leftMotor.set(0);
        // leftMotor2.set(LEFT_2_REVERSED ? -left : left);
        leftMotor2.set(0);
        // rightMotor.set(RIGHT_REVERSED ? -right : right);
        leftMotors2.set(0);
    }
}
