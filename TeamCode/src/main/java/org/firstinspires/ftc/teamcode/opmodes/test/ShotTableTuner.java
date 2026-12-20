package org.firstinspires.ftc.teamcode.opmodes.test;

import com.bylazar.configurables.annotations.Configurable;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.seattlesolvers.solverslib.command.InstantCommand;
import com.seattlesolvers.solverslib.gamepad.GamepadEx;
import com.seattlesolvers.solverslib.gamepad.GamepadKeys;

import org.firstinspires.ftc.teamcode.opmodes.teleop.MainTeleOp;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;
import org.firstinspires.ftc.teamcode.util.ShotTable;

/**
 * Fills in the shot table (piece 21, user 2026-12-19). It is A. TeleOp (same driving, aiming, wall safety and
 * shot), except that R1 always uses Shooting.POWER from Panels, to try values (RELEASE_DEG stays the same). Once a
 * power scores from where the robot is, gamepad 2 D-pad right saves "this distance -> POWER, battery volts" in
 * /sdcard/FIRST/biobuzz/shottable.csv; D-pad down deletes the row nearest to this distance. A. TeleOp then uses the
 * table, scaling each row's power to the battery of the moment.
 *
 * The distance is from the trusted position to our HIVE's centre. The "tags only" line is a cross-check from the
 * Limelight's own reading of the position: the two should agree within a few inches.
 */
@Configurable
@TeleOp(name = "Shot Table Tuner", group = "Test")
public class ShotTableTuner extends MainTeleOp {
    // A tags-only reading older than this is not shown
    public static long TAG_CHECK_MAX_AGE_MS = 300;
    public static int SHOWN_ROWS = 8;
    public static int REFUSED_RUMBLE_MS = 600;

    private String lastAction = "nothing saved yet";

    @Override
    protected void addExtraBindings(GamepadEx driver, GamepadEx operator) {
        // Gamepad 2 D-pad right: save this distance with the POWER in Panels and the battery now
        operator.getGamepadButton(GamepadKeys.Button.DPAD_RIGHT).whenPressed(new InstantCommand(() -> {
            double d = hiveDistanceIn();
            if (Double.isNaN(d)) {
                gamepad2.rumble(REFUSED_RUMBLE_MS);
                lastAction = "NOT SAVED: position not known (let a tag in view)";
                return;
            }
            double volts = robot.battery.volts();
            shotTable.put(d, Shooting.POWER, volts);
            lastAction = String.format("SAVED %.0f in -> power %.2f at %.2f V (%s)", d, Shooting.POWER, volts,
                    shotTable.status());
        }));
        // Gamepad 2 D-pad down: delete the row nearest to this distance
        operator.getGamepadButton(GamepadKeys.Button.DPAD_DOWN).whenPressed(new InstantCommand(() -> {
            double d = hiveDistanceIn();
            if (Double.isNaN(d)) {
                gamepad2.rumble(REFUSED_RUMBLE_MS);
                lastAction = "NOT DELETED: position not known (let a tag in view)";
                return;
            }
            lastAction = shotTable.removeNearest(d)
                    ? String.format("DELETED the row nearest %.0f in (%s)", d, shotTable.status())
                    : "Nothing to delete: the table is empty";
        }));
    }

    /** The tuner tries the Panels value, never the table's. */
    @Override
    protected double powerForShot() {
        return Shooting.POWER;
    }

    @Override
    protected String shotLine() {
        double d = hiveDistanceIn();
        double fromTable = shotTable.powerFor(d, robot.battery.volts());
        return String.format("R1 uses POWER %.2f (Panels)%s", Shooting.POWER, Double.isNaN(fromTable)
                ? "" : String.format("; the table gives %.2f here", fromTable));
    }

    @Override
    protected void addExtraTelemetry() {
        telemetry.addLine();
        telemetry.addLine("SHOT TABLE TUNER");
        double d = hiveDistanceIn();
        telemetry.addData("Distance to HIVE", Double.isNaN(d) ? "NOT KNOWN (drive until a tag is seen)"
                : String.format("%.1f in", d));
        telemetry.addData("Tags only (check)", tagCheckLine());
        telemetry.addData("Last", lastAction);
        telemetry.addData("Table", shotTable.status());
        int shown = 0;
        for (ShotTable.Row r : shotTable.rows()) {
            if (shown++ >= SHOWN_ROWS) {
                telemetry.addLine("  ...");
                break;
            }
            telemetry.addLine(String.format("  %.0f in -> power %.2f at %.2f V", r.distanceIn, r.power, r.batteryV));
        }
        telemetry.addLine("Gamepad 2: R1 shoot   D-pad right SAVE this distance + POWER   D-pad down DELETE nearest");
    }

    private String tagCheckLine() {
        long age = robot.vision.getAgeMs();
        double x = robot.localizer.getMeasuredX();
        double y = robot.localizer.getMeasuredY();
        if (age < 0 || age > TAG_CHECK_MAX_AGE_MS || robot.localizer.getTagsUsed() == 0 || Double.isNaN(x)
                || Double.isNaN(y)) {
            return "no tag in view";
        }
        return String.format("%.1f in (%d tags)", ShotTable.distanceToHive(x, y, alliance),
                robot.localizer.getTagsUsed());
    }
}
