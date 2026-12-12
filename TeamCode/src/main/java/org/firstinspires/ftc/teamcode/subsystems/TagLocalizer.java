package org.firstinspires.ftc.teamcode.subsystems;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.math.Pose;
import com.seattlesolvers.solverslib.command.SubsystemBase;

import org.firstinspires.ftc.teamcode.util.Alliance;
import org.firstinspires.ftc.teamcode.vision.LocalizerLogic;
import org.firstinspires.ftc.teamcode.vision.TagMap;

import java.util.ArrayList;
import java.util.List;
import java.util.function.LongSupplier;

/**
 * Nudges the Pinpoint's x and y toward what the AprilTags say. The heading is set once when it is not known (TeleOp
 * with no Auto and no D-pad choice: several agreeing pictures), checked once when a driver or the Auto gave it, and,
 * in an OpMode that asks (setPullHeading), pulled toward the tags like x and y. Each new picture
 * is compared with the Pinpoint's pose from the moment it was taken (the camera's delay), and the difference
 * is added to the current pose with a gain. Needs Vision and Hives to be updated first.
 *
 * Not yet tested on the robot: the gains and limits are placeholders to tune.
 */
@Configurable
public class TagLocalizer extends SubsystemBase {
    public static boolean ENABLED = true;

    // Where the camera sits relative to the robot's reference point (the Pinpoint's tracking point), in the robot's frame
    // New robot (user, 2026-11-29): 6.5 in. ahead of the centre of the plates, on the centre line, facing forward
    public static double CAMERA_FORWARD_IN = 6.5;
    public static double CAMERA_LEFT_IN = 0;
    // Which way the camera points compared with the robot's front: only used for the heading information
    public static double CAMERA_YAW_DEG = 0;

    public static double BASE_GAIN = 0.15;
    public static int TAGS_FOR_FULL_GAIN = 3;
    public static double NEAR_DISTANCE_IN = 40;
    public static double MAX_DISTANCE_IN = 100;
    public static double SLOW_SPEED_IN_PER_S = 6;
    public static double MAX_SPEED_IN_PER_S = 30;
    public static double MAX_TURN_DEG_PER_S = 90;
    // How far the camera height computed from a tag may be from the real mounting height (Hives.CAMERA_HEIGHT_IN)
    public static double HEIGHT_TOLERANCE_IN = 6;
    public static double SNAP_DISTANCE_IN = 10;
    public static int SNAP_COUNT = 4;
    public static double SNAP_CONSISTENCY_IN = 4;
    public static double MAX_LATENCY_MS = 300;
    // Added to the delay the Limelight reports, if it turns out to be short
    public static double EXTRA_LATENCY_MS = 0;
    public static long HISTORY_MS = 1000;
    // Setting an unknown heading: this many pictures in a row whose headings agree within HEADING_AGREE_DEG
    public static int HEADING_PICTURES = 3;
    public static double HEADING_AGREE_DEG = 5;
    // A heading told by a driver (SHARE, or the D-pad at INIT) is replaced by the tags' heading when they disagree by
    // more than this (same agreeing pictures as above), once. The tags win: a wrong SHARE press made the wall safety
    // show a wrong "OK" (2026-11-30); without the camera the driver's heading simply stays (user)
    public static double DRIVER_HEADING_OVERRIDE_DEG = 20;
    // Pull the heading toward the tags on every good picture, like x and y (user, 2026-12-04: the Auto handed over a
    // heading a few degrees off, too little for the check above, and go shoot faced the wrong way). Only for an
    // OpMode that asks (setPullHeading): the Autos were tested without it. Gain = the x/y gain times the scale
    public static boolean PULL_HEADING = true;
    public static double HEADING_GAIN_SCALE = 1.0;
    // Bigger disagreements are a wrong reading or a lost heading: left to the check above
    public static double HEADING_PULL_MAX_DEG = 20;
    // While turning, the camera's delay makes the tags' heading less sure
    public static double HEADING_PULL_MAX_TURN_DEG_PER_S = 30;

