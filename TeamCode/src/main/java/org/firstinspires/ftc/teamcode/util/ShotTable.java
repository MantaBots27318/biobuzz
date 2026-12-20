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
 * The shot table (piece 21, user 2026-12-19): for each distance to our HIVE's centre, the catapult release angle that
 * scores from there. Filled in on the robot with "Shot Table Tuner" and saved in /sdcard/FIRST/biobuzz/shottable.csv,
 * so it survives restarts and reinstalls; A. TeleOp reads it. Between two rows the angle is on the straight line
 * between them; beyond the first or last row it is that row's angle.
 */
@Configurable
public class ShotTable {
    // Saving a row this close to an existing one replaces it
    public static double SAME_ROW_IN = 3;

    public static final String FILE_NAME = "shottable.csv";
    public static final String PREVIOUS_FILE_NAME = "shottable-previous.csv";
    private static final String HEADER = "distance_in,release_deg,battery_v";

    /** One row: from this distance, this release angle scores. The battery is only a note of the conditions. */
    public static class Row {
        public final double distanceIn;
        public final double releaseDeg;
        public final double batteryV;

        public Row(double distanceIn, double releaseDeg, double batteryV) {
            this.distanceIn = distanceIn;
            this.releaseDeg = releaseDeg;
            this.batteryV = batteryV;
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
            while ((line = reader.readLine()) != null) {
                String[] parts = line.trim().split(",");
                if (parts.length < 2) continue;
                try {
                    double d = Double.parseDouble(parts[0]);
                    double deg = Double.parseDouble(parts[1]);
                    double v = parts.length > 2 ? Double.parseDouble(parts[2]) : Double.NaN;
                    rows.add(new Row(d, deg, v));
                } catch (NumberFormatException e) {
                    // The header line, or a line typed wrong by hand
                    if (!line.startsWith("distance")) bad++;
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
                    writer.write(String.format("%.1f,%.1f,%.2f", r.distanceIn, r.releaseDeg, r.batteryV));
                    writer.newLine();
                }
            }
            status = rows.size() + " rows, saved";
        } catch (IOException | RuntimeException e) {
            status = "COULD NOT SAVE (" + e.getMessage() + ")";
        }
    }

    /** Adds a row, replacing any row within SAME_ROW_IN of this distance, then saves. */
    public void put(double distanceIn, double releaseDeg, double batteryV) {
        for (int i = rows.size() - 1; i >= 0; i--) {
            if (Math.abs(rows.get(i).distanceIn - distanceIn) <= SAME_ROW_IN) rows.remove(i);
        }
        rows.add(new Row(distanceIn, releaseDeg, batteryV));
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

    /** The release angle for this distance, NaN if the table is empty. */
    public double releaseFor(double distanceIn) {
        if (rows.isEmpty() || Double.isNaN(distanceIn)) return Double.NaN;
        Row first = rows.get(0);
        Row last = rows.get(rows.size() - 1);
        if (distanceIn <= first.distanceIn) return first.releaseDeg;
        if (distanceIn >= last.distanceIn) return last.releaseDeg;
        for (int i = 1; i < rows.size(); i++) {
            Row a = rows.get(i - 1);
            Row b = rows.get(i);
            if (distanceIn <= b.distanceIn) {
                double span = b.distanceIn - a.distanceIn;
                double t = span <= 0 ? 0 : (distanceIn - a.distanceIn) / span;
                return a.releaseDeg + t * (b.releaseDeg - a.releaseDeg);
            }
        }
        return last.releaseDeg;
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
