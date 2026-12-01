package org.firstinspires.ftc.teamcode.subsystems;

import com.bylazar.configurables.annotations.Configurable;
import com.qualcomm.robotcore.hardware.DistanceSensor;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.SubsystemBase;

import org.firstinspires.ftc.robotcore.external.navigation.DistanceUnit;

/**
 * One REV 2m Distance Sensor facing back (a laser time-of-flight sensor, not a colour one); the robot has one on each
 * side plate. Reads the clear field wall fine within about 20 deg of square (HQ, 2026-11-28).
 * Two ways to use it: timed (the Distance Sensor Test: periodic() reads every READ_PERIOD_MS), or on demand (Robot:
 * ShotSafety calls read() only when the back faces a wall, so it costs nothing elsewhere). A missing sensor in the
 * configuration is not an error for the match OpModes: Robot uses tryCreate() and carries on without it.
 */
@Configurable
public class BackDistance extends SubsystemBase {
    /** Above this the reading counts as "nothing seen" (the sensor is rated to 2 m = 78.7 in.). */
    public static double MAX_VALID_IN = 80;
    /**
     * Ask the sensor at most this often (0 = every loop). It measures about every 33 ms and a read waits for a fresh
     * measurement (30 ms per read when asked every loop, HQ 2026-11-28); asked less often, one should be ready.
     */
    public static long READ_PERIOD_MS = 0;

    private final DistanceSensor sensor;
    private final boolean onDemand;
    private final ElapsedTime readTimer = new ElapsedTime();
    private final ElapsedTime sinceRead = new ElapsedTime();
    private boolean readThisLoop;
    private double distanceIn = Double.NaN;
    private double readMs;

    /** Timed reads, for the test. Throws if the name is not in the configuration. @param name HardwareNames.DISTANCE_LEFT or DISTANCE_RIGHT */
    public BackDistance(HardwareMap hardwareMap, String name) {
        this(hardwareMap.get(DistanceSensor.class, name), false);
    }

    private BackDistance(DistanceSensor sensor, boolean onDemand) {
        this.sensor = sensor;
        this.onDemand = onDemand;
    }

    /** An on-demand sensor, or null when the name is not in the configuration (nothing is registered then). */
    public static BackDistance tryCreate(HardwareMap hardwareMap, String name) {
        try {
            DistanceSensor found = hardwareMap.tryGet(DistanceSensor.class, name);
            return found == null ? null : new BackDistance(found, true);
        } catch (RuntimeException e) {
            return null;
        }
    }

    @Override
    public void periodic() {
        if (onDemand) return;
        readThisLoop = sinceRead.milliseconds() >= READ_PERIOD_MS;
        if (!readThisLoop) return;
        sinceRead.reset();
        read();
    }

    /**
     * Asks the sensor now (one I2C request, about 6 ms when asked at most every 40 ms). Returns false when the
     * sensor threw (unplugged), so the caller can drop it; the exception never goes further. The value may still
     * be 0.0 or 322.4 ("nothing seen"): the caller decides what counts.
     */
    public boolean read() {
        readTimer.reset();
        try {
            distanceIn = sensor.getDistance(DistanceUnit.INCH);
            readMs = readTimer.milliseconds();
            return true;
        } catch (RuntimeException e) {
            distanceIn = Double.NaN;
            readMs = readTimer.milliseconds();
            return false;
        }
    }

    /** Last reading in inches; NaN or above MAX_VALID_IN means nothing was seen. */
    public double distanceIn() {
        return distanceIn;
    }

    public boolean hasReading() {
        return !Double.isNaN(distanceIn) && distanceIn <= MAX_VALID_IN;
    }

    /** True when the sensor was asked in this loop (see READ_PERIOD_MS). */
    public boolean readThisLoop() {
        return readThisLoop;
    }

    /** How long the last read took, in milliseconds. */
    public double readMs() {
        return readMs;
    }
}
