package org.firstinspires.ftc.teamcode.opmodes.auto;

import static com.pedropathing.api.Paths.curve;
import static com.pedropathing.api.Paths.line;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.algorithm.Foresight;
import com.pedropathing.algorithm.ForesightConfig;
import com.pedropathing.math.Pose;
import com.pedropathing.paths.Path;
import com.qualcomm.robotcore.util.ElapsedTime;
import com.seattlesolvers.solverslib.command.Command;
import com.seattlesolvers.solverslib.command.ConditionalCommand;
import com.seattlesolvers.solverslib.command.DeferredCommand;
import com.seattlesolvers.solverslib.command.InstantCommand;
import com.seattlesolvers.solverslib.command.ParallelRaceGroup;
import com.seattlesolvers.solverslib.command.SequentialCommandGroup;
import com.seattlesolvers.solverslib.command.WaitCommand;
import com.seattlesolvers.solverslib.command.WaitUntilCommand;
import com.seattlesolvers.solverslib.pedroCommand.FollowPathCommand;

import org.firstinspires.ftc.teamcode.subsystems.Drivetrain;
import org.firstinspires.ftc.teamcode.subsystems.Shooting;

/**
 * What the match Autos share: the shot, the park legs, the match clock and the settings for them (one place, shown in
 * Panels under AutoSteps). Each Auto builds one of these in initialize() and reads step and shotResult for its
 * telemetry and log.
 */
@Configurable
public class AutoSteps {
    /** Time limit per path: if the robot is blocked, move on to the next step. */
    public static long PATH_TIMEOUT_MS = 5000;
    /**
     * Match clock, seconds from START (2026-11-22, user): the scoring part ends at PARK_START_BY_S at the latest; a
     * park started that late drives with no speed limit (hitting the wall matters less than missing the zone).
     * Everything stops at AUTO_END_S, before the 30 s end.
     */
    public static double PARK_START_BY_S = 26;
    public static double AUTO_END_S = 29.5;
    // About 60% of the tuned top speed (68.7 in/s forward, 47.9 strafe). Above that the odometry pods lift when the
    // robot changes direction hard (user, 2026-11-21) and the Pinpoint loses distance. 0 = no limit.
    public static double MAX_SPEED_IN_PER_S = 40;
    // Only drive again if the last park drive stopped this far short (Pedro once ended a path a third of the way).
    // Small values make the robot push again into the wall when the Pinpoint thinks it is not there yet
    public static double PARK_TOLERANCE_IN = 6;
    // Game speed (user, 2026-11-22: at 30 in/s the park was "very cramped up"). The 2026-11-21 bash at 40 in/s was
    // with the heading going wrong; the park starts from a stop, so the pods-lift limit (hard direction changes) is
    // not hit. If it hits the wall hard, lower it
    public static double PARK_SPEED_IN_PER_S = 50;
    // A park takes about 3 s: a short limit stops the robot pushing on the wall if it arrives early
    public static long PARK_TIMEOUT_MS = 4000;
    /** The audience start's park curve is about 108 in. (about 3.5 s at 50 in/s), longer than a straight park. */
    public static long PARK_CURVE_TIMEOUT_MS = 5500;
    /** After the shot, wait this long so the robot does not drive off while the balls leave. */
    public static long AFTER_SHOT_MS = 300;
    /**
     * If the catapult is not armed at the shot, wait this long for it to arm before giving up on the shot. Longer
     * than Shooting.ARM_TIMEOUT_MS (1 s), so arming by timeout always lands before the wait ends.
     */
    public static long ARM_WAIT_MS = 1500;
    /** Rows written to the log per second at most (0.04 s apart = 25 per second). */
    public static long LOG_PERIOD_MS = 40;

    /** What the Auto is doing, for the telemetry and the log. */
    public String step = "waiting for START";
    public String shotResult = "";

    private final Drivetrain drivetrain;
    private final Shooting shooting;
    private final ElapsedTime runTime;

    public AutoSteps(Drivetrain drivetrain, Shooting shooting, ElapsedTime runTime) {
        this.drivetrain = drivetrain;
        this.shooting = shooting;
        this.runTime = runTime;
    }

    /** Call at INIT: the speed limit for the drive to the shoot spot. */
    public void applyDriveSpeedLimit() {
        if (MAX_SPEED_IN_PER_S > 0) speedLimit().set(MAX_SPEED_IN_PER_S);
    }

    /** A different speed limit from now on (in/s), e.g. a slow arrival; applyDriveSpeedLimit() puts the usual one back. */
    public void setSpeedLimit(double inPerS) {
        speedLimit().set(inPerS);
    }

    /** Call in end(): the limit lives in a shared setting, so give it back and the next OpMode is not slowed. */
    public void clearSpeedLimit() {
        speedLimit().set(ForesightConfig.Constraint.NONE);
    }

