# Piece 21: the shot table (added 2026-12-19)

Branch `new-catapult`. Asked by the user on 2026-12-19, just before leaving for two weeks: the builders and tuners
fill it in at HQ while he is away.

## Why

The speed that scores changes with the distance to our HIVE. One `POWER` only scores from one distance. A table of
distances and powers lets R1 pick the right one wherever the robot shoots from.

## Decisions (user, 2026-12-19)

- **Distance:** from the robot's position (Pinpoint, corrected by the tags), to the HIVE's centre (`TagMap.PIVOT`,
  turned for red). The tuner also shows the distance from the tags alone as a cross-check, when tags are in view.
- **One setting per row: the push power** (`POWER`; changed from the release angle the same day, user: the benne
  stays level, so the balls leave by themselves once fast enough and the speed is the knob). `RELEASE_DEG` stays 148.
  Each row keeps the battery voltage; a shot scales the power to the battery of the moment (power x row volts / volts
  now, at most 1).
- **Saved in a file on the robot:** `/sdcard/FIRST/biobuzz/shottable.csv`, so the rows survive restarts and
  reinstalls, and the tuners can email it. The previous version is kept as `shottable-previous.csv`.

## What gets built

1. `util/ShotTable`: the rows, load / save, add (replaces a row within `SAME_ROW_IN`), remove the nearest, and the
   power for a distance and battery (straight line between the two nearest rows; the end row's beyond the ends).
2. `Shooting.shoot(power)`: one shot with its own push power (the plain `shoot()` keeps `POWER`).
3. A. TeleOp: R1 takes the power from the table when the table has rows and the position is trusted, else
   `POWER`. `USE_SHOT_TABLE` (Panels) turns it off. The Driver Hub shows where the power came from.
4. "Shot Table Tuner" (group Test): A. TeleOp with the same driving, aiming and shooting, but R1 uses the Panels
   `POWER` (to try values), and gamepad 2 D-pad right saves a row (this distance, `POWER`, battery),
   D-pad down deletes the nearest row. It shows both distances and the whole table.
5. The Autos keep `POWER` (fixed spots): later, if wanted.

## How to test (tuners, on the robot)

1. Full battery, reinforced benne on. Open "Shot Table Tuner", choose the alliance, START. Drive until the position
   is trusted (a tag seen): the "Distance" line shows a number, and the tag cross-check agrees within a few inches.
2. Stop at a distance, aim (gamepad 1 R1), shoot (gamepad 2 R1). Change `POWER` in Panels (steps of 0.05) until the
   balls score reliably (3 in a row). Gamepad 2 D-pad right saves the row. The farthest distances may need 1: if 1
   is not enough, that distance is out of range.
3. Repeat at 3 to 5 distances across where the drivers shoot from.
4. Open A. TeleOp: the "Shot" line says "table"; shoot from between two saved distances.
5. Email `shottable.csv` (pull it like the logs).

## Self-check

- Builds (`./gradlew :TeamCode:assembleDebug`). Java 8. Settings `public static`, `@Configurable`. PlayStation names.
- No `hardwareMap` in OpModes. Telemetry in English. README gamepad table updated.
- Not tested on the robot: say so.
