# Piece 13: TeleOp drive modes and start heading

Branch `feat/drive-modes`, from `master` (2026-11-28). Piece 12 (FLOWER intake) is saved as a WIP commit on
`feat/flower-intake`; we go back to it after this piece.

## Goal

The driver can switch between field-centric driving (stick forward = away from our drivers, whatever way the robot
faces) and robot-centric driving (stick forward = the robot's front) with one press of Triangle. Because the robot
never starts facing away from the driver, the TeleOp no longer assumes it does: when no Auto ran just before, the
heading comes from the driver's D-pad choice at INIT or from the tags, and until one of them gives it, the robot
drives robot-centric.

## In scope

1. `Drivetrain`: `driveRobotCentric(forward, lateral, turn)` (Pedro `follower.manual(forward, lateral, turn)`), and
   `setHeadingFromDriver(double offsetDeg)`: sets the heading to "away from the driver" plus an offset (0, +90 left,
   180, -90 right), using the alliance. `resetHeading()` stays (= offset 0).
2. `util/StartHeadingChoice` (like `AllianceChoice`): reads the D-pad of gamepad 1 during INIT, from the driver's
   view: Up = faces away from me (0), Left = faces my left (+90), Down = faces me (180), Right = faces my right (-90).
   Line on the Driver Hub: "Start heading: faces my left (chosen)" or "Start heading NOT CHOSEN: robot-centric until a
   tag is seen (D-pad: which way the robot faces, from your view)".
3. `TagLocalizer`: a "heading known" flag. When the heading is not known, it sets it from the tags **once**: needs
   `HEADING_PICTURES` (3) pictures in a row that agree within `HEADING_AGREE_DEG` (5), with the existing gates (settled
   HIVE, height check, distance, robot not moving or turning fast). It then writes the heading once
   (`follower.setHeading`, allowed: a one-off, not every picture), and the x/y set from the same pictures use the tag
   heading, not the wrong Pinpoint one. Status text says "heading set from tags". When the heading is known, nothing
   changes from today (x/y only, heading never touched).
4. `MainTeleOp`:
   - start heading known if: the Auto handed over its pose, or the set start spot is on (`TELEOP_START_ENABLED`), or
     the driver chose a D-pad direction. Otherwise unknown, and the tags will set it.
   - Triangle (gamepad 1), on press: switches the wanted mode. Field-centric is wanted at start.
   - Field-centric is used only when it is wanted AND the heading is known; otherwise robot-centric. So with no
     heading yet it is robot-centric, and it becomes field-centric by itself when the tags give the heading (unless
     the driver chose robot-centric).
   - BACK (SHARE) still resets the heading to "faces away from me", and counts as heading known.
   - Aim (hold RIGHT_BUMPER) works in both modes: it only replaces the turn.
   - Telemetry: "Drive: FIELD-CENTRIC" / "Drive: ROBOT-CENTRIC" / "Drive: ROBOT-CENTRIC (field-centric waits for
     the heading)", and the start-heading line during INIT.
5. Docs: README "Gamepad controls" (Triangle, D-pad at INIT, BACK text, left stick text), CLAUDE.md file map
   (`StartHeadingChoice`), PLAN.md decisions (done), AUTO-HANDOVER line about the heading.

## Not in scope

- Any change to the Autos (they always know their start pose).
- Correcting the heading from the tags during the match (only once, when unknown).
- Measuring the TeleOp start spot or `RED_DRIVER_FORWARD_DEG` (still in the backlog).
- The FLOWER intake (piece 12) and the shooter.

## Decisions (user, 2026-11-28)

- Both field-centric and robot-centric; press Triangle to toggle; field-centric at start; mode shown on the Driver Hub.
- Field-centric forward = away from our drivers (blue: toward the red wall; red: toward the blue wall).
- The robot never starts facing away from the driver.
- No Auto: the tags set the heading; the D-pad at INIT can give it before, read from the driver's view.
- Nothing chosen and no tag yet: robot-centric, field-centric turns on by itself once the heading is known.

## Facts the builder needs

- Tag heading: `LocalizerLogic.estimate(...)` already returns `headingDeg` (camera heading); robot heading = camera
  heading - `CAMERA_YAW_DEG`. Standing still it agreed with the Pinpoint to about 1 deg, 3 to 4.5 deg with the taped
  camera (BACKLOG, 2026-11-22). Good enough to drive with.
- `LocalizerLogic.robotFromCamera(...)` uses a heading to turn the camera offset: use the tag heading when the heading
  was unknown.
- Writing the heading on every picture broke the far-start park (2026-11-22). Here it is written once.
- Pedro frame: +x forward, +y left, counter-clockwise positive. Sticks: `-left_stick_y`, `-left_stick_x`,
  `-right_stick_x`, the same for both modes.
- Button check: `scripts/check-button-names.sh` (PlayStation names only). D-pad: `gamepad1.dpad_up` etc. during INIT
  (read in `initialize_loop()`, like the alliance), Triangle bound with `GamepadEx` in `initialize()`.
- Build: `./gradlew :TeamCode:assembleDebug`.

## How the user tests it (robot with the camera, on a field or the practice rig)

With the branch `feat/drive-modes` checked out, full install.

1. **D-pad start.** Restart the app (so no Auto pose is kept). Put the robot facing your left. INIT "A. TeleOp", pick
   the alliance, press D-pad Left: the line says "faces my left (chosen)". START, push the left stick forward: the
   robot moves away from you (sideways for the robot). Driver Hub: "Drive: FIELD-CENTRIC".
2. **Toggle.** Press Triangle: "ROBOT-CENTRIC", stick forward = the robot's front. Press again: back to field-centric.
3. **Nothing chosen, tags.** Restart the app. Robot facing any way, a HIVE's tags out of view. INIT, alliance, no
   D-pad. The line says NOT CHOSEN. START: "ROBOT-CENTRIC (field-centric waits for the heading)". Turn the robot slowly
   until a settled HIVE's tags are in view and hold still a moment: "Tags: heading set from tags" and "Drive:
   FIELD-CENTRIC". Stick forward now moves away from you.
4. **Both alliances.** Do step 1 as blue and as red, each with the drivers on their own side: forward = away from you
   both times.
5. **After the Auto.** Run "A. Auto: far start", then A. TeleOp: field-centric from the start, no D-pad needed.
6. **BACK.** Point the robot away from you, press SHARE: field-centric is right again.

## Self-check before showing the user

- [x] Compiles (`./gradlew :TeamCode:assembleDebug`), button-name check passes, no new warnings.
- [x] No `hardwareMap` in an OpMode; settings `public static` non-final with `@Configurable`; Java 8 only.
- [x] `follower.update()` still only in `Drivetrain.periodic()`; the heading is written once, never every picture.
- [x] A small scratch check of the D-pad offsets and of the "3 pictures agree" rule (blue and red, all 4 directions).
- [x] README controls table, CLAUDE.md map, AUTO-HANDOVER updated.
- [x] Nothing from other pieces added; the FLOWER branch untouched.
- [x] Tell the user it compiles; it has NOT run on the robot.
