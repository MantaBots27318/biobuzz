package org.firstinspires.ftc.teamcode.subsystems;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.math.Pose;
import com.pedropathing.math.Velocity;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.SubsystemBase;

import org.firstinspires.ftc.teamcode.vision.SensorTrack;
import org.firstinspires.ftc.teamcode.vision.WallSafetyLogic;

/**
 * Tells whether it is safe to shoot: the catapult swings out behind the robot and would break on a wall. Both back
 * corners are checked against the four walls, now and where the robot will be in LOOK_AHEAD_S seconds. Two back
 * distance sensors (optional) give a second opinion, and the most careful source wins. It only answers: the OpMode
 * decides what to do (refuse the shot, rumble, bypass). Uses the Drivetrain pose, so it is only as good as the
 * position; with the camera unplugged the Pinpoint alone feeds it.
 *
 * The sensors are asked only when the position (or, if unknown, the heading) says the back faces a wall within
 * SENSOR_ANGLE_MAX_DEG of square; one sensor per loop at most, taking turns, each at most every SENSOR_PERIOD_MS.
 * Any sensor problem drops that sensor; nothing here throws.
 */
@Configurable
public class ShotSafety extends SubsystemBase {
    /** 6 in. catapult reach + 4 in. gap, from the robot's back edge. */
    public static double MIN_BACK_GAP_IN = 10;
    public static double LOOK_AHEAD_S = 0.3;
    /**
     * New robot (2026-11-28): the tracked point is the centre of the parallel plates (15.5 x 16.25 in.) and nothing
     * sticks out behind them, so the back edge is half the length and the corners half the width to each side.
     */
    public static double BACK_EDGE_BEHIND_TRACKED_IN = 7.75;
    public static double HALF_WIDTH_IN = 8.125;
    /** True: with no known position (no Auto before, no tag seen yet) shooting is refused. False: it is allowed. */
    public static boolean BLOCK_WHEN_POSITION_UNKNOWN = true;

    // Back distance sensors, mounted symmetrically: measured on the new robot 2026-11-28 (user), 7.125 in. to each
    // side of the centre and 7 in. behind it, so 0.75 in. ahead of the back of the plates (7.75 behind the centre)
    /** How far each sensor is from the middle, sideways (left one +, right one -). */
    public static double SENSOR_SIDE_IN = 7.125;
    /** How far the lens is ahead of the robot's back edge (0 = at the edge). */
    public static double SENSOR_FORWARD_OF_BACK_IN = 0.75;
    /** A reading only counts within this angle of square to the wall. */
    public static double SENSOR_ANGLE_MAX_DEG = 20;
    /** Sensors are only asked when the wall behind is expected within this distance. */
    public static double SENSOR_ACTIVE_RANGE_IN = 40;
    /** Each sensor is asked at most this often (a read costs about 6 ms, and waits up to 22 ms if asked sooner). */
    public static long SENSOR_PERIOD_MS = 40;
    public static int SENSOR_MEDIAN_COUNT = 5;
    /** Fewest fresh readings before a sensor is trusted. */
    public static int SENSOR_MIN_READINGS = 3;
    public static long SENSOR_MAX_AGE_MS = 500;
    /** 0.0 comes back when too close or touching. */
    public static double SENSOR_MIN_VALID_IN = 1;
    /** 322.4 comes back for "nothing within 2 m"; the sensor is rated to 78 in. */
    public static double SENSOR_MAX_VALID_IN = 78;
    public static long SENSOR_FROZEN_MS = 1000;
    public static long SENSOR_LOST_MS = 1000;
    /**
     * One read slower than this drops the sensor at once: a healthy read takes about 6 ms, a sensor the hub cannot
     * talk to takes about 240 ms per read (2026-11-29), which would make the loop stutter until SENSOR_LOST_MS.
     */
    public static double SENSOR_SLOW_READ_MS = 50;
    /** Moving toward or away from the wall faster than this (in/s) means a reading that never changes is stuck. */
    public static double SENSOR_MOVING_IN_S = 3;
    /** Sensor and position gaps more than this apart are shown as a disagreement (never changes the decision). */
    public static double SENSOR_AGREE_IN = 3;

    public enum Status { OK, TOO_CLOSE, POSITION_UNKNOWN }

    private static final String[] SIDE_NAMES = {"left", "right"};

    private final Drivetrain drivetrain;
    private final TagLocalizer localizer;
    private final ElapsedTime clock = new ElapsedTime();
    private final SensorTrack.Limits limits = new SensorTrack.Limits();
    private final Side[] sides;
    private final boolean[] eligible = new boolean[2];
    private int lastPicked = -1;
    private double lastReadMs;
    private double worstReadMs;

    private Status status = Status.POSITION_UNKNOWN;
    private double gapIn = Double.NaN;
    private String wall = WallSafetyLogic.UNKNOWN_WALL;
    private String source = "";

