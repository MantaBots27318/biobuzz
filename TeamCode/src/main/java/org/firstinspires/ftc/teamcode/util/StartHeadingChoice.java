package org.firstinspires.ftc.teamcode.util;

import com.qualcomm.robotcore.hardware.Gamepad;

/**
 * Which way the robot faces at the TeleOp start, told by the driver with the D-pad during INIT, from the driver's
 * view: Up = away from me, Left = my left, Down = toward me, Right = my right. Nothing pressed: the robot is taken as
 * facing away from the driver (user, 2026-12-05; until then it drove robot-centric until the tags gave the heading).
 */
public class StartHeadingChoice {
    private double offsetDeg = 0;
    private String name = "";
    private boolean chosen = false;

    /** Call in initialize_loop(). */
    public void update(Gamepad gamepad) {
        if (gamepad.dpad_up) set(0, "faces away from me");
        if (gamepad.dpad_left) set(90, "faces my left");
        if (gamepad.dpad_down) set(180, "faces me");
        if (gamepad.dpad_right) set(-90, "faces my right");
    }

    private void set(double offsetDeg, String name) {
        this.offsetDeg = offsetDeg;
        this.name = name;
        chosen = true;
    }

    public boolean isChosen() {
        return chosen;
    }

    /** For Drivetrain.setHeadingFromDriver(). */
    public double offsetDeg() {
        return offsetDeg;
    }

    public String line() {
        return chosen ? String.format("Start heading: robot %s (chosen)   D-pad, from your view", name)
                : "Start heading NOT CHOSEN: taken as facing AWAY from you (D-pad: which way the robot faces, from your view)";
    }
}
