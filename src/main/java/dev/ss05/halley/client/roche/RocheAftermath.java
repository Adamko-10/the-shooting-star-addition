package dev.ss05.halley.client.roche;

import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.render.GlowBatch;
import dev.ss05.halley.client.render.Shapes;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * What goes on where SA-03A Roche's pieces came down, on a client: the blue ice in the bowls glowing and cooling, a thin mist
 * lying in them, blocks of ice floating where a piece fell in water, and the front of the frost as it runs out from the mark.
 * Looks only, called by {@link RocheRain}; what the land itself does is the server's ({@link dev.ss05.halley.RocheGround}).
 */
final class RocheAftermath {
    /** How long a bowl's ice glows, and how much of it is drawn at most (a small bowl's, the main one's). */
    private static final double GLOWS = 200.0;
    private static final int VEINS = 48;
    private static final int MAIN_VEINS = 170;
    /** When a bowl is looked over for its blue ice, in ticks after the landing: again and again, as it is cut over some time. */
    private static final int[] LOOKS = {10, 30, 70};
    /** The glow is seen this far, fading from the first to the second. */
    private static final double NEAR = 260.0;
    private static final double FAR = 340.0;
    private static final int HOT_ICE = 0xE6F6FF;
    private static final int COLD_ICE = 0x3F9CFF;

    private final RocheRain rain;
    private final RocheFx fx;
    private final RochePlan plan;
    /** For each landing by its index: where blue ice lies open in its bowl (null: not looked yet). */
    private final List<Vec3>[] veins;
    private int before = Integer.MIN_VALUE;

    @SuppressWarnings("unchecked")
    RocheAftermath(RocheRain rain, RocheFx fx) {
        this.rain = rain;
        this.fx = fx;
        this.plan = fx.plan;
        this.veins = new List[this.plan.impacts().size()];
    }

    void tick(ClientLevel level, int t) {
        int from = this.before == Integer.MIN_VALUE ? t - 1 : this.before;
        this.before = t;
        Vec3 camera = RocheRain.camera();
        for (RochePlan.Impact c : this.plan.impacts()) {
            if (t <= c.tick() || !this.plan.digs(c)) {
                continue;
            }
            for (int look : LOOKS) {
                if (from < c.tick() + look && c.tick() + look <= t && camera.distanceTo(c.at()) < FAR + 60.0) {
                    this.veins[c.index()] = this.look(level, c);
                    break;
                }
            }
        }
        // (nothing moves in the hush)
        if (t < RochePlan.HUSH || t >= RochePlan.IMPACT) {
            this.mist(level, camera, t);
        }
        this.frostDust(level, camera, t);
    }

    // ---- The ice glowing in the bowls. -------------------------------------------------------------------------------

