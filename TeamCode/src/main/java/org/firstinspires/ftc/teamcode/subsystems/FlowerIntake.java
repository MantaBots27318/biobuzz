package org.firstinspires.ftc.teamcode.subsystems;

import com.bylazar.configurables.annotations.Configurable;
import com.qualcomm.robotcore.hardware.HardwareMap;
import com.qualcomm.robotcore.hardware.Servo;
import com.seattlesolvers.solverslib.command.SubsystemBase;

import org.firstinspires.ftc.teamcode.robot.HardwareNames;

/**
 * The FLOWER intake servo: either stowed, or in the position that takes balls out of a FLOWER.
 * The servo is optional: without it in the configuration, every method does nothing, so the
 * OpModes still start.
 */
@Configurable
public class FlowerIntake extends SubsystemBase {
    // Tuned on the robot 2026-11-28. Change them in small steps: a far value could swing the
    // servo hard and break something.
    public static double STOWED_POS = 0.52;
    public static double FLOWER_POS = 0.39;
    /** Out a little, to help the balls into the intake (audience start Auto, at the garden; user, 2026-12-03). */
    public static double GARDEN_POS = 0.45;

    public enum Position { STOWED, FLOWER, GARDEN }

    private final Servo servo;
    private Position position = Position.STOWED;
    private double lastWritten = Double.NaN;

    public FlowerIntake(HardwareMap hardwareMap) {
        servo = hardwareMap.tryGet(Servo.class, HardwareNames.FLOWER_INTAKE);
    }

    public void stow() { position = Position.STOWED; write(); }

    public void toFlower() { position = Position.FLOWER; write(); }

    public void toGarden() { position = Position.GARDEN; write(); }

    /** One press = the next position. */
    public void cycle() {
        if (position != Position.FLOWER) toFlower();
        else stow();
    }

    public Position position() { return position; }

    public boolean isConfigured() { return servo != null; }

    public String status() {
        return isConfigured() ? position.name() : "servo not configured";
    }

    // Re-applied every loop so a value changed in Panels takes effect at once
    @Override
    public void periodic() {
        if (!Double.isNaN(lastWritten)) write();
    }

    private void write() {
        if (servo == null) return;
        double target = position == Position.STOWED ? STOWED_POS
                : position == Position.GARDEN ? GARDEN_POS : FLOWER_POS;
        // Only write when the value changed, to avoid useless writes to the hub
        if (target != lastWritten) {
            servo.setPosition(target);
            lastWritten = target;
        }
    }
}
