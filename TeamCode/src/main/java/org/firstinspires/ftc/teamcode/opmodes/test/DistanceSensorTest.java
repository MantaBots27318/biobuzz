package org.firstinspires.ftc.teamcode.opmodes.test;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.gamepad.GamepadEx;
import com.seattlesolvers.solverslib.gamepad.GamepadKeys;

import org.firstinspires.ftc.teamcode.robot.HardwareNames;
import org.firstinspires.ftc.teamcode.subsystems.BackDistance;
import org.firstinspires.ftc.teamcode.util.CsvLog;
import org.firstinspires.ftc.teamcode.util.LoopTimer;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * Tries the two back REV 2m Distance Sensors against the field walls. Nothing moves; push the robot by hand.
 * Builds only the two sensors, so it runs on any robot with "distanceLeft" and "distanceRight" in its configuration.
 *
 * Gamepad 1: Cross = reset the numbers, Square = next test number (written in the log, so each setup can be told
 * apart afterwards: write down what each number was, e.g. "3 = clear wall, 10 in., 30 deg").
 * Triangle = next "read every" setting (every loop, 40, 50, 70, 100 ms): to find how often the sensors can be asked
 * without slowing the loop (a read waits up to about 30 ms for a fresh measurement).
 * Every reading goes to /sdcard/FIRST/biobuzz/distance-*.csv (adb pull /sdcard/FIRST/biobuzz).
 */
@TeleOp(name = "Distance Sensor Test", group = "Test")
public class DistanceSensorTest extends CommandOpMode {
    private static final long[] PERIODS_MS = {0, 40, 50, 70, 100};

    private final Side left = new Side("Left");
    private final Side right = new Side("Right");
    private final CsvLog log = new CsvLog();
    private final LoopTimer loopTimer = new LoopTimer();
    private int testNumber = 1;
    private int periodIndex;
    private double worstLoopMs;

    /** One sensor and its numbers since the last reset (only readings where something was seen). */
    private static final class Side {
        final String label;
        BackDistance sensor;
        int seen, notSeen;
        double min, max, mean, sumSquares, worstReadMs;

        Side(String label) {
            this.label = label;
        }

        void reset() {
            seen = 0;
            notSeen = 0;
            min = Double.MAX_VALUE;
            max = -Double.MAX_VALUE;
            mean = 0;
            sumSquares = 0;
            worstReadMs = 0;
        }

        // Running average and spread without keeping every reading (Welford's method)
        void add() {
            if (!sensor.readThisLoop()) return;
            worstReadMs = Math.max(worstReadMs, sensor.readMs());
            if (!sensor.hasReading()) {
                notSeen++;
                return;
            }
            double d = sensor.distanceIn();
            seen++;
            min = Math.min(min, d);
            max = Math.max(max, d);
            double delta = d - mean;
            mean += delta / seen;
            sumSquares += delta * (d - mean);
        }

        /** Standard deviation: about two thirds of the readings are within this of the average. */
        double spread() {
            return seen > 1 ? Math.sqrt(sumSquares / (seen - 1)) : 0;
        }
    }

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        left.sensor = create(HardwareNames.DISTANCE_LEFT);
        right.sensor = create(HardwareNames.DISTANCE_RIGHT);
        BackDistance.READ_PERIOD_MS = PERIODS_MS[periodIndex];
        resetNumbers();

        GamepadEx driver = new GamepadEx(gamepad1);
        driver.getGamepadButton(GamepadKeys.Button.CROSS).whenPressed(this::resetNumbers);
        driver.getGamepadButton(GamepadKeys.Button.SQUARE).whenPressed(() -> {
            testNumber++;
            resetNumbers();
        });
        driver.getGamepadButton(GamepadKeys.Button.TRIANGLE).whenPressed(() -> {
            periodIndex = (periodIndex + 1) % PERIODS_MS.length;
            BackDistance.READ_PERIOD_MS = PERIODS_MS[periodIndex];
            resetNumbers();
        });
        telemetry.addLine("Press START. Cross = reset the numbers, Square = next test, Triangle = read every...");
        telemetry.update();
    }

    @Override
    public void preRun() {
        log.open("distance", "t_ms,test,read_period_ms,side,distance_in,seen,read_ms,loop_ms");
    }

    @Override
    public void run() {
        super.run();
        loopTimer.tick();
        worstLoopMs = Math.max(worstLoopMs, loopTimer.ms());

        for (Side side : new Side[]{left, right}) {
            if (side.sensor == null) continue;
            side.add();
            if (side.sensor.readThisLoop()) {
                log.row(System.currentTimeMillis(), testNumber, BackDistance.READ_PERIOD_MS, side.label,
                        String.format("%.2f", side.sensor.distanceIn()), side.sensor.hasReading() ? 1 : 0,
                        String.format("%.1f", side.sensor.readMs()), String.format("%.1f", loopTimer.ms()));
            }
        }

        telemetry.addData("Test number", testNumber);
        telemetry.addData("Read every", BackDistance.READ_PERIOD_MS == 0 ? "loop" : BackDistance.READ_PERIOD_MS + " ms");
        telemetry.addData("Loop", "%.1f ms (worst %.1f)", loopTimer.ms(), worstLoopMs);
        for (Side side : new Side[]{left, right}) {
            BackDistance s = side.sensor;
            if (s == null) {
                telemetry.addData(side.label, "not in the configuration");
                continue;
            }
            telemetry.addData(side.label + " now", s.hasReading() ? String.format("%.1f in", s.distanceIn())
                    : "nothing seen");
            if (side.seen > 0) {
                telemetry.addData(side.label + " low / high", "%.1f / %.1f in (jump %.1f in)", side.min, side.max,
                        side.max - side.min);
                telemetry.addData(side.label + " average", "%.1f in, spread %.2f in", side.mean, side.spread());
            }
            telemetry.addData(side.label + " readings", "%d seen, %d nothing seen", side.seen, side.notSeen);
            telemetry.addData(side.label + " read time", "%.1f ms (worst %.1f)", s.readMs(), side.worstReadMs);
        }
        telemetry.addData("Log", log.getStatus());
        telemetry.update();
    }

    @Override
    public void end() {
        log.close();
    }

    /** A sensor missing from the configuration is skipped (the right one is out of the config since 2026-11-29). */
    private BackDistance create(String name) {
        try {
            return new BackDistance(hardwareMap, name);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private void resetNumbers() {
        left.reset();
        right.reset();
        worstLoopMs = 0;
    }
}