    /** Where blue ice lies open in this bowl now: the land itself is asked, so the glow is always in the cracks that are there. */
    private List<Vec3> look(ClientLevel level, RochePlan.Impact c) {
        List<Vec3> found = new ArrayList<>();
        int most = c.main() ? MAIN_VEINS : VEINS;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < most * 8 && found.size() < most; i++) {
            double a = this.plan.noise(c.index(), i, 81) * Math.PI * 2.0;
            double d = Math.sqrt(this.plan.noise(c.index(), i, 83)) * c.radius() * 0.92;
            int x = Mth.floor(c.x() + Math.cos(a) * d);
            int z = Mth.floor(c.z() + Math.sin(a) * d);
            if (!level.hasChunk(x >> 4, z >> 4)) {
                continue;
            }
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
            if (level.getBlockState(at.set(x, y - 1, z)).is(Blocks.BLUE_ICE)) {
                found.add(new Vec3(x + 0.5, y + 0.12, z + 0.5));
            }
        }
        return found;
    }

    void render(GlowBatch world, ClientLevel level, float t) {
        // dark through the hush and the main hit, as all of the rain's light, then back
        float calm = t < RochePlan.HUSH ? 1.0F : t < RochePlan.IMPACT + 15 ? RocheRain.hushed(0, t)
            : (float) Mth.clamp((t - RochePlan.IMPACT - 15.0) / 20.0, 0.0, 1.0);
        for (RochePlan.Impact c : this.plan.impacts()) {
            List<Vec3> ice = this.veins[c.index()];
            double since = t - c.tick();
            if (ice == null || calm <= 0.0F || since < LOOKS[0] || since > GLOWS) {
                continue;
            }
            double away = world.camera().distanceTo(c.at()) - c.radius();
            float k = (float) (Math.pow(1.0 - since / GLOWS, 1.3) * Mth.clamp((since - LOOKS[0]) / 12.0, 0.0, 1.0)
                * Mth.clamp((FAR - away) / (FAR - NEAR), 0.0, 1.0)) * calm;
            if (k <= 0.004F) {
                continue;
            }
            int rgb = RocheStones.blend(HOT_ICE, COLD_ICE, (float) Math.min(1.0, since / 90.0));
            for (int i = 0; i < ice.size(); i++) {
                // each its own slow flicker, like embers
                float s = (float) (0.75 + 0.25 * Math.sin(t * 0.13 + i * 2.4));
                world.flat(ice.get(i), RocheRain.EAST, 1.9, 1.9, Shapes.GLOW, Shapes.HAZE, rgb, 0.6F * k * s);
            }
        }
        this.front(world, level, t);
    }

    // ---- Mist in the bowls, steam off the water. ---------------------------------------------------------------------

    private void mist(ClientLevel level, Vec3 camera, int t) {
        if (this.fx.beat(8) < 0) {
            return;
        }
        for (RochePlan.Impact c : this.plan.impacts()) {
            int since = t - c.tick();
            if (since <= 0 || since >= 300 || camera.distanceTo(c.at()) > RocheRain.SEEN + c.radius()) {
                continue;
            }
            float k = 1.0F - since / 300.0F;
            if (c.water()) {
                if (since < 160) {
                    this.rain.dust(level, c.at().add(this.rain.gauss(c.radius() * 0.35), 0.4, this.rain.gauss(c.radius() * 0.35)),
                        (float) (3.0 + c.radius() * 0.1), 0.16F * k, 50, this.rain.gauss(0.03), 0.16, this.rain.gauss(0.03), 0.0);
                }
            } else if (this.plan.digs(c)) {
                // cold, so it lies in the bowl and creeps; only in its first seconds does some of it still rise
                for (int i = 0; i < this.rain.count(c.main() ? 3 : 1); i++) {
                    double a = this.rain.next() * Math.PI * 2.0;
                    double q = Math.sqrt(this.rain.next()) * 0.7;
                    Vec3 p = c.at().add(Math.cos(a) * q * c.radius(), 1.4 - c.depth() * (1.0 - q * q), Math.sin(a) * q * c.radius());
                    this.rain.dust(level, p, (float) (4.0 + c.radius() * 0.14), 0.15F * (0.4F + 0.6F * k), 80, this.rain.gauss(0.03),
                        since < 80 ? 0.09 : 0.004, this.rain.gauss(0.03), 0.0);
                }
            }
        }
    }

    // ---- Ice floating where a piece fell in water. --------------------------------------------------------------------

    /** Blocks of the piece's ice bobbing up out of the water a second after it went in, and melting away some 20 s later. */
    void floes(RocheStones out, ClientLevel level, Vec3 eye, float t) {
        for (RochePlan.Impact c : this.plan.impacts()) {
            double since = t - c.tick();
            if (!c.water() || c.main() || since < 14.0 || since > 440.0 || eye.distanceTo(c.at()) > 220.0) {
                continue;
            }
            int n = (int) Math.min(11.0, 4.0 + c.radius() * 0.2);
            double up = RocheRain.smooth((since - 14.0) / 18.0) - RocheRain.smooth((since - 360.0) / 80.0);
            for (int i = 0; i < n; i++) {
                double a = this.plan.noise(c.index(), i, 91) * Math.PI * 2.0;
                double d = c.radius() * (0.15 + 0.65 * this.plan.noise(c.index(), i, 93)) + since * 0.006;
                // only where there is water under it, or the ice it froze to (a river's banks are nearer than that)
                BlockState under = level.getBlockState(BlockPos.containing(c.x() + Math.cos(a) * d, c.y() - 0.5, c.z() + Math.sin(a) * d));
                if (!under.getFluidState().is(FluidTags.WATER) && !under.is(BlockTags.ICE)) {
                    continue;
                }
                double size = 0.7 + 1.7 * this.plan.noise(c.index(), i, 95);
                double bob = 0.14 * Math.sin(t * 0.11 + i * 1.7);
                // (its height is the first air over the water: the surface is a little under it)
                out.boulder(c.index() * 16 + i, 0.0, 0.0, new Vec3(c.x() + Math.cos(a) * d, c.y() - 0.1 - size * 0.3 + bob - (1.0 - up) * size * 1.3,
                    c.z() + Math.sin(a) * d), size, Vec3.ZERO, 0.0F);
            }
        }
    }

    // ---- The frost's front. ------------------------------------------------------------------------------------------

    /** How fast the frost runs out at {@code t}, in blocks a tick; 0 while it stands, and for a jump that is no running at all. */
    private double frostSpeed(double t) {
        double step = this.plan.ground.frostReach(t) - this.plan.ground.frostReach(t - 2.0);
        return step > this.plan.params.frostRadius() * 0.2 ? 0.0 : Math.max(0.0, step * 0.5);
    }

    /** How strongly its front is seen: with its speed (so it comes in surges), fading over its last blocks. */
    private float frostShown(double t) {
        double reach = this.plan.ground.frostReach(t);
        if (t < RochePlan.FROST[0] || reach < this.plan.params.mainRadius() || !this.fx.arrival.seen(RochePlan.FROST[0])) {
            return 0.0F;
        }
        return (float) (Math.min(1.0, this.frostSpeed(t) / 1.2) * (1.0 - RocheRain.smooth((reach / this.plan.params.frostRadius() - 0.9) / 0.1)));
    }

    /** A low wall of icy air at the frost's edge: the ground turns white right behind it. */
    private void front(GlowBatch world, ClientLevel level, float t) {
        float shown = this.frostShown(t);
        if (shown > 0.004F) {
            Vec3 mark = this.plan.target;
            // (a piece of it every twelve blocks or so, or at a higher power it would cut through the hills)
            double reach = this.plan.ground.frostReach(t);
            int segments = Mth.clamp((int) (reach * Math.PI * 2.0 / 12.0), 96, 384);
            GroundWall.draw(world, level, mark.x, mark.z, reach, 6.0, segments, RocheRain.ICE, 0.6F * shown);
        }
    }

    /** Snow and ice dust carried along with it, on the camera's side. */
    private void frostDust(ClientLevel level, Vec3 camera, int t) {
        float shown = this.frostShown(t);
        if (shown <= 0.05F) {
            return;
        }
        Vec3 mark = this.plan.target;
        double reach = this.plan.ground.frostReach(t);
        double facing = Math.atan2(camera.z - mark.z, camera.x - mark.x);
        double speed = Math.min(1.6, this.frostSpeed(t));
        for (int i = 0; i < this.rain.count(Math.round(14 * shown)); i++) {
            double a = facing + this.rain.gauss(Math.min(1.2, 70.0 / reach));
            double x = mark.x + Math.cos(a) * reach;
            double z = mark.z + Math.sin(a) * reach;
            double y = GroundWall.ground(level, x, z);
            if (Double.isNaN(y)) {
                continue;
            }
            if (i % 3 == 0) {
                this.rain.dust(level, new Vec3(x, y + 0.8, z), 4.0F, 0.2F, 30, Math.cos(a) * speed, 0.03, Math.sin(a) * speed, 0.0);
            } else {
                this.rain.particle(level, ParticleTypes.SNOWFLAKE, new Vec3(x, y + 0.4 + this.rain.next() * 3.0, z), Math.cos(a) * speed * 0.6,
                    0.08, Math.sin(a) * speed * 0.6);
            }
        }
    }
}
