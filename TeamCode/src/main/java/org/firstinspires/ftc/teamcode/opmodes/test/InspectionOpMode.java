package org.firstinspires.ftc.teamcode.opmodes.test;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.command.CommandScheduler;

import org.firstinspires.ftc.teamcode.robot.BulkCache;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * For robot inspection (user, 2026-12-05): arms the catapult at INIT and does nothing else. No driving, no buttons,
 * no camera.
 */
@TeleOp(name = "Inspection", group = "Test")
public class InspectionOpMode extends CommandOpMode {
    private Shooting shooting;
    private BulkCache bulkCache;

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        CommandScheduler.getInstance().setBulkReading(hardwareMap, LynxModule.BulkCachingMode.MANUAL);
        bulkCache = new BulkCache(hardwareMap);
        shooting = new Shooting(hardwareMap);
        shooting.arm();
    }

    @Override
    public void initialize_loop() {
        // The scheduler does not run in INIT: clear the bulk cache and run the catapult by hand
        bulkCache.clear();
        shooting.periodic();
        telemetry.addData("Catapult", catapultLine());
        telemetry.update();
    }

    @Override
    public void run() {
        super.run();
        telemetry.addData("Catapult", catapultLine());
        telemetry.update();
    }

    private String catapultLine() {
        if (shooting.isArming()) return "arming (driving down)";
        if (shooting.isArmed()) return shooting.armedByTimeout() ? "ARMED (by timeout: switch not seen)" : "ARMED";
        return "not armed (" + shooting.stateName() + ")";
    }
}
