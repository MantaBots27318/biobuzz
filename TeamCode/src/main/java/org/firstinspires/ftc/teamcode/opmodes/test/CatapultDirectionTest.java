package org.firstinspires.ftc.teamcode.opmodes.test;

import com.bylazar.configurables.annotations.Configurable;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.CommandScheduler;

import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * Which way does each catapult motor turn? Runs one motor at a time, at low power, only while a button is held.
 *
 * Gamepad 1: Square = left motor 1, Cross = left motor 2, Circle = right motor. Hold L1 too to run it backwards.
 * R1 = all three together with the _REVERSED settings of Shooting (only once the three are checked).
 *
 * For each motor, watch the catapult: with positive power (no L1) it should go towards the shot. If it goes down,
 * that motor's _REVERSED setting in Shooting (editable in Panels) must be true; if it goes up, false.
 *
 * The two left motors share a chain, so driving one turns the other: its encoder must count the same sign as the
 * driven one if both need the same setting, the opposite sign if they need different settings.
 */
@Configurable
@TeleOp(name = "Catapult Motor Directions", group = "Test")
public class CatapultDirectionTest extends CommandOpMode {
    public static double TEST_POWER = 0.2;

    private Shooting shooting;
    private int[] start;
    private String lastRun = "";

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        shooting = new Shooting(hardwareMap);
        CommandScheduler.getInstance().registerSubsystem(shooting);
        start = shooting.rawTicks();
    }

    @Override
    public void run() {
        super.run();

        double power = gamepad1.left_bumper ? -TEST_POWER : TEST_POWER;
        String running = "";
        // Only one button counts at a time, so the two chained motors are never powered against each other
        if (gamepad1.right_bumper) {
            running = "ALL THREE";
        } else if (gamepad1.square) {
            running = "LEFT 1";
        } else if (gamepad1.cross) {
            running = "LEFT 2";
        } else if (gamepad1.circle) {
            running = "RIGHT";
        }

        // Count ticks from the start of each press; they stay on screen after the release
        if (!running.isEmpty() && !running.equals(lastRun)) start = shooting.rawTicks();
        if (!running.isEmpty()) lastRun = running;

        if (running.equals("ALL THREE")) {
            shooting.testRaw(signed(power, Shooting.LEFT_REVERSED), signed(power, Shooting.LEFT_2_REVERSED),
                    signed(power, Shooting.RIGHT_REVERSED));
        } else {
            shooting.testRaw(running.equals("LEFT 1") ? power : 0, running.equals("LEFT 2") ? power : 0,
                    running.equals("RIGHT") ? power : 0);
        }

        int[] now = shooting.rawTicks();
        telemetry.addData("Running", running.isEmpty() ? "nothing" : running + " at " + power);
        telemetry.addData("Ticks since last press of", lastRun.isEmpty() ? "-" : lastRun);
        telemetry.addData("  left 1", now[0] - start[0]);
        telemetry.addData("  left 2", now[1] - start[1]);
        telemetry.addData("  right", now[2] - start[2]);
        telemetry.addData("Reversed settings", "left1 %b, left2 %b, right %b",
                Shooting.LEFT_REVERSED, Shooting.LEFT_2_REVERSED, Shooting.RIGHT_REVERSED);
        telemetry.addLine();
        telemetry.addLine("Hold Square: left 1   Cross: left 2   Circle: right   (+L1: backwards)");
        telemetry.addLine("Hold R1: all three, only after checking each one");
        telemetry.update();
    }

    private static double signed(double power, boolean reversed) {
        return reversed ? -power : power;
    }
}
