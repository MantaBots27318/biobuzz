# Piece 21: the shot table (added 2026-12-19)

Branch `new-catapult`. Asked by the user on 2026-12-19, just before leaving for two weeks: the builders and tuners
fill it in at HQ while he is away.

## Why

The release angle that scores changes with the distance to our HIVE. One `RELEASE_DEG` only scores from one distance.
A table of distances and release angles lets R1 pick the right angle wherever the robot shoots from.

## Decisions (user, 2026-12-19)

- **Distance:** from the robot's position (Pinpoint, corrected by the tags), to the HIVE's centre (`TagMap.PIVOT`,
  turned for red). The tuner also shows the distance from the tags alone as a cross-check, when tags are in view.
- **One setting per row: the release angle** (`RELEASE_DEG`). `POWER` stays 1. The battery voltage is saved with
  each row, for reference only.
- **Saved in a file on the robot:** `/sdcard/FIRST/biobuzz/shottable.csv`, so the rows survive restarts and
  reinstalls, and the tuners can email it. The previous version is kept as `shottable-previous.csv`.

## What gets built

1. `util/ShotTable`: the rows, load / save, add (replaces a row within `SAME_ROW_IN`), remove the nearest, and the
   release angle for a distance (straight line between the two nearest rows; the end row's angle beyond the ends).
2. `Shooting.shoot(releaseDeg)`: one shot with its own release angle (the plain `shoot()` keeps `RELEASE_DEG`).
3. A. TeleOp: R1 takes the angle from the table when the table has rows and the position is trusted, else
   `RELEASE_DEG`. `USE_SHOT_TABLE` (Panels) turns it off. The Driver Hub shows where the angle came from.
4. "Shot Table Tuner" (group Test): A. TeleOp with the same driving, aiming and shooting, but R1 uses the Panels
   `RELEASE_DEG` (to try values), and gamepad 2 D-pad right saves a row (this distance, `RELEASE_DEG`, battery),
   D-pad down deletes the nearest row. It shows both distances and the whole table.
5. The Autos keep `RELEASE_DEG` (fixed spots): later, if wanted.

## How to test (tuners, on the robot)

1. Full battery, reinforced benne on. Open "Shot Table Tuner", choose the alliance, START. Drive until the position
   is trusted (a tag seen): the "Distance" line shows a number, and the tag cross-check agrees within a few inches.
2. Stop at a distance, aim (gamepad 1 R1), shoot (gamepad 2 R1). Change `RELEASE_DEG` in Panels until the balls score
   reliably (3 in a row). Gamepad 2 D-pad right saves the row.
3. Repeat at 3 to 5 distances across where the drivers shoot from.
4. Open A. TeleOp: the "Shot" line says "table"; shoot from between two saved distances.
5. Email `shottable.csv` (pull it like the logs).

## Self-check

- Builds (`./gradlew :TeamCode:assembleDebug`). Java 8. Settings `public static`, `@Configurable`. PlayStation names.
- No `hardwareMap` in OpModes. Telemetry in English. README gamepad table updated.
- Not tested on the robot: say so.
