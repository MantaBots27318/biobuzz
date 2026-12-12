package org.firstinspires.ftc.teamcode.util;

import com.pedropathing.math.Pose;

/**
 * What the Auto hands over to the TeleOp: the alliance and the robot's last pose.
 * The Auto saves it every loop, so it is up to date even if the Auto is stopped early.
 * The values are lost when the app restarts and on every Sloth reload.
 */
public final class MatchState {
    /** Past this age, the TeleOp is assumed not to follow that Auto (practice, another match). */
    public static final long MAX_AGE_MS = 3 * 60_000;
    // The Auto's last loop (STOP, or the end at 30 s) often read the hardware as zeros: pose (0, 0, 0), handed to the
    // TeleOp (about half the audience-start runs, 2026-12-03). A pose further from the last one than a robot can move
    // in the time between is ignored
    public static final double JUMP_MARGIN_IN = 6;
    public static final double MAX_SPEED_IN_PER_S = 120;
    public static final double JUMP_MARGIN_DEG = 20;
    public static final double MAX_TURN_DEG_PER_S = 720;
    // Past this, the last save is too old to compare with (a new Auto)
    public static final long COMPARE_WITHIN_MS = 1000;

    private static Alliance alliance;
    private static Pose pose;
    private static long savedAtMs;

    private MatchState() {}

    public static void save(Alliance alliance, Pose pose) {
        if (pose == null || isJump(pose)) return;
        MatchState.alliance = alliance;
        MatchState.pose = pose;
        savedAtMs = System.currentTimeMillis();
    }

    private static boolean isJump(Pose next) {
        long sinceMs = System.currentTimeMillis() - savedAtMs;
        if (MatchState.pose == null || sinceMs > COMPARE_WITHIN_MS) return false;
        double dt = Math.max(0, sinceMs) / 1000.0;
        double moved = Math.hypot(next.x() - pose.x(), next.y() - pose.y());
        double d = next.heading() - pose.heading();
        double turnedDeg = Math.abs(Math.toDegrees(Math.atan2(Math.sin(d), Math.cos(d))));
        return moved > JUMP_MARGIN_IN + MAX_SPEED_IN_PER_S * dt || turnedDeg > JUMP_MARGIN_DEG + MAX_TURN_DEG_PER_S * dt;
    }

    public static boolean isFresh() {
        return pose != null && System.currentTimeMillis() - savedAtMs < MAX_AGE_MS;
    }

    public static Alliance alliance() {
        return alliance;
    }

    public static Pose pose() {
        return pose;
    }
}