    /** One sensor: the device (null when not configured), what we believe about it and what the pose says. */
    private static final class Side {
        final BackDistance device;
        final SensorTrack track;
        final double sign;
        WallSafetyLogic.Beam beam;
        boolean square;
        boolean wanted;
        boolean trusted;
        double median = Double.NaN;
        double gap = Double.NaN;
        String gapWall = WallSafetyLogic.UNKNOWN_WALL;
        String disagreement = "";
        long lastReadAtMs = -1000000;

        Side(BackDistance device, double sign) {
            this.device = device;
            this.track = new SensorTrack(device != null);
            this.sign = sign;
        }
    }

    /** The sensors may be null (not in the configuration): the safety then works from the position alone. */
    public ShotSafety(Drivetrain drivetrain, TagLocalizer localizer, BackDistance left, BackDistance right) {
        this.drivetrain = drivetrain;
        this.localizer = localizer;
        this.sides = new Side[]{new Side(left, 1), new Side(right, -1)};
    }

    @Override
    public void periodic() {
        long now = (long) clock.milliseconds();
        fillLimits();
        Pose pose = drivetrain.pose();
        Velocity velocity = drivetrain.velocity();
        double vx = velocity == null ? 0 : velocity.vx;
        double vy = velocity == null ? 0 : velocity.vy;
        double omega = velocity == null ? 0 : velocity.omega;
        WallSafetyLogic.Gap gap = pose == null ? new WallSafetyLogic.Gap(Double.NaN, WallSafetyLogic.UNKNOWN_WALL)
                : WallSafetyLogic.worstGap(pose.x(), pose.y(), pose.heading(), vx, vy, omega,
                LOOK_AHEAD_S, BACK_EDGE_BEHIND_TRACKED_IN, HALF_WIDTH_IN);
        boolean known = localizer.isPoseTrusted() && !Double.isNaN(gap.inches);

        updateSensors(pose, known, vx, vy, now);
        combine(gap, known);
    }

    private void fillLimits() {
        limits.medianCount = SENSOR_MEDIAN_COUNT;
        limits.minReadings = SENSOR_MIN_READINGS;
        limits.maxAgeMs = SENSOR_MAX_AGE_MS;
        limits.frozenMs = SENSOR_FROZEN_MS;
        limits.lostMs = SENSOR_LOST_MS;
        limits.minIn = SENSOR_MIN_VALID_IN;
        limits.maxIn = SENSOR_MAX_VALID_IN;
    }

    /** Decides which sensors are wanted, reads at most one, and works out each trusted sensor's gap. */
    private void updateSensors(Pose pose, boolean known, double vx, double vy, long now) {
        boolean poseUsable = pose != null && !Double.isNaN(pose.x()) && !Double.isNaN(pose.y())
                && !Double.isNaN(pose.heading());
        for (int i = 0; i < 2; i++) {
            Side s = sides[i];
            WallSafetyLogic.Beam old = s.beam;
            s.beam = null;
            s.square = false;
            s.wanted = false;
            if (poseUsable) {
                s.beam = known
                        ? WallSafetyLogic.beam(pose.x(), pose.y(), pose.heading(), BACK_EDGE_BEHIND_TRACKED_IN,
                        SENSOR_FORWARD_OF_BACK_IN, s.sign * SENSOR_SIDE_IN)
                        : WallSafetyLogic.beamByHeading(pose.heading());
                s.square = s.beam.angleDeg <= SENSOR_ANGLE_MAX_DEG;
                s.wanted = s.square && (!known || s.beam.expectedIn <= SENSOR_ACTIVE_RANGE_IN);
            }
            // Readings of another wall are of no use
            if (s.beam != null && old != null && !s.beam.wall.equals(old.wall)) s.track.clearReadings();
            if (!s.wanted) {
                s.track.clearReadings();
                s.trusted = false;
            }
            s.track.expect(known && s.wanted, now, limits);
            eligible[i] = s.wanted && s.track.isUsable() && s.device != null
                    && now - s.lastReadAtMs >= SENSOR_PERIOD_MS;
        }

        int pick = WallSafetyLogic.pickNext(eligible, lastPicked);
        if (pick >= 0) {
            Side s = sides[pick];
            lastPicked = pick;
            s.lastReadAtMs = now;
            boolean ok = false;
            try {
                ok = s.device.read();
            } catch (RuntimeException e) {
                // BackDistance already catches; this is a second wall so nothing can reach the OpMode
            }
            lastReadMs = s.device.readMs();
            worstReadMs = Math.max(worstReadMs, lastReadMs);
            if (ok && lastReadMs > SENSOR_SLOW_READ_MS) ok = false;
            if (ok) {
                boolean moving = Math.abs(WallSafetyLogic.speedToward(s.beam, vx, vy)) > SENSOR_MOVING_IN_S;
                s.track.addReading(s.device.distanceIn(), now, limits, moving);
            } else {
                s.track.markLost();
            }
        }

        for (Side s : sides) {
            s.gap = Double.NaN;
            s.median = Double.NaN;
            s.disagreement = "";
            s.trusted = s.wanted && s.track.isTrusted(now, limits);
            if (!s.trusted) continue;
            s.median = s.track.median(now, limits);
            WallSafetyLogic.Gap g = WallSafetyLogic.sensorGap(s.beam, s.median, pose.heading(),
                    BACK_EDGE_BEHIND_TRACKED_IN, HALF_WIDTH_IN, SENSOR_FORWARD_OF_BACK_IN, s.sign * SENSOR_SIDE_IN,
                    vx, vy, LOOK_AHEAD_S);
            s.gap = g.inches;
            s.gapWall = g.wall;
            if (known && !Double.isNaN(s.beam.expectedIn)) {
                double diff = s.median - s.beam.expectedIn;
                if (diff < -SENSOR_AGREE_IN) s.disagreement = "OBSTACLE behind? (" + name(s) + " sensor)";
                else if (diff > SENSOR_AGREE_IN) s.disagreement = "sensor and position disagree (" + name(s) + ")";
            }
        }
    }

