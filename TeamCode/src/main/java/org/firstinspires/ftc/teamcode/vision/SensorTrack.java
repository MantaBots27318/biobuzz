package org.firstinspires.ftc.teamcode.vision;

import java.util.Arrays;

/**
 * What one back distance sensor has told us, and whether to believe it. No hardware, times are given in ms so it can
 * be checked on its own. A sensor is trusted when it is configured, not lost, not frozen, and has enough fresh valid
 * readings; its value is then the middle of the last few readings (one wild reading cannot move it).
 */
public final class SensorTrack {
    /** The numbers to judge by (the settings live in ShotSafety, so they can be changed in Panels). */
    public static final class Limits {
        public int medianCount = 5;
        public int minReadings = 3;
        public long maxAgeMs = 500;
        public long frozenMs = 1000;
        public long lostMs = 1000;
        public double minIn = 1;
        public double maxIn = 78;
    }

    private static final int CAPACITY = 15;

    private final boolean configured;
    private final double[] values = new double[CAPACITY];
    private final long[] times = new long[CAPACITY];
    private final double[] scratch = new double[CAPACITY];
    private int next;
    private int size;
    private boolean lost;
    private boolean frozen;
    private double sameValue = Double.NaN;
    private long sameSinceMs;
    private long lastValidMs = -1;
    private long expectSinceMs = -1;

    public SensorTrack(boolean configured) {
        this.configured = configured;
    }

    public boolean isConfigured() {
        return configured;
    }

    /** Dropped for the rest of the OpMode: unplugged, or nothing valid while the wall should be seen. */
    public boolean isLost() {
        return lost;
    }

    public boolean isFrozen() {
        return frozen;
    }

    /** Can be asked at all. */
    public boolean isUsable() {
        return configured && !lost;
    }

    public void markLost() {
        lost = true;
    }

    /** Forgets the readings (the beam now points at another wall). Does not undo "lost". */
    public void clearReadings() {
        size = 0;
        next = 0;
        frozen = false;
        sameValue = Double.NaN;
    }

    /** A value the sensor can really report: not 0.0 (too close or touching), not "nothing within 2 m". */
    public static boolean isValid(double valueIn, Limits lim) {
        return !Double.isNaN(valueIn) && valueIn >= lim.minIn && valueIn <= lim.maxIn;
    }

    /**
     * Records one reading. movingAlongBeam: the robot is moving toward or away from that wall, so a value that never
     * changes cannot be right. Returns true when the reading was valid and kept.
     */
    public boolean addReading(double valueIn, long nowMs, Limits lim, boolean movingAlongBeam) {
        if (!isUsable() || !isValid(valueIn, lim)) return false;
        values[next] = valueIn;
        times[next] = nowMs;
        next = (next + 1) % CAPACITY;
        size = Math.min(size + 1, CAPACITY);
        lastValidMs = nowMs;
        if (valueIn != sameValue) {
            sameValue = valueIn;
            sameSinceMs = nowMs;
            frozen = false;
        } else if (!movingAlongBeam) {
            sameSinceMs = nowMs;
        } else if (nowMs - sameSinceMs >= lim.frozenMs) {
            frozen = true;
        }
        return true;
    }

    /**
     * Call every loop. expecting = the position says the beam hits a close wall squarely, so valid readings should
     * come. If none comes for lostMs, the sensor is dropped.
     */
    public void expect(boolean expecting, long nowMs, Limits lim) {
        if (!isUsable()) return;
        if (!expecting) {
            expectSinceMs = -1;
            return;
        }
        if (expectSinceMs < 0) expectSinceMs = nowMs;
        if (nowMs - Math.max(lastValidMs, expectSinceMs) >= lim.lostMs) lost = true;
    }

    private int collect(long nowMs, Limits lim) {
        int want = Math.max(1, Math.min(lim.medianCount, CAPACITY));
        int used = 0;
        for (int k = 1; k <= Math.min(want, size); k++) {
            int i = (next - k + CAPACITY) % CAPACITY;
            if (nowMs - times[i] <= lim.maxAgeMs) scratch[used++] = values[i];
        }
        return used;
    }

    /** True when the value can be used for a decision. */
    public boolean isTrusted(long nowMs, Limits lim) {
        return isUsable() && !frozen && collect(nowMs, lim) >= lim.minReadings;
    }

    /** The middle of the fresh readings among the last medianCount; NaN when there are none. */
    public double median(long nowMs, Limits lim) {
        int n = collect(nowMs, lim);
        if (n == 0) return Double.NaN;
        Arrays.sort(scratch, 0, n);
        return scratch[(n - 1) / 2];
    }
}
