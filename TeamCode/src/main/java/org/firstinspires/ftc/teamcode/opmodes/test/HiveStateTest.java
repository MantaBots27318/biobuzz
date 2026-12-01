package org.firstinspires.ftc.teamcode.opmodes.test;

import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.seattlesolvers.solverslib.command.CommandOpMode;

import org.firstinspires.ftc.teamcode.subsystems.Hives;
import org.firstinspires.ftc.teamcode.subsystems.Vision;
import org.firstinspires.ftc.teamcode.util.CsvLog;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * Shows, for each CELL with tags, whether it is UP, DOWN, MOVING or NOT SEEN, and the numbers behind it.
 * Set the camera's tilt and height in Panels (Hives settings). Nothing moves.
 * Creates only Vision and Hives (not the whole Robot).
 * Writes /sdcard/FIRST/biobuzz/hivestate-*.csv (adb pull /sdcard/FIRST/biobuzz): one row per new camera picture with
 * each HIVE's rule and each CELL's state and numbers (height, angle, tags), to see why a state flickers.
 */
@TeleOp(name = "Hive State Test", group = "Test")
public class HiveStateTest extends CommandOpMode {
    private Vision vision;
    private Hives hives;
    private final CsvLog log = new CsvLog();
    private long lastFrameId = -1;

    @Override
    public void initialize() {
        reset();
        telemetry = TelemetryUtil.withPanels(telemetry);
        vision = new Vision(hardwareMap);
        hives = new Hives(vision);
        // Vision first: Hives reads its latest tags
        register(vision, hives);
        telemetry.addLine("Press START to turn the Limelight on");
        telemetry.update();
    }

    @Override
    public void preRun() {
        vision.start();
        StringBuilder header = new StringBuilder("t_ms,frame,age_ms");
        for (Hives.Hive hive : Hives.Hive.values()) header.append(',').append(hive).append("_rule");
        for (Hives.Cluster c : Hives.Cluster.values()) {
            header.append(',').append(c).append("_state,").append(c).append("_info");
        }
        log.open("hivestate", header.toString());
    }

    @Override
    public void run() {
        super.run();
        writeLogRow();
        for (Hives.Hive hive : Hives.Hive.values()) {
            telemetry.addData(hive + " HIVE", "%s cell is up (last known: %s); %s",
                    hives.getSideUp(hive), hives.getLastKnownSideUp(hive), hives.getRule(hive));
        }
        for (Hives.Cluster cluster : Hives.Cluster.values()) {
            telemetry.addData(cluster.name(), "%s (last known %s) %s",
                    hives.getState(cluster), hives.getLastKnownState(cluster), hives.getInfo(cluster));
        }
        telemetry.addData("Log", log.getStatus());
        telemetry.update();
    }

    /** One row per new camera picture (the same picture twice adds nothing). */
    private void writeLogRow() {
        long frame = vision.getFrameId();
        if (frame == lastFrameId) return;
        lastFrameId = frame;
        Object[] row = new Object[3 + Hives.Hive.values().length + 2 * Hives.Cluster.values().length];
        int i = 0;
        row[i++] = System.currentTimeMillis();
        row[i++] = frame;
        row[i++] = vision.getAgeMs();
        for (Hives.Hive hive : Hives.Hive.values()) row[i++] = hives.getRule(hive);
        for (Hives.Cluster c : Hives.Cluster.values()) {
            row[i++] = hives.getState(c);
            row[i++] = hives.getInfo(c);
        }
        log.row(row);
    }

    @Override
    public void end() {
        log.close();
        vision.stop();
    }
}