    private String name(Side s) {
        return s == sides[0] ? SIDE_NAMES[0] : SIDE_NAMES[1];
    }

    /** The most careful source wins. */
    private void combine(WallSafetyLogic.Gap posGap, boolean known) {
        Side l = sides[0];
        Side r = sides[1];
        if (known) {
            gapIn = posGap.inches;
            wall = posGap.wall;
            source = "";
            for (Side s : sides) {
                if (s.trusted && s.gap < gapIn) {
                    gapIn = s.gap;
                    wall = s.gapWall;
                    source = name(s) + " sensor";
                }
            }
            status = gapIn >= MIN_BACK_GAP_IN ? Status.OK : Status.TOO_CLOSE;
            return;
        }
        // Position unknown: only the sensors can say
        gapIn = Double.NaN;
        wall = WallSafetyLogic.UNKNOWN_WALL;
        source = "";
        status = Status.POSITION_UNKNOWN;
        WallSafetyLogic.UnknownVerdict verdict = WallSafetyLogic.unknownVerdict(l.gap, r.gap, MIN_BACK_GAP_IN);
        if (verdict == WallSafetyLogic.UnknownVerdict.NO_DECISION) return;
        for (Side s : sides) {
            if (s.trusted && (Double.isNaN(gapIn) || s.gap < gapIn)) {
                gapIn = s.gap;
                wall = s.gapWall;
                source = name(s) + " sensor";
            }
        }
        if (verdict == WallSafetyLogic.UnknownVerdict.TOO_CLOSE) {
            status = Status.TOO_CLOSE;
        } else {
            status = Status.OK;
            source = "both sensors";
        }
    }

    public Status status() {
        return status;
    }

    /** True when a shot is allowed (without the bypass). */
    public boolean isSafe() {
        if (status == Status.POSITION_UNKNOWN) return !BLOCK_WHEN_POSITION_UNKNOWN;
        return status == Status.OK;
    }

    /** The smallest back-corner gap, now or at the look-ahead pose; NaN when the position is not usable. */
    public double gapIn() {
        return gapIn;
    }

    /** The wall that gap is to, in field terms ("audience wall", "blue wall"...). */
    public String nearestWall() {
        return wall;
    }

    /** One line for the Driver Hub. */
    public String line() {
        String by = source.isEmpty() ? "" : ", " + source;
        switch (status) {
            case OK:
                return String.format("OK, %.1f in. (%s%s)", gapIn, wall, by);
            case TOO_CLOSE:
                return String.format("TOO CLOSE, %.1f in. (%s%s)", gapIn, wall, by);
            default:
                return "POSITION UNKNOWN";
        }
    }

    /** What each sensor says: its gap, or why it says nothing. */
    public String sensorsLine() {
        return "L " + sideText(sides[0]) + " | R " + sideText(sides[1]);
    }

    private String sideText(Side s) {
        if (!s.track.isConfigured()) return "not configured";
        if (s.track.isLost()) return "LOST";
        if (s.track.isFrozen()) return "frozen";
        if (s.beam == null) return "no pose";
        if (!s.square) return "not square";
        if (!s.wanted) return "not read";
        if (!s.trusted) return "waiting";
        return String.format("%.1f in", s.gap);
    }

    /** Problems and disagreements, one short text; empty when there are none. */
    public String sensorNotes() {
        StringBuilder out = new StringBuilder();
        for (Side s : sides) {
            String note = "";
            if (!s.track.isConfigured()) note = name(s) + " sensor not configured";
            else if (s.track.isLost()) note = name(s).toUpperCase() + " SENSOR LOST";
            else if (s.track.isFrozen()) note = name(s) + " sensor frozen (ignored)";
            else note = s.disagreement;
            if (note.isEmpty()) continue;
            if (out.length() > 0) out.append("; ");
            out.append(note);
        }
        return out.toString();
    }

    /** How long the last sensor read took, in ms (0 when none was ever asked). */
    public double sensorReadMs() {
        return lastReadMs;
    }

    public double worstSensorReadMs() {
        return worstReadMs;
    }
}
