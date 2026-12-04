package org.firstinspires.ftc.teamcode.field;

import com.bylazar.configurables.annotations.Configurable;
import com.pedropathing.math.Pose;

import org.firstinspires.ftc.teamcode.util.Alliance;
import org.firstinspires.ftc.teamcode.vision.TagMap;
import org.firstinspires.ftc.teamcode.vision.WallSafetyLogic;

/**
 * Every position the robot drives to, in one place (inches, degrees). Written for the BLUE side; the methods turn
 * them for red with alliance.poses() (180 degree rotation about the field centre: (x, y, h) becomes
 * (144 - x, 144 - y, h + 180)). Pedro frame: (0, 0) where the audience wall meets the red wall, +x toward the blue
 * wall, +y away from the audience. Editable live in Panels; read when an OpMode starts (START or a button press).
 *
 * Names say the SITUATION, the same for both colours, never a colour: each position is one entry used by red and
 * blue (turned). The field has two sides for each alliance: the "far-start side" (the far start's wall: red far
 * wall, blue audience wall) and the "audience-start side" (red audience wall, blue far wall). Every comment gives
 * the value for both colours. Distances from a wall are the same for both colours, so they are kept as distances.
 */
@Configurable
public class FieldPositions {
    /**
     * Far start: red (61.875, 136.25, 270) on the far wall, blue (82.125, 7.75, 90) on the audience wall. The back
     * of the plates against the wall, side 2 in. from the centre line (kept from the old robot's start, to check).
     * The three values below are the blue ones.
     */
    public static double FAR_START_X_IN = 82.125;
    public static double FAR_START_Y_IN = 7.75;
    public static double FAR_START_HEADING_DEG = 90;

    /**
     * Audience start (the close start): red (56, 8, 90) on the audience wall (the teammate's), blue (88, 136, 270)
     * on the far wall. The three values below are the blue ones.
     */
    public static double AUDIENCE_START_X_IN = 88;
    public static double AUDIENCE_START_Y_IN = 136;
    public static double AUDIENCE_START_HEADING_DEG = 270;

    /**
     * Shoot spots (the same in the Autos and in A. TeleOp's go shoot): in line with our HIVE (x = TagMap.PIVOT_X_IN
     * for blue, 144 - that for red), facing it, with the robot's centre (tracked point) this far from the wall
     * behind it. The back edge is ShotSafety.BACK_EDGE_BEHIND_TRACKED_IN (7.75) closer to the wall; keep it at least
     * 12 in. off (the catapult swings 6 in. behind the robot; the TeleOp refuses closer than 10 in.).
     * Far-start side: 19.75 = back edge 12 in. off (red (59.25, 124.25, 270), blue (84.75, 19.75, 90)).
     * Audience-start side: 30 from the wall and 0.5 in. to the robot's right of the HIVE line when facing the HIVE
     * (user, 2026-12-03: red (59.75, 30, 90); blue (84.25, 114, 270)).
     */
    public static double SHOOT_FAR_START_SIDE_FROM_WALL_IN = 19.75;
    public static double SHOOT_AUDIENCE_START_SIDE_FROM_WALL_IN = 30;
    /** Sideways from the HIVE line, + = to the robot's right when it faces the HIVE (same meaning for both colours). */
    public static double SHOOT_AUDIENCE_START_SIDE_RIGHT_IN = 0.5;

