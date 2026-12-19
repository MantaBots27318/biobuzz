# Piece 20: tune the three-motor catapult (added 2026-12-19)

Branch `new-catapult` (teammate's). See PLAN.md, "The three-motor catapult".

## Why

One ball goes high enough, two do not, whatever `POWER` (already 1) and `SHOOT_TIME_MS`. The motors are 435 RPM, so
their top speed is enough on paper: the guess is that the arm is still speeding up when it hits its stop (not enough
push for the length of the swing). We need numbers instead of guesses before changing the mechanism.

## Part 1: speed readout in "Shooting Bench" (asked 2026-12-19, user)

- On each shot, the Bench records each motor's speed, loop by loop, from the press until `RECORD_AFTER_MS` after the
  motors turn off. Speed comes from the encoder counts between two loops, turned into motor RPM (`TICKS_PER_REV`
  384.5 for a goBILDA 435 RPM motor), positive = toward the shot.
- After the shot, it shows for each motor: the top speed (RPM and % of 435), when it was reached (ms after the
  press), how far the motor turned until then (degrees), and the speed 30 ms before the top.
- A verdict line: "still speeding up at the stop" (speed 30 ms before the top under 85 % of the top), "reached top
  speed before the stop", or "motors turned off before the stop: raise SHOOT_TIME_MS" (top speed reached within one
  loop of the motors turning off).
- Live speed lines every loop, so Panels can graph them. Battery voltage shown too.
- Only test code changes: `ShootingPidTuner.java` (the Bench). `Shooting.java` already gives the encoder counts.

## How to test (user, on the robot)

1. Full battery. Open "Shooting Bench", one ball, Circle. The readout fills in after the shot.
2. Same with two balls. Compare top speed and the verdict.
3. Move the balls on the arm, repeat, compare.
4. Check the three motors show about the same speed (left 1 and left 2 are chained: they must match).

## Self-check

- Builds (`./gradlew :TeamCode:assembleDebug`). Java 8 only. Settings `public static`, `@Configurable`.
- No `hardwareMap` in the OpMode except passing it to constructors, like the Bench already does.
- Telemetry text in English.

## Part 2: push, brake, return, defense (asked 2026-12-19, user)

- Push at `POWER` until `RELEASE_DEG`, then brake (`BRAKE_POWER`) until the arm almost stops. Tested without the
  benne 2026-12-19.
- Return: the motors glide the arm all the way back to rest in `RETURN_TIME_MS` (600), slow at the start and the
  end, by keeping it on a moving target angle (`RETURN_KP`, `RETURN_MAX_POWER`). The shot is over only when the arm is
  down and still (`READY_DEG`). `RETURN_MAX_MS` backup.
- The arm may hit the door stop (user, 2026-12-19): the brake never shortens the push.
- Defense: gamepad 2 Triangle (A. TeleOp) / Cross (Bench) raises the arm to `DEFENSE_DEG` and holds it; again =
  back down.
- In the Bench, no automatic return (user, 2026-12-19): the arm is held where the brake leaves it. Circle (and D-pad
  left / right) brings it down if it is not down and settled, else shoots: two presses, never both at once.

### How to test

1. Press INIT on "Shooting Bench": the arm presses down until a switch clicks ("at rest, held at 0"). Lift it a
   little by hand: the motors push it back to 0. "NO SWITCH CLICK" = raise `HOME_POWER` by 0.05 or check the
   switches; if "Rest switches" shows PRESSED with the arm up, flip `SWITCH_PRESSED_WHEN_HIGH`. START, then READY:
   Circle shoots, the arm is held up. Circle: glide down, homing, READY again.
2. Too slow or too fast: change `RETURN_TIME_MS` (500 to 750). Shakes on the way down: lower `RETURN_KP`. Lags behind
   then drops at the end: raise it. The report should say "hit the door stop (normal)", never "PAST THE DOOR STOP".
3. Cross: the arm goes to about 148 and stays even if pushed lightly. Stops short: raise `HOLD_KP`. Shakes: lower it.
   Cross again: it comes back down.
4. A. TeleOp: gamepad 2 Triangle up and down; R1 does nothing while it is up.
