package dev.e404.engineering.core;

import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.util.BoundingBox;

public final class Collisions {
    private Collisions() {}

    /** True if the box overlaps any solid block (or leaves the loaded world / world limits). */
    public static boolean hit(World w, BoundingBox bb) {
        int x0 = (int) Math.floor(bb.getMinX()), x1 = (int) Math.floor(bb.getMaxX());
        int y0 = (int) Math.floor(bb.getMinY()), y1 = (int) Math.floor(bb.getMaxY());
        int z0 = (int) Math.floor(bb.getMinZ()), z1 = (int) Math.floor(bb.getMaxZ());
        if (y0 < w.getMinHeight()) return true;
        if (y1 >= w.getMaxHeight()) return true;
        for (int x = x0; x <= x1; x++)
            for (int z = z0; z <= z1; z++) {
                if (!w.isChunkLoaded(x >> 4, z >> 4)) return true;
                for (int y = y0; y <= y1; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (b.isPassable()) continue;
                    for (BoundingBox s : b.getCollisionShape().getBoundingBoxes())
                        if (bb.overlaps(s.clone().shift(x, y, z))) return true;
                }
            }
        return false;
    }

    public static BoundingBox box(double x, double y, double z, double hw, double h) {
        return new BoundingBox(x - hw, y, z - hw, x + hw, y + h, z + hw);
    }
}