    // The TeleOp start spot, used when no Auto just ran: blue-side coordinates, turned for red like every pose
    public static boolean TELEOP_START_ENABLED = false;
    public static double TELEOP_START_X_IN = 120;
    public static double TELEOP_START_Y_IN = 24;
    public static double TELEOP_START_HEADING_DEG = 180;

    private final Drivetrain drivetrain;
    private final Vision vision;
    private final Hives hives;
    private final LocalizerLogic.SnapTracker snap = new LocalizerLogic.SnapTracker();
    private final LocalizerLogic.HeadingTracker headingTracker = new LocalizerLogic.HeadingTracker();
    // Pinpoint poses with their times: {timeMs, x, y, heading}
    private final List<double[]> history = new ArrayList<>();
    private LongSupplier clockMs = () -> System.nanoTime() / 1_000_000L;

    private long lastFrame = -1;
    private boolean poseKnown = true;
    private boolean driverHeadingToCheck;
    private boolean headingKnown = true;
    private boolean pullHeading;
    private boolean headingSetAllowed = true;
    private double lastHeadingPullDeg;
    private String status = "waiting for a picture";
    private int tagsUsed;
    private double measuredX, measuredY, lastErrorIn, lastGain, headingDisagreementDeg;

    public TagLocalizer(Drivetrain drivetrain, Vision vision, Hives hives) {
        this.drivetrain = drivetrain;
        this.vision = vision;
        this.hives = hives;
    }

    /** For checks that need to control time. */
    public void setClock(LongSupplier clockMs) {
        this.clockMs = clockMs;
    }

    /** False when the robot does not know where it is: the first good picture then sets the position. */
    public void setPoseKnown(boolean known) {
        poseKnown = known;
        snap.reset();
    }

    public boolean isPoseKnown() {
        return poseKnown;
    }

    /**
     * False when nobody knows which way the robot faces: the tags then set the heading (and the position) once.
     * Setting it false also makes the position unknown, since the camera offset depends on the heading.
     */
    /**
     * The heading was just told by a driver (SHARE, or the D-pad at INIT): known, but the tags still check it once
     * and replace it if they clearly disagree (DRIVER_HEADING_OVERRIDE_DEG).
     */
    public void setHeadingFromDriver() {
        checkHeadingWithTags();
    }

    /**
     * The heading is known (from a driver, or handed over by the Auto) but the tags check it once, with agreeing
     * pictures, and replace the pose if they disagree by more than DRIVER_HEADING_OVERRIDE_DEG. The Auto's heading
     * gets this check too (user, 2026-12-03: after an Auto, the TeleOp drove as if 180 deg were 0).
     */
    public void checkHeadingWithTags() {
        setHeadingKnown(true);
        driverHeadingToCheck = true;
    }

    public void setHeadingKnown(boolean known) {
        driverHeadingToCheck = false;
        headingKnown = known;
        headingTracker.reset();
        if (!known) setPoseKnown(false);
    }

    /**
     * False: the tags never set or replace the heading in one go (no setting an unknown heading, no check of a driver's
     * or the Auto's heading); only the small pull (setPullHeading) may turn it. A misread HIVE gave a 180 deg
     * replacement (2026-12-05).
     */
    public void setHeadingSetAllowed(boolean allowed) {
        headingSetAllowed = allowed;
    }

    /** True to let the tags pull the heading as well as x and y (see PULL_HEADING). */
    public void setPullHeading(boolean pull) {
        pullHeading = pull;
    }

    public boolean isHeadingKnown() {
        return headingKnown;
    }

    /**
     * True only when both x, y and the heading are known: with the heading unknown, the tags put x and y in the
     * wrong place (piece 11 test 2, 2026-11-30: a wrong "OK" 26 in. off). Use this before trusting the pose.
     */
    public boolean isPoseTrusted() {
        return poseKnown && headingKnown;
    }

    public boolean hasTeleOpStart() {
        return TELEOP_START_ENABLED;
    }

