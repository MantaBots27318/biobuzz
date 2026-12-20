package org.firstinspires.ftc.teamcode.util;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.math.Pose;

import org.firstinspires.ftc.robotcore.internal.system.AppUtil;
import org.firstinspires.ftc.teamcode.vision.TagMap;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;

/**
 * The shot table (piece 21, user 2026-12-19): for each distance to our HIVE's centre, the catapult push power that
 * scores from there (RELEASE_DEG stays the same: the level benne lets the balls go by themselves once fast enough, so
 * the speed is the knob, user 2026-12-19). Filled in on the robot with "Shot Table Tuner" and saved in
 * /sdcard/FIRST/biobuzz/shottable.csv, so it survives restarts and reinstalls; A. TeleOp reads it.
 *
 * Each row keeps the battery voltage it was found at. A shot asks for the same motor voltage: power x row volts /
 * volts now (at most 1), so a row found on a full battery still throws the same on a tired one, as far as 1 allows.
 * Between two rows it is on the straight line between them; beyond the first or last row it is that row's.
 */
@Configurable
public class ShotTable {
    // Saving a row this close to an existing one replaces it
    public static double SAME_ROW_IN = 3;

    public static final String FILE_NAME = "shottable.csv";
    public static final String PREVIOUS_FILE_NAME = "shottable-previous.csv";
    private static final String HEADER = "distance_in,power,battery_v";

    /** One row: from this distance, this power scored, with the battery at batteryV. */
    public static class Row {
        public final double distanceIn;
        public final double power;
        public final double batteryV;

        public Row(double distanceIn, double power, double batteryV) {
            this.distanceIn = distanceIn;
            this.power = power;
            this.batteryV = batteryV;
        }

        /** The motor voltage this row asks for (power x battery volts). */
        double motorVolts() {
            return power * batteryV;
        }
    }

    private final List<Row> rows = new ArrayList<>();
    private String status = "not loaded";

    /** Distance in inches from a field position to our HIVE's centre (blue values turned for red). */
    public static double distanceToHive(double x, double y, Alliance alliance) {
        Pose hive = alliance.poses().of(TagMap.PIVOT_X_IN, TagMap.PIVOT_Y_IN, 0);
        return Math.hypot(hive.x() - x, hive.y() - y);
    }

    /** Reads the file on the robot. No file = an empty table. */
    public void load() {
        rows.clear();
        File file = file(FILE_NAME);
        if (!file.exists()) {
            status = "empty (no " + FILE_NAME + " yet)";
            return;
        }
        try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
            String line;
            int bad = 0;
            String first = reader.readLine();
            if (first == null || !first.startsWith(HEADER)) {
                status = "NOT USED: " + FILE_NAME + " has another format (first line must be " + HEADER + ")";
                return;
            }
            while ((line = reader.readLine()) != null) {
                String[] parts = line.trim().split(",");
                if (parts.length < 2) continue;
                try {
                    double d = Double.parseDouble(parts[0]);
                    double p = Double.parseDouble(parts[1]);
                    double v = Double.parseDouble(parts[2]);
                    if (p <= 0 || p > 1 || v < 8 || v > 15) {
                        bad++;
                        continue;
                    }
                    rows.add(new Row(d, p, v));
                } catch (NumberFormatException | ArrayIndexOutOfBoundsException e) {
                    // A line typed wrong by hand
                    bad++;
                }
            }
            sort();
            status = rows.size() + " rows" + (bad > 0 ? " (" + bad + " bad lines skipped)" : "");
        } catch (IOException | RuntimeException e) {
            rows.clear();
            status = "COULD NOT READ (" + e.getMessage() + ")";
        }
    }

    /** Writes the table to the file; the version before is kept as shottable-previous.csv. */
    public void save() {
        try {
            File dir = file(FILE_NAME).getParentFile();
            //noinspection ResultOfMethodCallIgnored
            dir.mkdirs();
            File current = file(FILE_NAME);
            File previous = file(PREVIOUS_FILE_NAME);
            if (current.exists()) {
                //noinspection ResultOfMethodCallIgnored
                previous.delete();
                //noinspection ResultOfMethodCallIgnored
                current.renameTo(previous);
            }
            try (BufferedWriter writer = new BufferedWriter(new FileWriter(current))) {
                writer.write(HEADER);
                writer.newLine();
                for (Row r : rows) {
                    writer.write(String.format("%.1f,%.3f,%.2f", r.distanceIn, r.power, r.batteryV));
                    writer.newLine();
                }
            }
            status = rows.size() + " rows, saved";
        } catch (IOException | RuntimeException e) {
            status = "COULD NOT SAVE (" + e.getMessage() + ")";
        }
    }

    /** Adds a row, replacing any row within SAME_ROW_IN of this distance, then saves. */
    public void put(double distanceIn, double power, double batteryV) {
        for (int i = rows.size() - 1; i >= 0; i--) {
            if (Math.abs(rows.get(i).distanceIn - distanceIn) <= SAME_ROW_IN) rows.remove(i);
        }
        rows.add(new Row(distanceIn, power, batteryV));
        sort();
        save();
    }

    /** Removes the row nearest to this distance, then saves. False if the table is empty. */
    public boolean removeNearest(double distanceIn) {
        if (rows.isEmpty()) return false;
        int best = 0;
        for (int i = 1; i < rows.size(); i++) {
            if (Math.abs(rows.get(i).distanceIn - distanceIn) < Math.abs(rows.get(best).distanceIn - distanceIn)) {
                best = i;
            }
        }
        rows.remove(best);
        save();
        return true;
    }

    /** The power for this distance with the battery at voltsNow (at most 1), NaN if the table is empty. */
    public double powerFor(double distanceIn, double voltsNow) {
        double motorVolts = motorVoltsFor(distanceIn);
        if (Double.isNaN(motorVolts) || voltsNow <= 0) return Double.NaN;
        return Math.min(1, motorVolts / voltsNow);
    }

    /** True when the battery is too low now to give this distance's row its full push (power capped at 1). */
    public boolean batteryTooLow(double distanceIn, double voltsNow) {
        double motorVolts = motorVoltsFor(distanceIn);
        return !Double.isNaN(motorVolts) && motorVolts > voltsNow;
    }

    private double motorVoltsFor(double distanceIn) {
        if (rows.isEmpty() || Double.isNaN(distanceIn)) return Double.NaN;
        Row first = rows.get(0);
        Row last = rows.get(rows.size() - 1);
        if (distanceIn <= first.distanceIn) return first.motorVolts();
        if (distanceIn >= last.distanceIn) return last.motorVolts();
        for (int i = 1; i < rows.size(); i++) {
            Row a = rows.get(i - 1);
            Row b = rows.get(i);
            if (distanceIn <= b.distanceIn) {
                double span = b.distanceIn - a.distanceIn;
                double t = span <= 0 ? 0 : (distanceIn - a.distanceIn) / span;
                return a.motorVolts() + t * (b.motorVolts() - a.motorVolts());
            }
        }
        return last.motorVolts();
    }

    public boolean isEmpty() {
        return rows.isEmpty();
    }

    public List<Row> rows() {
        return Collections.unmodifiableList(rows);
    }

    public String status() {
        return status;
    }

    private void sort() {
        Collections.sort(rows, new Comparator<Row>() {
            @Override
            public int compare(Row a, Row b) {
                return Double.compare(a.distanceIn, b.distanceIn);
            }
        });
    }

    private static File file(String name) {
        return new File(new File(AppUtil.FIRST_FOLDER, "biobuzz"), name);
    }
}
