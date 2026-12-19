package org.firstinspires.ftc.teamcode.opmodes.test;

import com.bylazar.configurables.annotations.Configurable;
import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.CommandScheduler;
import com.seattlesolvers.solverslib.command.InstantCommand;
import com.seattlesolvers.solverslib.gamepad.GamepadEx;
import com.seattlesolvers.solverslib.gamepad.GamepadKeys;

import org.firstinspires.ftc.teamcode.robot.BatteryVoltage;
import org.firstinspires.ftc.teamcode.robot.BulkCache;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.util.CsvLog;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

import java.util.ArrayList;
import java.util.List;

/**
 * Bench for the catapult (Shooting): runs the subsystem on its own. Settings live in Shooting, editable in Panels.
 *
 * Gamepad 1 (PS5): Circle = shoot, Triangle = motors off, D-pad left / right = a shot with only the left / only the
 * right side, Cross = defense (arm up to Shooting.DEFENSE_DEG and held; again = back down). Here the motors hold the
 * arm where the brake leaves it (user, 2026-12-19). At INIT the arm homes: the motors press it down to the rest
 * switches, save that as 0 and hold it there. Each shot button, one press at a time: if the arm is not at rest, it
 * brings it down (glide, then homing again); once the screen says READY, the next press shoots. Run "Catapult Motor
 * Directions" first.
 *
 * Measuring by hand: the live ARM ANGLE line shows where the arm is. Move the arm slowly to where the balls leave
 * (from the slow-motion videos) and read the angle: that is Shooting.RELEASE_DEG. Same for the door stop
 * (DOOR_STOP_DEG below, only used to say how close the arm came).
 *
 * Every shot is saved on the robot, in /sdcard/FIRST/biobuzz/: catapultshots-*.csv (one line per shot, the file to
 * send) and catapultbench-*.csv (every loop, for the details).
 */
@Configurable
@TeleOp(name = "Shooting Bench", group = "Test")
public class ShootingPidTuner extends CommandOpMode {
    // Door stop angle measured by hand, in the same motor degrees as RELEASE_DEG. 0 = not measured
    public static double DOOR_STOP_DEG = 148;
    // How far past DOOR_STOP_DEG the readout goes when the arm just bounces off it (5-8 deg seen, 2026-12-19)
    public static double DOOR_STOP_MARGIN_DEG = 15;
    // The Limelight holder bar: the arm must never reach it (measured 2026-12-19)
    public static double LIMELIGHT_BAR_DEG = 243;
    // Keep recording after the motors turn off, to see where the arm goes
    public static double RECORD_AFTER_MS = 300;
    // goBILDA 435 RPM motor's top speed, to show the speeds as a share of it
    public static double MOTOR_FREE_RPM = 435;
    private static final int HISTORY_LINES = 5;

    private Shooting shooting;
    private BatteryVoltage battery;
    private BulkCache bulkCache;
    private final CsvLog loopLog = new CsvLog();
    private final CsvLog shotLog = new CsvLog();

    private final ElapsedTime sinceOff = new ElapsedTime();
    private boolean recording = false;
    private int shotNumber = 0;
    private String shotSides = "";
    private double shotVolts = 0;
    private double[] topRpm = new double[3];
    private double[] topMs = new double[3];
    private final List<String> lastShot = new ArrayList<>();
    private final List<String> history = new ArrayList<>();

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        // Bulk reads: one grouped read per hub per loop (the scheduler clears the cache after each run()). Without
        // them the rest switches cost a hub request each and the loop took 11-17 ms instead of 6-7 (2026-12-19)
        CommandScheduler.getInstance().setBulkReading(hardwareMap, LynxModule.BulkCachingMode.MANUAL);
        bulkCache = new BulkCache(hardwareMap);
        shooting = new Shooting(hardwareMap);
        battery = new BatteryVoltage(hardwareMap);
        CommandScheduler.getInstance().registerSubsystem(shooting);
        shooting.setAutoReturn(false);

        loopLog.open("catapultbench", "shot,ms,phase,power,arm_deg,arm_rpm,left1_deg,right_deg,left1_rpm,right_rpm");
        shotLog.open("catapultshots", "shot,sides,battery_v,mode,power,release_deg_setting,max_push_ms,brake_power,"
                + "brake_max_ms,shoot_time_ms,push_end_ms,push_end_by,push_end_deg,push_end_rpm,highest_deg,"
                + "door_stop_deg,left1_top_rpm,left1_top_ms,right_top_rpm,right_top_ms,held_at_deg");