    /** The TeleOp start pose for this alliance. */
    public Pose teleOpStartPose(Alliance alliance) {
        return alliance.poses().of(TELEOP_START_X_IN, TELEOP_START_Y_IN, TELEOP_START_HEADING_DEG);
    }

    @Override
    public void periodic() {
        long now = clockMs.getAsLong();
        Pose pose = drivetrain.pose();
        history.add(new double[]{now, pose.x(), pose.y(), pose.heading()});
        while (history.size() > 1 && now - history.get(0)[0] > HISTORY_MS) history.remove(0);

        if (vision.getFrameId() == lastFrame) return;
        lastFrame = vision.getFrameId();
        correct(now);
    }

    private void correct(long now) {
        if (!ENABLED) {
            status = "off";
            return;
        }
        double latency = vision.getLatencyMs() + EXTRA_LATENCY_MS;
        if (latency > MAX_LATENCY_MS) {
            status = String.format("picture too old (%.0f ms)", latency);
            return;
        }
        double captureMs = now - latency;
        double[] at = poseAt(captureMs);
        if (at == null) {
            status = "no pose history yet";
            return;
        }

        // Tags of a HIVE that is settled; the map needs to know which cell is up
        Hives.Side blueSide = hives.getSideUp(Hives.Hive.BLUE);
        Hives.Side redSide = hives.getSideUp(Hives.Hive.RED);
        List<LocalizerLogic.TagInput> inputs = new ArrayList<>();
        for (Vision.Tag tag : vision.getTags()) {
            boolean blue = tag.id >= 38 && tag.id <= 45;
            Hives.Side side = blue ? blueSide : redSide;
            if (side == Hives.Side.UNKNOWN) continue;
            TagMap.TagPose pose = TagMap.pose(tag.id, blue && side == Hives.Side.FAR, !blue && side == Hives.Side.FAR);
            if (pose != null) {
                inputs.add(new LocalizerLogic.TagInput(pose, tag.xIn, tag.yIn, tag.zIn,
                        tag.rollDeg, tag.pitchDeg, tag.yawDeg));
            }
        }
        if (inputs.isEmpty()) {
            tagsUsed = 0;
            status = "no tag of a settled HIVE in view";
            return;
        }

        LocalizerLogic.Estimate est = LocalizerLogic.estimate(inputs, Hives.CAMERA_HEIGHT_IN,
                HEIGHT_TOLERANCE_IN, MAX_DISTANCE_IN);
        tagsUsed = est.used;
        if (est.used == 0) {
            status = est.rejectedHeight > 0 ? "tags rejected: camera height from them is off" : "tags too far";
            return;
        }

        // How fast the robot moved around the time of the picture
        double[] before = poseAt(captureMs - 50);
        double[] after = poseAt(captureMs + 50);
        if (after[0] - before[0] < 40) {
            // Too little history to tell how fast the robot moves (just after START)
            status = "waiting for pose history";
            return;
        }
        double dt = (after[0] - before[0]) / 1000.0;
        double speed = Math.hypot(after[1] - before[1], after[2] - before[2]) / dt;
        double turnRate = Math.abs(Math.toDegrees(angleDiff(after[3], before[3]))) / dt;
        if (speed > MAX_SPEED_IN_PER_S || turnRate > MAX_TURN_DEG_PER_S) {
            status = String.format("robot moving too fast (%.0f in/s, %.0f deg/s)", speed, turnRate);
            return;
        }

        if (!headingKnown) {
            if (headingSetAllowed) setHeadingFromTags(est);
            else status = "heading unknown: the tags may not set it here";
            return;
        }
        if (!headingSetAllowed) driverHeadingToCheck = false;
        if (driverHeadingToCheck && !checkDriverHeading(est, at[3])) return;

        double[] robot = LocalizerLogic.robotFromCamera(est.camX, est.camY, at[3], CAMERA_FORWARD_IN, CAMERA_LEFT_IN);
        measuredX = robot[0];
        measuredY = robot[1];
        double errX = measuredX - at[1];
        double errY = measuredY - at[2];
        lastErrorIn = Math.hypot(errX, errY);
        headingDisagreementDeg = Math.toDegrees(angleDiff(Math.toRadians(est.headingDeg),
                at[3] + Math.toRadians(CAMERA_YAW_DEG)));

        double gain;
        if (!poseKnown) {
            gain = 1;
            poseKnown = true;
            status = String.format("position set from %d tag(s)", est.used);
        } else if (lastErrorIn > SNAP_DISTANCE_IN) {
            // A big disagreement is never pulled in slowly: either several pictures in a row confirm it (a bump)
            // and the position jumps, or it is ignored (a wrong reading)
            if (!snap.update(lastErrorIn, measuredX, measuredY, SNAP_DISTANCE_IN, SNAP_COUNT, SNAP_CONSISTENCY_IN)) {
                lastGain = 0;
                status = String.format("large disagreement (%.1f in): waiting to confirm %d/%d",
                        lastErrorIn, snap.getCount(), SNAP_COUNT);
                return;
            }
            gain = 1;
            status = String.format("bump: jumped by %.1f in using %d tag(s)", lastErrorIn, est.used);
        } else {
            snap.reset();
            gain = LocalizerLogic.gain(BASE_GAIN, est.used, TAGS_FOR_FULL_GAIN, est.distanceIn, NEAR_DISTANCE_IN,
                    MAX_DISTANCE_IN, speed, SLOW_SPEED_IN_PER_S, MAX_SPEED_IN_PER_S);
            status = String.format("corrected by %.1f in x %.2f using %d tag(s)", lastErrorIn, gain, est.used);
            pullHeading(gain, turnRate);
        }
        lastGain = gain;

        double dx = gain * errX;
        double dy = gain * errY;
        // Only x and y move, nothing is written to the Pinpoint: writing a full pose put back a heading read earlier
        // in the loop, and each correction erased a bit of any turn (far-start park 15 to 20 deg off, 2026-11-22)
        drivetrain.shiftPosition(dx, dy);
        // The stored poses must follow the same shift or the next picture would be compared with old ones
        for (double[] entry : history) {
            entry[1] += dx;
            entry[2] += dy;
        }
    }

