package org.firstinspires.ftc.teamcode.pedro;

import com.pedropathing.localization.Localizer;
import com.pedropathing.localization.MotionState;
import com.pedropathing.math.Pose;

/**
 * Wraps the Pinpoint so the tags can correct x, y and the heading without writing to it. Writing a corrected pose back
 * to the Pinpoint also wrote a heading (and x, y) read earlier in the loop: while the robot turned or moved, each write
 * erased a bit of the motion, and the far-start park ended 15 to 20 deg turned (2026-11-22). Here the correction is
 * kept in software: reported = offset + the Pinpoint's position turned by the heading shift, heading + the shift.
 */
public class ShiftedLocalizer implements Localizer {
    private final Localizer inner;
    private double offsetX = 0;
    private double offsetY = 0;
    private double headingShift = 0;

    public ShiftedLocalizer(Localizer inner) {
        this.inner = inner;
    }

    /** Moves the reported position by (dx, dy) inches. Nothing is written to the Pinpoint. */
    public void shift(double dx, double dy) {
        offsetX += dx;
        offsetY += dy;
    }

    /**
     * Turns the reported heading by dRad (counter-clockwise positive) without moving the reported position. The
     * Pinpoint's later motion is turned by the same amount, so x and y keep following the corrected heading.
     */
    public void shiftHeading(double dRad) {
        Pose p = inner.state().pose();
        double[] now = report(p.x(), p.y());
        headingShift += dRad;
        double c = Math.cos(headingShift);
        double s = Math.sin(headingShift);
        offsetX = now[0] - (c * p.x() - s * p.y());
        offsetY = now[1] - (s * p.x() + c * p.y());
    }

    /** A full pose (the start pose): written to the Pinpoint, and the shifts start again from zero. */
    @Override
    public void setPose(Pose pose) {
        inner.setPose(pose);
        clearShifts();
    }

    @Override
    public MotionState state() {
        MotionState s = inner.state();
        Pose p = s.pose();
        double[] xy = report(p.x(), p.y());
        Pose shifted = new Pose(xy[0], xy[1], p.heading() + headingShift);
        // The robot-frame motion does not depend on the heading; the field-frame speed is rebuilt from it
        return headingShift == 0 ? s.withPose(shifted) : MotionState.ofTwist(shifted, s.twist());
    }

    @Override
    public void update() {
        inner.update();
    }

    @Override
    public void reset() {
        inner.reset();
        clearShifts();
    }

    private double[] report(double x, double y) {
        double c = Math.cos(headingShift);
        double s = Math.sin(headingShift);
        return new double[]{offsetX + c * x - s * y, offsetY + s * x + c * y};
    }

    private void clearShifts() {
        offsetX = 0;
        offsetY = 0;
        headingShift = 0;
    }
}
