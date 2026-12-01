package org.firstinspires.ftc.teamcode.vision;

/**
 * The maths behind the back-wall shooting safety, with no hardware so it can be checked on its own.
 * Field frame (Pedro): (0, 0) where the audience wall meets the red wall, +x toward the blue wall, +y away from the
 * audience, heading in radians counter-clockwise (0 = toward the blue wall). The field is a plain square.
 * Robot frame: +x forward, +y left, from the Pinpoint's tracked point.
 */
public final class WallSafetyLogic {
    public static final double FIELD_SIZE_IN = 144;
    public static final String UNKNOWN_WALL = "unknown";

    private WallSafetyLogic() {}

    /** A distance to a wall, in inches (negative when past it). */
    public static final class Gap {
        public final double inches;
        public final String wall;

        public Gap(double inches, String wall) {
            this.inches = inches;
            this.wall = wall;
        }

        /** The smaller of the two gaps; an unknown (NaN) one wins, so a bad reading is never hidden. */
        public Gap min(Gap other) {
            if (Double.isNaN(inches)) return this;
            if (Double.isNaN(other.inches)) return other;
            return other.inches < inches ? other : this;
        }
    }

    /** The two back corners as {x, y} in the field frame: the left one first, then the right one. */
    public static double[][] backCorners(double x, double y, double heading, double backBehindIn,
                                         double halfWidthIn) {
        double cos = Math.cos(heading);
        double sin = Math.sin(heading);
        double bx = -backBehindIn;
        double[][] corners = new double[2][];
        for (int i = 0; i < 2; i++) {
            double by = i == 0 ? halfWidthIn : -halfWidthIn;
            corners[i] = new double[]{x + bx * cos - by * sin, y + bx * sin + by * cos};
        }
        return corners;
    }

    /** The smallest distance from a point to the four walls, and which wall it is. */
    public static Gap nearestWall(double x, double y) {
        Gap best = new Gap(x, "red wall");
        best = best.min(new Gap(FIELD_SIZE_IN - x, "blue wall"));
        best = best.min(new Gap(y, "audience wall"));
        best = best.min(new Gap(FIELD_SIZE_IN - y, "far wall"));
        return best;
    }

    /** The smallest gap between either back corner and any wall for a robot at this pose. */
    public static Gap backGap(double x, double y, double heading, double backBehindIn, double halfWidthIn) {
        if (!isFinite(x, y, heading)) return new Gap(Double.NaN, UNKNOWN_WALL);
        double[][] corners = backCorners(x, y, heading, backBehindIn, halfWidthIn);
        return nearestWall(corners[0][0], corners[0][1]).min(nearestWall(corners[1][0], corners[1][1]));
    }

    /**
     * The smaller of the gap now and the gap where the robot will be in lookAheadS seconds, if it keeps its speed.
     * The velocity is in the field frame (vx, vy in in/s, omega in rad/s), as Pedro's follower gives it.
     */
    public static Gap worstGap(double x, double y, double heading, double vx, double vy, double omega,
                               double lookAheadS, double backBehindIn, double halfWidthIn) {
        Gap now = backGap(x, y, heading, backBehindIn, halfWidthIn);
        if (!isFinite(vx, vy, omega, lookAheadS)) return now;
        Gap later = backGap(x + vx * lookAheadS, y + vy * lookAheadS, heading + omega * lookAheadS,
                backBehindIn, halfWidthIn);
        return now.min(later);
    }


    private static final double EPS = 1e-9;

    /**
     * Where a back-facing sensor's beam goes: the wall it hits first, how far along the beam that is (NaN when only
     * the heading is known), the angle between the beam and that wall's square (0 = straight at it) and the wall's
     * outward normal (pointing at the wall, field frame).
     */
    public static final class Beam {
        public final String wall;
        public final double expectedIn;
        public final double angleDeg;
        public final double nx;
        public final double ny;

        Beam(String wall, double expectedIn, double angleDeg, double nx, double ny) {
            this.wall = wall;
            this.expectedIn = expectedIn;
            this.angleDeg = angleDeg;
            this.nx = nx;
            this.ny = ny;
        }
    }

    private static final String[] WALL_NAMES = {"red wall", "blue wall", "audience wall", "far wall"};
    private static final double[] WALL_NX = {-1, 1, 0, 0};
    private static final double[] WALL_NY = {0, 0, -1, 1};

    private static Beam unknownBeam() {
        return new Beam(UNKNOWN_WALL, Double.NaN, 180, 0, 0);
    }

