package dev.basefinder.render;

import net.minecraft.gizmos.GizmoProperties;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Thin wrapper over vanilla gizmos. Call only from Module#onRenderWorld. */
public final class WorldDraw {
    public static void box(AABB box, int stroke, float width, int fill, boolean throughWalls) {
        GizmoStyle style = (fill >>> 24) == 0
                ? GizmoStyle.stroke(stroke, width)
                : GizmoStyle.strokeAndFill(stroke, width, fill);
        onTop(Gizmos.cuboid(box, style), throughWalls);
    }

    public static void line(Vec3 from, Vec3 to, int color, float width, boolean throughWalls) {
        onTop(Gizmos.line(from, to, color, width), throughWalls);
    }

    private static void onTop(GizmoProperties gizmo, boolean throughWalls) {
        if (throughWalls) gizmo.setAlwaysOnTop();
    }
}