    private com.pedropathing.config.ConfigVar<Double> speedLimit() {
        return ((Foresight) drivetrain.follower.algorithm()).config.maxVelocityConstraint;
    }

    /**
     * The whole match sequence: scoring (cut at PARK_START_BY_S at the latest, so a cut step never shoots), then
     * the park from the actual pose (beforePark runs first), then stop at AUTO_END_S. parkLegs is the park drive.
     */
    public Command matchSequence(Command scoring, Command parkLegs, Runnable beforePark) {
        return new SequentialCommandGroup(
                new ParallelRaceGroup(scoring, untilClock(PARK_START_BY_S)),
                new InstantCommand(() -> {
                    boolean late = runTime.seconds() >= PARK_START_BY_S;
                    step = late ? "parking (late)" : "parking";
                    beforePark.run();
                    if (late) speedLimit().set(ForesightConfig.Constraint.NONE);
                    else speedLimit().set(PARK_SPEED_IN_PER_S);
                }),
                new ParallelRaceGroup(parkLegs, untilClock(AUTO_END_S)),
                new InstantCommand(() -> {
                    if (runTime.seconds() >= AUTO_END_S) {
                        step = "time up";
                        drivetrain.follower.hold(drivetrain.pose());
                    } else {
                        step = "done";
                    }
                }));
    }

    /**
     * One drive to the park pose from the actual pose, or nothing if the robot is already there. Pedro once ended the
     * park path a third of the way (2026-11-21, cause unknown): three of these in a row try again from wherever the
     * robot is until it is close enough.
     */
    public Command parkLeg(Pose park) {
        return new DeferredCommand(() -> {
            Pose here = drivetrain.pose();
            if (Math.hypot(park.x() - here.x(), park.y() - here.y()) < PARK_TOLERANCE_IN) return new InstantCommand();
            return new FollowPathCommand(drivetrain.follower, line(here, park).linear(here, park), false)
                    .withTimeout(PARK_TIMEOUT_MS);
        }, null);
    }

    /** One curved drive from the actual pose to the park, through the control point (heading linear). */
    public Command parkCurveLeg(Pose park, Pose control) {
        return new DeferredCommand(() -> {
            Pose here = drivetrain.pose();
            return new FollowPathCommand(drivetrain.follower,
                    curve(here, control, park).linear(here, park), false)
                    .withTimeout(PARK_CURVE_TIMEOUT_MS);
        }, null);
    }

    public Command follow(Path path) {
        return new FollowPathCommand(drivetrain.follower, path).withTimeout(PATH_TIMEOUT_MS);
    }

    /** A path with its own time limit (for a drive that ends against something, like the balls at the garden). */
    public Command follow(Path path, long timeoutMs) {
        return new FollowPathCommand(drivetrain.follower, path).withTimeout(timeoutMs);
    }

    /** Ends when the match clock (seconds from START) reaches the given time. */
    public Command untilClock(double seconds) {
        return new WaitUntilCommand(() -> runTime.seconds() >= seconds);
    }

    /** Shows the current step in the telemetry. */
    public Command label(String text) {
        return new InstantCommand(() -> step = text);
    }

    /** The catapult state for the Driver Hub. */
    public String catapultLine() {
        if (shooting.isShooting()) return "shooting";
        if (shooting.isArming()) return "arming (driving down)";
        if (shooting.isArmed()) return shooting.armedByTimeout() ? "ARMED (by timeout: switch not seen)" : "ARMED";
        return "NOT ARMED";
    }

    /**
     * The shot: fires if armed, otherwise tries to arm for ARM_WAIT_MS and fires only if that worked. Never forces a
     * shot. Commands only, so the park clock can cut it at any time.
     */
    public Command shoot() {
        return new ConditionalCommand(
                fire(),
                new SequentialCommandGroup(
                        label("arming before the shot"),
                        new InstantCommand(shooting::arm),
                        new ParallelRaceGroup(
                                new WaitUntilCommand(shooting::isArmed),
                                new DeferredCommand(() -> new WaitCommand(ARM_WAIT_MS), null)),
                        new ConditionalCommand(fire(), skipShot(), shooting::isArmed)),
                shooting::isArmed);
    }

    /** Fires the (armed) catapult, waits until the shot is over, then AFTER_SHOT_MS more. */
    private Command fire() {
        return new SequentialCommandGroup(
                label("SHOOT"),
                new InstantCommand(() -> {
                    shooting.shoot();
                    shotResult = "shot";
                }),
                new WaitUntilCommand(() -> !shooting.isShooting()),
                new DeferredCommand(() -> new WaitCommand(AFTER_SHOT_MS), null));
    }

    private Command skipShot() {
        return new InstantCommand(() -> {
            step = "no shot: catapult not armed";
            shotResult = "skipped: not armed";
        });
    }
}