    /**
     * Park (LOADING ZONE): the robot's front edge ends PARK_EDGE_GAP_IN from the wall: the LOADING ZONE is 14.75 in.
     * deep and only part of the robot has to be inside it. Centre distance from the wall = edge gap +
     * ROBOT_HALF_LENGTH_IN, which is from the Pinpoint's tracked point to the front edge.
     * New robot (2026-11-28): the tracked point is the centre of the parallel plates (15.5 in. long, 7.75 to the
     * front of the plates) and the intake sticks out about 1 in. past them (user), so 8.75 in. to the front edge.
     * Re-measure after any change.
     */
    public static double PARK_EDGE_GAP_IN = 3.5;
    public static double ROBOT_HALF_LENGTH_IN = 8.75;
    /**
     * The real LOADING ZONE (measured with a tape 2026-11-21, blue coordinates): 14.75 in. deep, 24 in. wide, from
     * y = 22.5 to 46.5. The robot (plates 16.25 in. wide) parks at the far side of it: its side
     * PARK_SIDE_GAP_IN inside the tape nearest the far wall, so its middle is at 22.5 + gap + 8.125.
     */
    public static double ZONE_FAR_EDGE_Y_IN = 22.5;
    public static double PARK_SIDE_GAP_IN = 1.5;
    public static double ROBOT_HALF_WIDTH_IN = 8.125;
    /**
     * Audience start's park (user, 2026-12-03: we share the park with another robot, so the audience start parks much
     * closer to where it starts): same distance from the alliance wall as the far-start park, but its centre this far
     * from the wall the audience start is on (98: the user's 68 was a typo). Red (12.25, 98, 180), blue (131.75, 46, 0).
     */
    public static double AUDIENCE_PARK_FROM_START_WALL_IN = 98;

    /**
     * Control point of the audience start's park curve (user, 2026-12-03, from the path drawn in the Pedro
     * visualizer, then moved after a robot run where (0, 41) brushed the red wall but cleared the HIVE by a lot): red (16, 30), blue (128, 114). The values below are the blue ones. History: the teammate's
     * red (20.9, 49.1) ran into the HIVE's base (it reaches 24 in. from the HIVE's centre toward the red wall, 20 in.
     * toward the audience); a two-point curve hugging the red wall then ran into the FLOWER on the red wall.
     */
    public static double AUDIENCE_PARK_CONTROL_X_IN = 128;
    public static double AUDIENCE_PARK_CONTROL_Y_IN = 114;

    /**
     * Garden (the audience start's pick-up corner, where the red and audience walls meet for red; user, 2026-12-03):
     * red (8.24, 8.53, 180), facing the red wall, blue (135.76, 135.47, 0). On purpose, the front aims about 0.5 in.
     * INTO the red wall and the side ends about 0.4 in. off the audience wall, so the robot brushes the wall to pick
     * the balls up (user). The three values below are the blue ones. (Earlier the same day: red (9.01, 8.86, 180),
     * and before that red (9.08, 9.32, -90).)
     */
    public static double GARDEN_X_IN = 135.76;
    public static double GARDEN_Y_IN = 135.47;
    public static double GARDEN_HEADING_DEG = 0;

    /**
     * Control point of the curve from the audience-start shoot spot to the garden: red (54.42, 11.51), blue
     * (89.58, 132.49). The values below are the blue ones. (Before: red (54.62, 13.16), then (4.14, 33.81).)
     */
    public static double GARDEN_CONTROL_X_IN = 89.58;
    public static double GARDEN_CONTROL_Y_IN = 132.49;

    private FieldPositions() {
    }

    public static Pose farStart(Alliance alliance) {
        return alliance.poses().of(FAR_START_X_IN, FAR_START_Y_IN, FAR_START_HEADING_DEG);
    }

    public static Pose audienceStart(Alliance alliance) {
        return alliance.poses().of(AUDIENCE_START_X_IN, AUDIENCE_START_Y_IN, AUDIENCE_START_HEADING_DEG);
    }

    /**
     * The lane the audience start crosses in, under the HIVE (user, 2026-12-03): this far to the robot's right of the
     * HIVE line when it faces the HIVE from the audience-start side. Red x = 59.25 + 4.5 = 63.75 (a 4 in. shift from the
     * shoot spot at 59.75; user, 2026-12-03, was 3.25); blue x = 84.75 - 4.5 = 80.25. It shifts into the lane at the audience-start shoot spot's distance from the wall, crosses to the far
     * shoot spot's distance, then shifts back onto the far shoot spot.
     */
    public static double CROSS_LANE_RIGHT_IN = 4.5;