    /**
     * The heading is unknown, so the Pinpoint's heading means nothing: wait for agreeing pictures, then write the
     * whole pose once from the tags (heading included). Written once only: writing on every picture broke the
     * far-start park (2026-11-22).
     */
    /**
     * Checks a driver's heading against agreeing tag pictures. Returns true when the normal correction can go on
     * (heading confirmed); false while still waiting, or when the tags just replaced the heading (pose written).
     * x and y are not corrected meanwhile: with a wrong heading the tags would put them in the wrong place.
     */
    private boolean checkDriverHeading(LocalizerLogic.Estimate est, double odometryHeadingRad) {
        double tagHeadingDeg = est.headingDeg - CAMERA_YAW_DEG;
        if (!headingTracker.update(tagHeadingDeg, HEADING_PICTURES, HEADING_AGREE_DEG)) {
            status = String.format("checking the driver's heading: tags agree %d/%d", headingTracker.getCount(),
                    HEADING_PICTURES);
            return false;
        }
        double offDeg = Math.toDegrees(angleDiff(Math.toRadians(tagHeadingDeg), odometryHeadingRad));
        driverHeadingToCheck = false;
        headingTracker.reset();
        if (Math.abs(offDeg) <= DRIVER_HEADING_OVERRIDE_DEG) return true;
        double headingRad = Math.toRadians(tagHeadingDeg);
        double[] robot = LocalizerLogic.robotFromCamera(est.camX, est.camY, headingRad, CAMERA_FORWARD_IN, CAMERA_LEFT_IN);
        measuredX = robot[0];
        measuredY = robot[1];
        drivetrain.setPose(new Pose(robot[0], robot[1], headingRad));
        history.clear();
        poseKnown = true;
        snap.reset();
        lastGain = 1;
        status = String.format("heading corrected by the tags: the driver's was %.0f deg off", Math.abs(offDeg));
        return false;
    }