    private static double angleBetween(double dx, double dy, int wall) {
        double dot = dx * WALL_NX[wall] + dy * WALL_NY[wall];
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot))));
    }

    /**
     * The beam of a sensor that points straight back from the robot, for a known pose. The sensor sits sideIn to the
     * left (negative = right) of the tracked point and forwardOfBackIn ahead of the back edge, which is
     * backBehindIn behind the tracked point.
     */
    public static Beam beam(double x, double y, double heading, double backBehindIn, double forwardOfBackIn,
                            double sideIn) {
        if (!isFinite(x, y, heading)) return unknownBeam();
        double cos = Math.cos(heading);
        double sin = Math.sin(heading);
        double rx = -backBehindIn + forwardOfBackIn;
        double ox = x + rx * cos - sideIn * sin;
        double oy = y + rx * sin + sideIn * cos;
        double dx = -cos;
        double dy = -sin;
        int best = -1;
        double bestT = Double.MAX_VALUE;
        for (int w = 0; w < 4; w++) {
            double along = dx * WALL_NX[w] + dy * WALL_NY[w];
            if (along <= EPS) continue;
            double wallPos = w == 0 || w == 2 ? 0 : FIELD_SIZE_IN;
            double origin = w < 2 ? ox : oy;
            double t = (w == 0 || w == 2 ? origin - wallPos : wallPos - origin) / along;
            if (t < 0) continue;
            if (t < bestT) {
                bestT = t;
                best = w;
            }
        }
        if (best < 0) return unknownBeam();
        return new Beam(WALL_NAMES[best], bestT, angleBetween(dx, dy, best), WALL_NX[best], WALL_NY[best]);
    }

    /** With the position unknown: the wall the beam points most nearly at, from the heading alone (no distance). */
    public static Beam beamByHeading(double heading) {
        if (!isFinite(heading)) return unknownBeam();
        double dx = -Math.cos(heading);
        double dy = -Math.sin(heading);
        int best = 0;
        double bestDot = -2;
        for (int w = 0; w < 4; w++) {
            double dot = dx * WALL_NX[w] + dy * WALL_NY[w];
            if (dot > bestDot) {
                bestDot = dot;
                best = w;
            }
        }
        return new Beam(WALL_NAMES[best], Double.NaN, angleBetween(dx, dy, best), WALL_NX[best], WALL_NY[best]);
    }

    /**
     * From one sensor reading (inches along the beam): the smaller of the two back corners' gaps to the wall the
     * beam points at, minus the distance the robot covers toward that wall in lookAheadS (only when it moves toward
     * it). The look-ahead ignores turning (the sensor only sees one wall).
     */
    public static Gap sensorGap(Beam beam, double readingIn, double heading, double backBehindIn,
                                double halfWidthIn, double forwardOfBackIn, double sideIn,
                                double vx, double vy, double lookAheadS) {
        if (beam == null || !isFinite(readingIn, heading) || beam.wall.equals(UNKNOWN_WALL)) {
            return new Gap(Double.NaN, UNKNOWN_WALL);
        }
        double perp = readingIn * Math.cos(Math.toRadians(beam.angleDeg));
        double cos = Math.cos(heading);
        double sin = Math.sin(heading);
        double worst = Double.MAX_VALUE;
        for (int i = 0; i < 2; i++) {
            double cy = i == 0 ? halfWidthIn : -halfWidthIn;
            // From the sensor to the corner, in the robot frame then the field frame
            double rx = -forwardOfBackIn;
            double ry = cy - sideIn;
            double fx = rx * cos - ry * sin;
            double fy = rx * sin + ry * cos;
            worst = Math.min(worst, perp - (fx * beam.nx + fy * beam.ny));
        }
        if (isFinite(vx, vy, lookAheadS)) {
            double toward = vx * beam.nx + vy * beam.ny;
            if (toward > 0) worst -= toward * lookAheadS;
        }
        return new Gap(worst, beam.wall);
    }

    /** The speed (in/s) toward the beam's wall; negative when moving away. */
    public static double speedToward(Beam beam, double vx, double vy) {
        if (beam == null || !isFinite(vx, vy)) return 0;
        return vx * beam.nx + vy * beam.ny;
    }

    /**
     * Which sensor to read this loop: the next eligible one after lastPicked, so they take turns. -1 = none, so at
     * most one read per loop and none when nothing is eligible.
     */
    public static int pickNext(boolean[] eligible, int lastPicked) {
        int n = eligible.length;
        for (int k = 1; k <= n; k++) {
            int i = (lastPicked + k + n) % n;
            if (eligible[i]) return i;
        }
        return -1;
    }

    /** What two sensors say when the position is unknown. */
    public enum UnknownVerdict { NO_DECISION, ALLOWED, TOO_CLOSE }

    /**
     * Position unknown: too close if any trusted sensor gap is under minGapIn; allowed only when both are trusted
     * (one beam cannot see the other corner) and both are at least minGapIn; otherwise no decision. NaN = not trusted.
     */
    public static UnknownVerdict unknownVerdict(double gapA, double gapB, double minGapIn) {
        boolean a = !Double.isNaN(gapA);
        boolean b = !Double.isNaN(gapB);
        if ((a && gapA < minGapIn) || (b && gapB < minGapIn)) return UnknownVerdict.TOO_CLOSE;
        return a && b ? UnknownVerdict.ALLOWED : UnknownVerdict.NO_DECISION;
    }

    private static boolean isFinite(double... values) {
        for (double v : values) {
            if (Double.isNaN(v) || Double.isInfinite(v)) return false;
        }
        return true;
    }
}
