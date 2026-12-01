package org.firstinspires.ftc.teamcode.opmodes.test;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.math.Pose;
import com.qualcomm.robotcore.eventloop.opmode.TeleOp;
import com.seattlesolvers.solverslib.command.CommandOpMode;
import com.seattlesolvers.solverslib.gamepad.GamepadEx;
import com.seattlesolvers.solverslib.gamepad.GamepadKeys;

import org.firstinspires.ftc.teamcode.subsystems.Drivetrain;
import org.firstinspires.ftc.teamcode.subsystems.PinpointStatus;
import org.firstinspires.ftc.teamcode.util.LoopTimer;
import org.firstinspires.ftc.teamcode.util.TelemetryUtil;

/**
 * Finds what is wrong with the odometry: an unplugged pod, pods in each other's sockets, a pod counting backward.
 * Nothing moves by itself: push the robot by hand. Needs only the drive motors and the Pinpoint in the configuration.
 *
 * Gamepad 1: Cross = zero here. Then push the robot about 2 ft straight FORWARD and press Triangle, or straight to its
 * LEFT and press Circle: it says whether the Pinpoint saw that move the right way, and if not, what to fix.
 * Turning: Square after a quarter turn to the left (counter-clockwise, seen from above).
 * The Pinpoint does not care which way the robot faces on the field: everything here is in the robot's own directions.
 */
@Configurable
@TeleOp(name = "Pinpoint Check", group = "Test")
public class PinpointCheck extends CommandOpMode {
    /** Below this the push is too short to judge. */
    public static double MIN_PUSH_IN = 6;
    /** The move counts as clean when at least this share of it is in the pushed direction. */
    public static double CLEAN_SHARE = 0.8;
    /** goBILDA 4-bar pod: 19.89 ticks per mm. Only used to show the raw counts in inches. */
    public static double TICKS_PER_IN = 19.89 * 25.4;

    private Drivetrain drivetrain;
    private PinpointStatus pinpoint;
    private final LoopTimer loopTimer = new LoopTimer();
    private Pose zero = new Pose(0, 0, 0);
    private int xTicksAtZero, yTicksAtZero;
    private String verdict = "Press Cross to zero, push the robot, then Triangle (forward), Circle (left) or Square (turn)";

    @Override
    public void initialize() {
        telemetry = TelemetryUtil.withPanels(telemetry);
        reset();
        drivetrain = new Drivetrain(hardwareMap);
        pinpoint = new PinpointStatus(hardwareMap);

        GamepadEx driver = new GamepadEx(gamepad1);
        driver.getGamepadButton(GamepadKeys.Button.CROSS).whenPressed(this::zeroHere);
        driver.getGamepadButton(GamepadKeys.Button.TRIANGLE).whenPressed(() -> judgePush(true));
        driver.getGamepadButton(GamepadKeys.Button.CIRCLE).whenPressed(() -> judgePush(false));
        driver.getGamepadButton(GamepadKeys.Button.SQUARE).whenPressed(this::judgeTurn);

        telemetry.addLine("Press START, then Cross to zero. Keep the robot still for a second at START");
        telemetry.update();
    }

    @Override
    public void preRun() {
        drivetrain.setPose(new Pose(0, 0, 0));
        zeroHere();
    }

    @Override
    public void run() {
        super.run();
        loopTimer.tick();

        double[] move = moveSinceZero();
        telemetry.addData("Pinpoint", pinpoint.statusLine());
        telemetry.addLine(verdict);
        telemetry.addData("Since zero", "forward %.1f in, left %.1f in, turned %.1f deg (left +)",
                move[0], move[1], move[2]);
        telemetry.addData("X pod (forward)", "%.1f in (%d ticks)", xPodInches(), pinpoint.xPodTicks() - xTicksAtZero);
        telemetry.addData("Y pod (strafe)", "%.1f in (%d ticks)", yPodInches(), pinpoint.yPodTicks() - yTicksAtZero);
        telemetry.addLine("Push forward: the X pod moves, Y stays near 0. Push left: Y moves, X stays near 0");
        telemetry.addData("Pinpoint rate", "%.0f Hz", pinpoint.frequencyHz());
        telemetry.addData("Loop", "%.1f ms", loopTimer.ms());
        telemetry.update();
    }

