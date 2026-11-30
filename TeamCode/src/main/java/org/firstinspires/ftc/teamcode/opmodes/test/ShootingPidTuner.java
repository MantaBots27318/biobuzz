package org.firstinspires.ftc.teamcode.opmodes.test;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.CommandScheduler;
import com.seattlesolvers.solverslib.command.InstantCommand;
import com.seattlesolvers.solverslib.gamepad.GamepadEx;
import com.seattlesolvers.solverslib.gamepad.GamepadKeys;

import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * Tuning bench for the catapult (Shooting): runs the subsystem on its own and shows everything
 * needed to tune it. Change the values live in Panels (Shooting: KP, KD, HOLD_FEEDFORWARD...),
 * and graph position / target / power there.
 *
 * Gamepad 1 (PS5): Cross = home (go down to the rest switches), Circle = shoot (then soft return),
 * Square = return to rest, Triangle = motors off (emergency stop).
 *
 * Tuning order: see the steps in the README / the chat. Always start with a low RETURN_MAX_POWER,
 * and check the encoder sign first (push the catapult by hand towards the shot: position must go up).
 */
@TeleOp(name = "Shooting PID Tuner", group = "Test")
public class ShootingPidTuner extends CommandOpMode {
    private Shooting shooting;

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        shooting = new Shooting(hardwareMap);
        CommandScheduler.getInstance().registerSubsystem(shooting);

        GamepadEx pad = new GamepadEx(gamepad1);
        pad.getGamepadButton(GamepadKeys.Button.CROSS).whenPressed(new InstantCommand(shooting::home, shooting));
        pad.getGamepadButton(GamepadKeys.Button.CIRCLE).whenPressed(new InstantCommand(shooting::shoot, shooting));
        pad.getGamepadButton(GamepadKeys.Button.SQUARE).whenPressed(new InstantCommand(shooting::returnToRest, shooting));
        pad.getGamepadButton(GamepadKeys.Button.TRIANGLE).whenPressed(new InstantCommand(shooting::stop, shooting));
    }

    @Override
    public void run() {
        super.run();

        telemetry.addData("State", shooting.stateName());
        telemetry.addData("Homed", shooting.isHomed());
        telemetry.addData("Switches", shooting.switchesName());
        telemetry.addData("Presses seen", "left %d, right %d", shooting.leftPressCount(), shooting.rightPressCount());
        telemetry.addData("Loop", "%.0f Hz", shooting.loopHz());
        telemetry.addData("Position (ticks)", "%.0f", shooting.position());
        telemetry.addData("Target (ticks)", "%.0f", shooting.target());
        telemetry.addData("Error (ticks)", "%.0f", shooting.target() - shooting.position());
        telemetry.addData("Velocity (ticks/s)", "%.0f", shooting.velocity());
        telemetry.addData("Power", "%.2f", shooting.power());
        telemetry.addLine();
        telemetry.addLine("Cross: home   Circle: shoot   Square: return to rest   Triangle: motors off");
        telemetry.update();
    }
}
