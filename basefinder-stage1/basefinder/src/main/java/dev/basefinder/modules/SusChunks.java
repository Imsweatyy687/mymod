package dev.basefinder.modules;

import dev.basefinder.module.Category;
import dev.basefinder.module.Module;
import dev.basefinder.render.WorldDraw;
import dev.basefinder.setting.BoolSetting;
import dev.basefinder.setting.ColorSetting;
import dev.basefinder.setting.NumberSetting;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.SectionPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.phys.AABB;

/**
 * Heuristic chunk scorer. It only reads data the server already sent.
 * A flag is a reason to look, not proof that a player was there.
 */
public class SusChunks extends Module {
    private static final Set<Block> PLACED = Set.of(
            Blocks.CRAFTING_TABLE, Blocks.FURNACE, Blocks.BLAST_FURNACE, Blocks.SMOKER, Blocks.HOPPER,
            Blocks.DROPPER, Blocks.DISPENSER, Blocks.OBSERVER, Blocks.PISTON, Blocks.STICKY_PISTON,
            Blocks.REDSTONE_WIRE, Blocks.REPEATER, Blocks.COMPARATOR, Blocks.TORCH, Blocks.WALL_TORCH,
            Blocks.ENCHANTING_TABLE, Blocks.ANVIL, Blocks.BEACON, Blocks.ENDER_CHEST, Blocks.FARMLAND,
            Blocks.COBBLED_DEEPSLATE);
    private static final Set<Block> GROWTH = Set.of(
            Blocks.VINE, Blocks.CAVE_VINES, Blocks.CAVE_VINES_PLANT, Blocks.KELP, Blocks.KELP_PLANT,
            Blocks.BAMBOO, Blocks.SUGAR_CANE, Blocks.AMETHYST_CLUSTER);

    private final NumberSetting sensitivity = add(new NumberSetting("Sensitivity", 50, 0, 100, 0.5));
    private final BoolSetting light = add(new BoolSetting("Light anomalies", true));
    private final BoolSetting blocks = add(new BoolSetting("Placed blocks", true));
    private final BoolSetting growth = add(new BoolSetting("Plant growth outliers", true));
    private final BoolSetting edges = add(new BoolSetting("Chunk edge walls", true));
    private final NumberSetting radius = add(new NumberSetting("Scan radius (chunks)", 8, 1, 32, 1));
    private final NumberSetting scanMin = add(new NumberSetting("Scan min Y", -64, -64, 320, 1));
    private final NumberSetting scanMax = add(new NumberSetting("Scan max Y", 30, -64, 320, 1));
    private final BoolSetting fullHeight = add(new BoolSetting("Full height box", false));
    private final NumberSetting boxMin = add(new NumberSetting("Box min Y", -64, -64, 320, 1));
    private final NumberSetting boxMax = add(new NumberSetting("Box max Y", 30, -64, 320, 1));
    private final ColorSetting outline = add(new ColorSetting("Outline color", 0xFF4D6D));
    private final ColorSetting fill = add(new ColorSetting("Fill color", 0xFF4D6D));
    private final NumberSetting fillAlpha = add(new NumberSetting("Fill opacity", 0.12, 0, 1, 0.01));
    private final NumberSetting lineWidth = add(new NumberSetting("Line width", 2.5, 0.5, 10, 0.5));
    private final BoolSetting throughWalls = add(new BoolSetting("Through walls", true));
    private final BoolSetting notify = add(new BoolSetting("Chat alert", false));

    /** Raw counts are cached so the sensitivity slider applies instantly. */
    private record Stats(int light, int placed, int growth, int edge) {}

    private final Map<Long, Stats> stats = new HashMap<>();
    private final Set<Long> queue = new LinkedHashSet<>();
    private final Set<Long> alerted = new LinkedHashSet<>();
    private ClientLevel level;
    private String scanKey = "";
    private int ticks;

    public SusChunks() {
        super("SusChunks", "Flags chunks that look visited or altered.", Category.BASE_FINDING, Items.RECOVERY_COMPASS);
    }

    private void reset() {
        stats.clear();
        queue.clear();
        alerted.clear();
    }

    @Override protected void onEnable() { reset(); ticks = 0; }
    @Override protected void onDisable() { reset(); }