    private void zeroHere() {
        zero = drivetrain.pose();
        xTicksAtZero = pinpoint.xPodTicks();
        yTicksAtZero = pinpoint.yPodTicks();
        verdict = "Zeroed. Push the robot about 2 ft, then Triangle (forward), Circle (left) or Square (turn)";
    }

    /** {forward in., left in., turned deg.} since zero, in the robot's directions at the moment of zeroing. */
    private double[] moveSinceZero() {
        Pose now = drivetrain.pose();
        double dx = now.x() - zero.x();
        double dy = now.y() - zero.y();
        double cos = Math.cos(zero.heading());
        double sin = Math.sin(zero.heading());
        double forward = dx * cos + dy * sin;
        double left = -dx * sin + dy * cos;
        double turned = Math.toDegrees(Math.atan2(Math.sin(now.heading() - zero.heading()),
                Math.cos(now.heading() - zero.heading())));
        return new double[]{forward, left, turned};
    }

    private double xPodInches() {
        return (pinpoint.xPodTicks() - xTicksAtZero) / TICKS_PER_IN;
    }

    private double yPodInches() {
        return (pinpoint.yPodTicks() - yTicksAtZero) / TICKS_PER_IN;
    }

    private void judgePush(boolean pushedForward) {
        if (!pinpoint.isReady()) {
            verdict = "Fix the Pinpoint status first: " + pinpoint.statusLine();
            return;
        }
        double[] move = moveSinceZero();
        double along = pushedForward ? move[0] : move[1];
        double across = pushedForward ? move[1] : move[0];
        double total = Math.hypot(along, across);
        double rightPod = Math.abs(pushedForward ? xPodInches() : yPodInches());
        double otherPod = Math.abs(pushedForward ? yPodInches() : xPodInches());
        String what = pushedForward ? "FORWARD" : "LEFT";
        String pod = pushedForward ? "forward pod (X socket)" : "strafe pod (Y socket)";

        if (total < MIN_PUSH_IN && rightPod < MIN_PUSH_IN && otherPod < MIN_PUSH_IN) {
            verdict = what + ": the Pinpoint saw almost no move. Push further (about 2 ft). If you did, the " + pod
                    + " is not turning or not reading: check its wheel touches the floor and its cable";
        } else if (otherPod > rightPod * 2 && otherPod >= MIN_PUSH_IN) {
            verdict = what + ": WRONG POD moved. The X and Y cables are probably in each other's sockets: swap them";
        } else if (Math.abs(along) >= CLEAN_SHARE * total && along > 0) {
            verdict = String.format("%s: OK, %.1f in. %s (sideways error %.1f in.)", what, along,
                    pushedForward ? "forward" : "left", across);
        } else if (Math.abs(along) >= CLEAN_SHARE * total) {
            verdict = what + ": counted BACKWARD. Flip the " + (pushedForward ? "x" : "y")
                    + "PodDirection in pedro/Constants.java";
        } else {
            verdict = String.format("%s: not clean (%.1f along, %.1f across). Push straight, without turning, and "
                    + "zero again; if it stays like this, check the heading and the pod offsets", what, along, across);
        }
    }

    private void judgeTurn() {
        if (!pinpoint.isReady()) {
            verdict = "Fix the Pinpoint status first: " + pinpoint.statusLine();
            return;
        }
        double turned = moveSinceZero()[2];
        if (Math.abs(turned) < 20) {
            verdict = String.format("TURN: only %.1f deg seen. Turn the robot a quarter turn to the left", turned);
        } else if (turned > 0) {
            verdict = String.format("TURN: OK, %.1f deg to the left (a quarter turn is 90)", turned);
        } else {
            verdict = String.format("TURN: counted the wrong way (%.1f deg). Turn LEFT (counter-clockwise from above); "
                    + "if you did, the heading is reversed: tell the coders", turned);
        }
    }
}