    private void setHeadingFromTags(LocalizerLogic.Estimate est) {
        double headingDeg = est.headingDeg - CAMERA_YAW_DEG;
        if (!headingTracker.update(headingDeg, HEADING_PICTURES, HEADING_AGREE_DEG)) {
            status = String.format("heading unknown: tags agree %d/%d", headingTracker.getCount(), HEADING_PICTURES);
            return;
        }
        double headingRad = Math.toRadians(headingDeg);
        double[] robot = LocalizerLogic.robotFromCamera(est.camX, est.camY, headingRad, CAMERA_FORWARD_IN, CAMERA_LEFT_IN);
        measuredX = robot[0];
        measuredY = robot[1];
        drivetrain.setPose(new Pose(robot[0], robot[1], headingRad));
        // The stored poses had the wrong heading: start the history again from the new pose
        history.clear();
        headingKnown = true;
        poseKnown = true;
        snap.reset();
        lastGain = 1;
        status = String.format("heading set from tags (%.0f deg) using %d tag(s)", headingDeg, est.used);
    }

    /**
     * Moves the heading a fraction of the way toward the tags' heading (the disagreement measured at the picture's
     * time, so the camera's delay does not count as an error). The stored headings move with it.
     */
    private void pullHeading(double gain, double turnRateDegPerS) {
        lastHeadingPullDeg = 0;
        if (!pullHeading || !PULL_HEADING) return;
        if (Math.abs(headingDisagreementDeg) > HEADING_PULL_MAX_DEG) {
            status += String.format("; heading %.1f deg off: too far to pull", headingDisagreementDeg);
            return;
        }
        if (turnRateDegPerS > HEADING_PULL_MAX_TURN_DEG_PER_S) return;
        double pullDeg = gain * HEADING_GAIN_SCALE * headingDisagreementDeg;
        double pullRad = Math.toRadians(pullDeg);
        drivetrain.shiftHeading(pullRad);
        for (double[] entry : history) entry[3] += pullRad;
        lastHeadingPullDeg = pullDeg;
        status += String.format("; heading %.1f deg off, pulled %.2f", headingDisagreementDeg, pullDeg);
    }

    /** The Pinpoint's pose at a time (milliseconds on the same clock), by a straight line between samples. */
    private double[] poseAt(double timeMs) {
        if (history.isEmpty()) return null;
        double[] first = history.get(0);
        double[] last = history.get(history.size() - 1);
        if (timeMs <= first[0]) return first.clone();
        if (timeMs >= last[0]) return last.clone();
        for (int i = 1; i < history.size(); i++) {
            double[] b = history.get(i);
            if (b[0] >= timeMs) {
                double[] a = history.get(i - 1);
                double f = b[0] == a[0] ? 1 : (timeMs - a[0]) / (b[0] - a[0]);
                return new double[]{timeMs, a[1] + f * (b[1] - a[1]), a[2] + f * (b[2] - a[2]),
                        a[3] + f * angleDiff(b[3], a[3])};
            }
        }
        return last.clone();
    }

    /** a - b as an angle between -pi and pi. */
    private static double angleDiff(double a, double b) {
        double d = a - b;
        while (d > Math.PI) d -= 2 * Math.PI;
        while (d < -Math.PI) d += 2 * Math.PI;
        return d;
    }

    public String getStatus() {
        return status;
    }

    public int getTagsUsed() {
        return tagsUsed;
    }

    public double getMeasuredX() {
        return measuredX;
    }

    public double getMeasuredY() {
        return measuredY;
    }

    public double getLastErrorIn() {
        return lastErrorIn;
    }

    public double getLastGain() {
        return lastGain;
    }

    public int getSnapCount() {
        return snap.getCount();
    }

    /** How much the last picture turned the heading (degrees, 0 when it did not pull). */
    public double getLastHeadingPullDeg() {
        return lastHeadingPullDeg;
    }

    /** The robot's heading from the tags minus the Pinpoint's, at the last picture, before any pull. */
    public double getHeadingDisagreementDeg() {
        return headingDisagreementDeg;
    }
}