    @Override
    public void onChunkLoad(ChunkPos pos) {
        if (!isEnabled()) return;
        // Neighbours are rescanned too: the edge and light checks depend on this chunk.
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++) queue.add(ChunkPos.asLong(pos.x + dx, pos.z + dz));
    }

    @Override
    public void onChunkUnload(ChunkPos pos) {
        stats.remove(pos.toLong());
        queue.remove(pos.toLong());
    }

    @Override
    public void onTick(Minecraft mc) {
        String key = light.get() + " " + blocks.get() + growth.get() + edges.get() + scanMin.get() + scanMax.get() + radius.get();
        if (level != mc.level || !key.equals(scanKey)) {
            level = mc.level;
            scanKey = key;
            reset();
            ticks = 0;
        }
        // Refresh every 15 s to pick up block changes.
        if (ticks++ % 300 == 0) {
            ChunkPos c = mc.player.chunkPosition();
            int r = radius.asInt();
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) queue.add(ChunkPos.asLong(c.x + dx, c.z + dz));
        }
        long deadline = System.nanoTime() + 3_000_000L; // 3 ms budget per tick
        var it = queue.iterator();
        while (it.hasNext() && System.nanoTime() < deadline) {
            long packed = it.next();
            it.remove();
            ChunkPos pos = new ChunkPos(packed);
            if (pos.getChessboardDistance(mc.player.chunkPosition()) > radius.asInt()) continue;
            LevelChunk chunk = chunk(pos.x, pos.z);
            if (chunk == null) continue;
            Stats s = scan(chunk);
            stats.put(packed, s);
            if (notify.get() && !reasons(packed, s).isEmpty() && alerted.add(packed)) {
                mc.player.displayClientMessage(Component.literal(
                        "[SusChunks] Chunk " + pos.x + ", " + pos.z + ": " + String.join(", ", reasons(packed, s))), false);
            }
        }
    }

    private LevelChunk chunk(int x, int z) {
        return level.getChunkSource().getChunk(x, z, ChunkStatus.FULL, false) instanceof LevelChunk c ? c : null;
    }

    private Stats scan(LevelChunk chunk) {
        int lightHits = 0, placed = 0, grown = 0, edge = 0;
        int lo = scanMin.asInt(), hi = scanMax.asInt();
        LevelChunkSection[] sections = chunk.getSections();
        ChunkPos pos = chunk.getPos();
        for (int i = 0; i < sections.length; i++) {
            int sectionY = level.getMinSectionY() + i;
            int baseY = sectionY << 4;
            if (baseY + 15 < lo || baseY > hi) continue;
            LevelChunkSection section = sections[i];
            if (!section.hasOnlyAir() && (blocks.get() || growth.get())) {
                for (int y = 0; y < 16; y++) {
                    if (baseY + y < lo || baseY + y > hi) continue;
                    for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                            BlockState state = section.getBlockState(x, y, z);
                            if (state.isAir()) continue;
                            Block block = state.getBlock();
                            if (GROWTH.contains(block)) grown++;
                            if (PLACED.contains(block) || block instanceof ShulkerBoxBlock) placed++;
                            // Natural deepslate is always upright; sideways usually means placed.
                            else if (block == Blocks.DEEPSLATE && state.getValue(RotatedPillarBlock.AXIS).isHorizontal()) placed++;
                        }
                    }
                }
            }
            if (light.get()) lightHits += unexplainedLight(pos, sectionY, lo, hi);
            if (edges.get() && baseY < 0) edge = Math.max(edge, edgeWalls(chunk, i));
        }
        return new Stats(lightHits, blocks.get() ? placed : 0, growth.get() ? grown : 0, edge);
    }

    /** Block light with no emitter in any of the 27 surrounding sections (light travels under 16 blocks). */
    private int unexplainedLight(ChunkPos pos, int sectionY, int lo, int hi) {
        DataLayer data = level.getLightEngine().getLayerListener(LightLayer.BLOCK)
                .getDataLayerData(SectionPos.of(pos.x, sectionY, pos.z));
        if (data == null || data.isEmpty()) return 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                LevelChunk c = chunk(pos.x + dx, pos.z + dz);
                if (c == null) return 0; // cannot rule out a source
                for (int dy = -1; dy <= 1; dy++) {
                    int i = sectionY + dy - level.getMinSectionY();
                    if (i >= 0 && i < c.getSections().length
                            && c.getSections()[i].maybeHas(s -> s.getLightEmission() > 0)) return 0;
                }
            }
        }
        int hits = 0;
        for (int y = 0; y < 16; y++) {
            int worldY = (sectionY << 4) + y;
            if (worldY < lo || worldY > hi) continue;
            for (int x = 0; x < 16; x++)
                for (int z = 0; z < 16; z++) if (data.get(x, y, z) > 0) hits++;
        }
        return hits;
    }

    /** Largest count of air/solid mismatches on one 16x16 face shared with a neighbour chunk. */
    private int edgeWalls(LevelChunk chunk, int index) {
        int[][] sides = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
        int best = 0;
        for (int[] d : sides) {
            LevelChunk other = chunk(chunk.getPos().x + d[0], chunk.getPos().z + d[1]);
            if (other == null) continue;
            LevelChunkSection a = chunk.getSections()[index], b = other.getSections()[index];
            int mismatches = 0;
            for (int y = 0; y < 16; y++) {
                for (int t = 0; t < 16; t++) {
                    int ax = d[0] == 0 ? t : (d[0] < 0 ? 0 : 15);
                    int az = d[1] == 0 ? t : (d[1] < 0 ? 0 : 15);
                    int bx = d[0] == 0 ? t : 15 - ax;
                    int bz = d[1] == 0 ? t : 15 - az;
                    if (a.getBlockState(ax, y, az).isAir() != b.getBlockState(bx, y, bz).isAir()) mismatches++;
                }
            }
            best = Math.max(best, mismatches);
        }
        return best;
    }

    /** Higher sensitivity lowers each threshold and the number of signals required. */
    private List<String> reasons(long packed, Stats s) {
        double sens = sensitivity.get();
        double scale = 2.0 - 1.7 * sens / 100.0;
        int required = sens < 25 ? 3 : sens < 60 ? 2 : 1;
        List<String> out = new ArrayList<>();
        if (light.get() && s.light >= Math.ceil(24 * scale)) out.add("unexplained light");
        if (blocks.get() && s.placed >= Math.ceil(5 * scale)) out.add("placed blocks");
        if (growth.get() && s.growth >= Math.ceil(30 * scale) && s.growth > neighbourGrowth(packed) * (1 + scale)) {
            out.add("plant growth");
        }
        if (edges.get() && s.edge >= Math.ceil(56 * scale)) out.add("edge wall");
        return out.size() >= required ? out : List.of();
    }

    private double neighbourGrowth(long packed) {
        ChunkPos p = new ChunkPos(packed);
        int sum = 0, n = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                Stats s = stats.get(ChunkPos.asLong(p.x + dx, p.z + dz));
                if (s != null && (dx != 0 || dz != 0)) {
                    sum += s.growth;
                    n++;
                }
            }
        }
        return n == 0 ? 0 : (double) sum / n;
    }

    @Override
    public void onRenderWorld(Minecraft mc) {
        int min = fullHeight.get() ? mc.level.getMinY() : Math.min(boxMin.asInt(), boxMax.asInt());
        int max = fullHeight.get() ? mc.level.getMaxY() + 1 : Math.max(boxMin.asInt(), boxMax.asInt()) + 1;
        stats.forEach((packed, s) -> {
            if (reasons(packed, s).isEmpty()) return;
            ChunkPos p = new ChunkPos(packed);
            AABB box = new AABB(p.getMinBlockX(), min, p.getMinBlockZ(), p.getMinBlockX() + 16, max, p.getMinBlockZ() + 16);
            WorldDraw.box(box, outline.argb(1), (float) (double) lineWidth.get(), fill.argb(fillAlpha.get()), throughWalls.get());
        });
    }

    @Override
    public void onRenderHud(Minecraft mc, GuiGraphics g) {
        long here = mc.player.chunkPosition().toLong();
        Stats s = stats.get(here);
        if (s == null) return;
        List<String> why = reasons(here, s);
        String text = "Chunk: " + (why.isEmpty() ? "clear" : String.join(", ", why))
                + "  [L " + s.light + " | P " + s.placed + " | G " + s.growth + " | E " + s.edge + "]";
        g.drawString(mc.font, text, 4, g.guiHeight() - 12, why.isEmpty() ? 0xFFAAAAAA : outline.argb(1), true);
    }
}
