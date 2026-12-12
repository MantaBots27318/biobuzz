package org.firstinspires.ftc.teamcode.robot;

import com.qualcomm.hardware.lynx.LynxModule;
import com.qualcomm.robotcore.hardware.HardwareMap;

import java.util.List;

/**
 * Holds the hubs so an OpMode can clear their bulk cache without touching the hardwareMap. Needed in INIT only:
 * the scheduler does not run then, so nobody else clears the cache (the readings would freeze).
 */
public class BulkCache {
    private final List<LynxModule> hubs;

    public BulkCache(HardwareMap hardwareMap) {
        hubs = hardwareMap.getAll(LynxModule.class);
    }

    public void clear() {
        for (LynxModule hub : hubs) hub.clearBulkCache();
    }
}
