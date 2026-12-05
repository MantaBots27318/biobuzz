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
 * Bench for the catapult (Shooting): runs the subsystem on its own and shows its state, switches and
 * motor readings. Change POWER, SHOOT_TIME_MS and ARM_POWER live in Panels.
 *
 * Gamepad 1 (PS5): Cross = arm (drives down to the rest switches, then motors off), Circle = shoot
 * (only when armed), Triangle = motors off (emergency stop), D-pad left / right = a shot with only the left / only
 * the right motor, armed or not (to check each motor turns the catapult the right way).
 *
 * Check the encoder sign first (push the catapult by hand towards the shot: position must go up).
 */
@TeleOp(name = "Shooting Bench", group = "Test")
public class ShootingPidTuner extends CommandOpMode {
    private Shooting shooting;

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        shooting = new Shooting(hardwareMap);
        CommandScheduler.getInstance().registerSubsystem(shooting);

        GamepadEx pad = new GamepadEx(gamepad1);
        pad.getGamepadButton(GamepadKeys.Button.CROSS).whenPressed(new InstantCommand(shooting::arm, shooting));
        pad.getGamepadButton(GamepadKeys.Button.CIRCLE).whenPressed(new InstantCommand(shooting::shoot, shooting));
        pad.getGamepadButton(GamepadKeys.Button.TRIANGLE).whenPressed(new InstantCommand(shooting::stop, shooting));
        pad.getGamepadButton(GamepadKeys.Button.DPAD_LEFT)
                .whenPressed(new InstantCommand(() -> shooting.shootOneMotor(true), shooting));
        pad.getGamepadButton(GamepadKeys.Button.DPAD_RIGHT)
                .whenPressed(new InstantCommand(() -> shooting.shootOneMotor(false), shooting));
    }

    @Override
    public void run() {
        super.run();

        telemetry.addData("State", shooting.stateName());
        telemetry.addData("Armed", shooting.isArmed());
        telemetry.addData("Switches", shooting.switchesName());
        telemetry.addData("Presses seen", "left %d, right %d", shooting.leftPressCount(), shooting.rightPressCount());
        telemetry.addData("Loop", "%.0f Hz", shooting.loopHz());
        telemetry.addData("Position (ticks)", "%.0f", shooting.position());
        telemetry.addData("Velocity (ticks/s)", "%.0f", shooting.velocity());
        telemetry.addData("Power", "%.2f", shooting.power());
        telemetry.addLine();
        telemetry.addLine("Cross: arm   Circle: shoot   Triangle: motors off");
        telemetry.addLine("D-pad left: shot with the LEFT motor only   D-pad right: RIGHT motor only");
        telemetry.update();
    }
}