        GamepadEx pad = new GamepadEx(gamepad1);
        pad.getGamepadButton(GamepadKeys.Button.CIRCLE).whenPressed(new InstantCommand(() -> {
            press(true, true, "both");
        }, shooting));
        pad.getGamepadButton(GamepadKeys.Button.TRIANGLE).whenPressed(new InstantCommand(shooting::stop, shooting));
        pad.getGamepadButton(GamepadKeys.Button.CROSS).whenPressed(new InstantCommand(shooting::toggleDefense,
                shooting));
        pad.getGamepadButton(GamepadKeys.Button.DPAD_LEFT).whenPressed(new InstantCommand(() -> {
            press(true, false, "left only");
        }, shooting));
        pad.getGamepadButton(GamepadKeys.Button.DPAD_RIGHT).whenPressed(new InstantCommand(() -> {
            press(false, true, "right only");
        }, shooting));
    }

    @Override
    public void initialize_loop() {
        // The scheduler does not run in INIT: clear the bulk cache, then the catapult homes on its rest switches and
        // holds 0 (PLAN.md 2026-12-01)
        bulkCache.clear();
        shooting.initLoop();
        telemetry.addData("Catapult", shooting.stateName());
        telemetry.addData("Rest switches", "left %s, right %s", shooting.leftSwitchPressed() ? "PRESSED" : "open",
                shooting.rightSwitchPressed() ? "PRESSED" : "open");
        telemetry.update();
    }

    @Override
    public void run() {
        super.run();
        record();

        telemetry.addData("ARM ANGLE", "%.0f deg   (left 1 %.0f, right %.0f)", shooting.armDeg(),
                shooting.motorDeg(0), shooting.motorDeg(2));
        telemetry.addData("Arm speed (rpm)", shooting.armRpm());
        telemetry.addData("State", shooting.stateName());
        telemetry.addData("Rest switches", "left %s, right %s%s", shooting.leftSwitchPressed() ? "PRESSED" : "open",
                shooting.rightSwitchPressed() ? "PRESSED" : "open",
                shooting.homed() ? "" : "   (NOT HOMED YET: angles from the lowest point seen)");
        if (shooting.readyToShoot()) {
            telemetry.addLine("READY: Circle shoots");
        } else if (!shooting.isShooting()) {
            telemetry.addLine(shooting.returnTimedOut()
                    ? "NO SWITCH CLICKED: raise HOME_POWER by 0.05, or check the switches (cable, port)"
                    : "Circle brings the arm down first");
        }
        telemetry.addData("Battery", "%.2f V", battery.volts());
        if (Shooting.angleMode()) {
            telemetry.addData("Mode", "push to %.0f deg (max %.0f ms), then brake %.2f", Shooting.RELEASE_DEG,
                    Shooting.MAX_PUSH_MS, Shooting.BRAKE_POWER);
        } else {
            telemetry.addData("Mode", "RELEASE_DEG NOT SET: old shot, %.0f ms push, no brake",
                    Shooting.SHOOT_TIME_MS);
        }
        telemetry.addData("Power", "%.2f", Shooting.POWER);
        telemetry.addData("Return", "glide down in %.0f ms (max power %.2f), then press %.2f until a switch clicks",
                Shooting.RETURN_TIME_MS, Shooting.RETURN_MAX_POWER, Shooting.HOME_POWER);
        telemetry.addLine();
        if (recording) {
            telemetry.addLine("Recording shot " + shotNumber + "...");
        } else if (lastShot.isEmpty()) {
            telemetry.addLine("No shot yet");
        } else {
            for (String line : lastShot) telemetry.addLine(line);
        }
        if (!history.isEmpty()) {
            telemetry.addLine();
            telemetry.addLine("EARLIER SHOTS (speed at push end / highest angle)");
            for (String line : history) telemetry.addLine(line);
        }
        telemetry.addLine();
        telemetry.addLine("Saved: " + shotLog.getStatus());
        telemetry.addLine("Circle: arm down / shoot   Triangle: motors off   Cross: defense up / down");
        telemetry.addLine("D-pad left: LEFT side only   D-pad right: RIGHT side only");
        telemetry.update();
    }

    @Override
    public void end() {
        loopLog.close();
        shotLog.close();
        super.end();
    }

    /** One press: brings the arm down if it is not ready, else shoots. Never both at once (user, 2026-12-19). */
    private void press(boolean left, boolean right, String sides) {
        if (shooting.isShooting() || recording) return;
        if (!shooting.readyToShoot()) {
            shooting.bringDown();
        } else if (startRecording(sides)) {
            shooting.shootSides(left, right);
        }
    }

    private boolean startRecording(String sides) {
        if (shooting.isShooting() || recording) return false;
        shotNumber++;
        shotSides = sides;
        shotVolts = battery.volts();
        topRpm = new double[3];
        topMs = new double[3];
        recording = true;
        return true;
    }

    private void record() {
        if (!recording) return;
        double ms = shooting.shotMs();
        loopLog.row(shotNumber, f0(ms), shooting.stateName(), f2(shooting.power()), f1(shooting.armDeg()),
                f0(shooting.armRpm()), f1(shooting.motorDeg(0)), f1(shooting.motorDeg(2)), f0(shooting.motorRpm(0)),
                f0(shooting.motorRpm(2)));
        for (int m = 0; m < 3; m += 2) {
            if (shooting.motorRpm(m) > topRpm[m]) {
                topRpm[m] = shooting.motorRpm(m);
                topMs[m] = ms;
            }
        }
        if (shooting.isShooting()) {
            sinceOff.reset();
        } else if (sinceOff.milliseconds() > RECORD_AFTER_MS) {
            recording = false;
            finishShot();
        }
    }

    private void finishShot() {
        String endBy = Shooting.angleMode() ? (shooting.releaseByAngle() ? "angle" : "MAX TIME") : "time";
        double highest = shooting.highestDeg();

        lastShot.clear();
        lastShot.add(String.format("SHOT %d (%s, %.2f V)", shotNumber, shotSides, shotVolts));
        lastShot.add(String.format("Push ended at %.0f ms, %.0f deg, by %s", shooting.releaseMs(),
                shooting.releaseDeg(), endBy));
        lastShot.add(String.format("SPEED AT PUSH END: %.0f rpm (%.0f%% of %.0f)", shooting.releaseRpm(),
                100 * shooting.releaseRpm() / MOTOR_FREE_RPM, MOTOR_FREE_RPM));
        lastShot.add(String.format("Arm went up to %.0f deg%s", highest, doorStopText(highest)));
        lastShot.add(String.format("Top speed: left 1 %.0f rpm at %.0f ms, right %.0f rpm at %.0f ms",
                topRpm[0], topMs[0], topRpm[2], topMs[2]));
        lastShot.add(String.format("Arm held at %.0f deg (Circle brings it down)", shooting.armDeg()));
        if ("MAX TIME".equals(endBy)) {
            lastShot.add("Never reached RELEASE_DEG: stopped by MAX_PUSH_MS");
        }

        history.add(0, String.format("#%d %s: %.0f rpm / %.0f deg (%s)", shotNumber, shotSides,
                shooting.releaseRpm(), highest, endBy));
        while (history.size() > HISTORY_LINES) history.remove(history.size() - 1);

        shotLog.row(shotNumber, shotSides, f2(shotVolts), Shooting.angleMode() ? "angle" : "time",
                f2(Shooting.POWER), f0(Shooting.RELEASE_DEG), f0(Shooting.MAX_PUSH_MS), f2(Shooting.BRAKE_POWER),
                f0(Shooting.BRAKE_MAX_MS), f0(Shooting.SHOOT_TIME_MS), f0(shooting.releaseMs()), endBy,
                f1(shooting.releaseDeg()), f0(shooting.releaseRpm()), f1(highest), f0(DOOR_STOP_DEG),
                f0(topRpm[0]), f0(topMs[0]), f0(topRpm[2]), f0(topMs[2]), f1(shooting.armDeg()));
    }

    private static String doorStopText(double highest) {
        if (LIMELIGHT_BAR_DEG > 0 && highest >= LIMELIGHT_BAR_DEG - 20) {
            return String.format(" -> DANGER: %.0f deg from the Limelight bar, stop and raise BRAKE_POWER",
                    LIMELIGHT_BAR_DEG - highest);
        }
        if (DOOR_STOP_DEG <= 0) return " (door stop not measured)";
        double gap = DOOR_STOP_DEG - highest;
        if (gap >= 0) return String.format(", stopped %.0f deg before the door stop", gap);
        // The readout goes a few deg past the door stop when the arm bounces off it (gear slack)
        if (-gap <= DOOR_STOP_MARGIN_DEG) return ", hit the door stop (normal)";
        return String.format(" -> PAST THE DOOR STOP, %.0f deg before the Limelight bar", LIMELIGHT_BAR_DEG - highest);
    }

    private static String f0(double v) {
        return String.format("%.0f", v);
    }

    private static String f1(double v) {
        return String.format("%.1f", v);
    }

    private static String f2(double v) {
        return String.format("%.2f", v);
    }
}