    /** Start of the crossing lane: red (63.75, 30), blue (80.25, 114). Heading = the given one. */
    public static Pose crossLaneStart(Alliance alliance, double headingDeg) {
        return alliance.poses().of(TagMap.PIVOT_X_IN - CROSS_LANE_RIGHT_IN,
                WallSafetyLogic.FIELD_SIZE_IN - SHOOT_AUDIENCE_START_SIDE_FROM_WALL_IN, headingDeg);
    }

    /** End of the crossing lane: red (63.75, 124.25), blue (80.25, 19.75). Heading = the given one. */
    public static Pose crossLaneEnd(Alliance alliance, double headingDeg) {
        return alliance.poses().of(TagMap.PIVOT_X_IN - CROSS_LANE_RIGHT_IN, SHOOT_FAR_START_SIDE_FROM_WALL_IN,
                headingDeg);
    }

    /** Shoot spot on the far-start side: red (59.25, 124.25, 270), blue (84.75, 19.75, 90). */
    public static Pose shootSpotFarStartSide(Alliance alliance) {
        return alliance.poses().of(TagMap.PIVOT_X_IN, SHOOT_FAR_START_SIDE_FROM_WALL_IN, 90);
    }

    /** Shoot spot on the audience-start side: red (59.75, 30, 90), blue (84.25, 114, 270). */
    public static Pose shootSpotAudienceStartSide(Alliance alliance) {
        // Blue faces -y here, so its right is -x
        return alliance.poses().of(TagMap.PIVOT_X_IN - SHOOT_AUDIENCE_START_SIDE_RIGHT_IN,
                WallSafetyLogic.FIELD_SIZE_IN - SHOOT_AUDIENCE_START_SIDE_FROM_WALL_IN, 270);
    }

    /** The far start's park (LOADING ZONE): red (12.25, 111.875, 180), blue (131.75, 32.125, 0). */
    public static Pose park(Alliance alliance) {
        return alliance.poses().of(WallSafetyLogic.FIELD_SIZE_IN - (PARK_EDGE_GAP_IN + ROBOT_HALF_LENGTH_IN),
                ZONE_FAR_EDGE_Y_IN + PARK_SIDE_GAP_IN + ROBOT_HALF_WIDTH_IN, 0);
    }

    /** The audience start's park: red (12.25, 98, 180), blue (131.75, 46, 0). */
    public static Pose audiencePark(Alliance alliance) {
        // Blue's audience start is on the far wall, so the distance is counted from y = 144
        return alliance.poses().of(WallSafetyLogic.FIELD_SIZE_IN - (PARK_EDGE_GAP_IN + ROBOT_HALF_LENGTH_IN),
                WallSafetyLogic.FIELD_SIZE_IN - AUDIENCE_PARK_FROM_START_WALL_IN, 0);
    }

    /** Control point of the audience start's park curve: red (16, 30), blue (128, 114). */
    public static Pose audienceParkControl(Alliance alliance) {
        return alliance.poses().of(AUDIENCE_PARK_CONTROL_X_IN, AUDIENCE_PARK_CONTROL_Y_IN, 0);
    }

    /** The garden: red (9.08, 9.32, -90), blue (134.92, 134.68, 90). */
    public static Pose garden(Alliance alliance) {
        return alliance.poses().of(GARDEN_X_IN, GARDEN_Y_IN, GARDEN_HEADING_DEG);
    }

    /** Control point of the curve to the garden: red (4.14, 33.81), blue (139.86, 110.19). */
    public static Pose gardenControl(Alliance alliance) {
        return alliance.poses().of(GARDEN_CONTROL_X_IN, GARDEN_CONTROL_Y_IN, 0);
    }
}
