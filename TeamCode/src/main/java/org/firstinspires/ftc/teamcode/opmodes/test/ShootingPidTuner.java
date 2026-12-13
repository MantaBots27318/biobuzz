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
 * Bench for the catapult (Shooting): runs the subsystem on its own. Change POWER and SHOOT_TIME_MS live in Panels.
 *
 * Gamepad 1 (PS5): Circle = shoot, Triangle = motors off, D-pad left / right = a shot with only the left / only the
 * right side. Put the catapult back down by hand before each shot. Run "Catapult Motor Directions" first.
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
        pad.getGamepadButton(GamepadKeys.Button.CIRCLE).whenPressed(new InstantCommand(shooting::shoot, shooting));
        pad.getGamepadButton(GamepadKeys.Button.TRIANGLE).whenPressed(new InstantCommand(shooting::stop, shooting));
        pad.getGamepadButton(GamepadKeys.Button.DPAD_LEFT)
                .whenPressed(new InstantCommand(() -> shooting.shootOneSide(true), shooting));
        pad.getGamepadButton(GamepadKeys.Button.DPAD_RIGHT)
                .whenPressed(new InstantCommand(() -> shooting.shootOneSide(false), shooting));
    }

    @Override
    public void run() {
        super.run();

        telemetry.addData("State", shooting.stateName());
        telemetry.addData("Power", "%.2f", shooting.power());
        telemetry.addLine();
        telemetry.addLine("Circle: shoot   Triangle: motors off   (put the catapult down by hand first)");
        telemetry.addLine("D-pad left: LEFT side only   D-pad right: RIGHT side only");
        telemetry.update();
    }
}
