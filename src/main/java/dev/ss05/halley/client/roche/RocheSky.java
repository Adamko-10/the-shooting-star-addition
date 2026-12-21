package dev.ss05.halley.client.roche;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.RochePlan;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.render.ShaderPacks;
import dev.ss05.halley.client.render.SkyPass;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/**
 * SA-03A Roche in the land's sky, for everyone in its world (docs/2.0.0-PLAN.md): the ice world as a cold bright star that
 * grows into a world three times as wide as the Moon, lit by the real Sun (by day a whole pale world seen through the air, by
 * night a bright half), its cracks lighting from inside, pulled long toward Earth, then coming apart in a flash into a stream
 * of bright pieces that arcs across the sky and closes into a ring from horizon to horizon ({@link RocheRingBand}, with the
 * pieces on it). Where it is and how big comes from {@link RochePlan} (the previz's orbit hung in the land's sky).
 *
 * <p>Drawn inside the game's own sky drawing (compat/mixin/LevelRendererSkyMixin, where the stars are drawn), with the
 * game's textured sky shader: so it is behind the clouds and the land with or without a shader pack (a pack swaps in
 * its own sky program and keeps it in its sky). Solid where lit, so packs keep it (one pass, no glow needed).
 */
public final class RocheSky {
    static final ResourceLocation ICE = HalleyAddon.id("textures/roche/ice.png");
    static final ResourceLocation CRACKS = HalleyAddon.id("textures/roche/cracks.png");
    private static final ResourceLocation PIECE = HalleyAddon.id("textures/roche/piece.png");
    /** One soft light, 256 pixels wide: the flash, the star it is at first (art/make_roche_ring.js). */
    private static final ResourceLocation FLASH = HalleyAddon.id("textures/roche/flash.png");
    private static final ByteBufferBuilder BODY_BYTES = new ByteBufferBuilder(1 << 18);
    private static final ByteBufferBuilder CRACK_BYTES = new ByteBufferBuilder(1 << 18);
    private static final ByteBufferBuilder PIECE_BYTES = new ByteBufferBuilder(1 << 18);
    private static final ByteBufferBuilder BAND_BYTES = new ByteBufferBuilder(1 << 17);
    private static final ByteBufferBuilder LIGHT_BYTES = new ByteBufferBuilder(1 << 14);
    /** How far off (in blocks) the sky things are drawn: as the game's own sun and moon. */
    private static final double SKY = 100.0;
    private static final int LAT = 28;
    private static final int LON = 56;
    /** The pieces that make the stream and the ring, and the finer dust between them. */
    private static final int PIECES = 420;
    private static final int DUST = 900;
    private static boolean failed;
    /** Megalophobia mode: the widest it is drawn in the land's sky, as an angular radius (radians). */
    private static double cap = Math.PI;

    private RocheSky() {
    }

    /** Leaving a world: one frame that failed there must not keep every later world without the ice world and its rings. */
    static void tryAgain() {
        failed = false;
    }

    /** From inside the game's sky drawing; {@code pose}: the sky's camera turn. */
    public static void draw(Matrix4f pose, float partial, Camera camera) {
        if (failed || RocheFx.active().isEmpty() && !RocheRings.any() || !FilmView.shows(FilmView.ROCHE)) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        float fogStart = RenderSystem.getShaderFogStart();
        float[] colour = RenderSystem.getShaderColor().clone();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        boolean root = ShaderPacks.active();
        try {
            // the Sun's way from the land (the game turns its sky round the x axis with the time of day)
            double a = level.getTimeOfDay(partial) * Math.PI * 2.0;
            Vec3 sun = new Vec3(-Math.sin(a), Math.cos(a), 0.0);
            // how much of a day sky is behind it: by day its dark side is sky
            double day = Mth.clamp((sun.y + 0.15) / 0.35, 0.0, 1.0);
            Vector3f left = camera.getLeftVector();
            Vector3f up = camera.getUpVector();
            double rain = level.getRainLevel(partial);
            // its own small maps are filtered smoothly here too (they were only once a film had asked for it)
            if (!RocheFx.active().isEmpty()) {
                smooth(ICE);
                smooth(CRACKS);
            }
            for (RocheFx fx : RocheFx.active()) {
                if (fx.finished(partial) || !fx.arrival.here()) {
                    continue;
                }
                RochePlan plan = fx.plan;
                double t = fx.time(partial);
                // megalophobia mode, eased in as the film ends (the films show everything at its size)
                double small = HalleyClientConfig.megalophobia() ? 1.0 - Mth.clamp(fx.filmWeight(), 0.0F, 1.0F) : 0.0;
                cap = small > 0.5 ? Math.toRadians(5.0) : Math.PI;
                BufferBuilder body = new BufferBuilder(BODY_BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                BufferBuilder cracks = new BufferBuilder(CRACK_BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                BufferBuilder light = new BufferBuilder(LIGHT_BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                // (its own flash turns the night behind it to day for a moment: then it is lit as by day)
                double lit = Math.max(day, RocheBurst.daylight(level, partial));
                Vec3 air = lit > 0.0 && t < RochePlan.GONE ? level.getSkyColor(camera.getPosition(), partial) : Vec3.ZERO;
                body(plan, t, sun, lit, air, new SkyPass.Sky(body, pose, root), new SkyPass.Sky(cracks, pose, root));
                star(plan, t, day, new SkyPass.Sky(light, pose, root));
                if (fx.arrival.seen(RochePlan.UNRAVEL)) {
                    flash(plan, t, new SkyPass.Sky(light, pose, root));
                }
                SkyPass.drawMesh(body, ICE, false);
                SkyPass.drawMesh(cracks, CRACKS, true);
                // once its ring is handed over it is drawn from RocheRings (below), as those are: rain hides it bit by bit until then
                if (!fx.ringKept && !RocheRings.cleared(plan)) {
                    double settled = smooth((t - 1100.0) / 280.0);
                    ring(plan, t, new RocheRingBand.Look(sun, day, 0.0, (float) (1.0 - rain * settled), small, 0.0), left, up, pose, root,
                        fx.arrival.seen(RochePlan.UNRAVEL));
                }
                SkyPass.drawMesh(light, FLASH, true);
            }
            // the rings left after their strikes: thinning from the inner edge, fading at the end
            double now = level.getGameTime() + partial;
            cap = HalleyClientConfig.megalophobia() ? Math.toRadians(5.0) : Math.PI;
            for (RocheRings.Ring ring : RocheRings.active(level)) {
                if (RocheRings.drawnByStrike(ring, partial)) {
                    continue;
                }
                double thin = ring.thin((long) now);
                float keep = (float) ((1.0 - smooth((thin - 0.85) / 0.15)) * ring.shown(now) * (1.0 - rain));
                ring(ring.plan(), RochePlan.RING_KEPT, new RocheRingBand.Look(sun, day, thin * 0.9, keep,
                    HalleyClientConfig.megalophobia() ? 1.0 : 0.0, 0.0), left, up, pose, root, false);
            }
        } catch (RuntimeException | LinkageError broken) {
            failed = true;
            HalleyAddon.LOG.error("SA-03A Roche's ice world stopped drawing in the sky", broken);
        } finally {
            // as the game left it for its stars, drawn next (added light; it writes no depth in its sky)
            RenderSystem.enableCull();
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE, com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO);
            RenderSystem.setShaderColor(colour[0], colour[1], colour[2], colour[3]);
            RenderSystem.setShaderFogStart(fogStart);
        }
    }

    private static double smooth(double x) {
        double k = Mth.clamp(x, 0.0, 1.0);
        return k * k * (3.0 - 2.0 * k);
    }

    /** The ring at plan tick {@code t}: its band, then its pieces on it. {@code flash}: with the sparks of the break-up. */
    private static void ring(RochePlan plan, double t, RocheRingBand.Look look, Vector3f left, Vector3f up, Matrix4f pose, boolean root,
                             boolean flash) {
        if (HalleyClientConfig.rocheRingBand()) {
            BufferBuilder band = new BufferBuilder(BAND_BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            RocheRingBand.draw(plan, t, look, SKY, new SkyPass.Sky(band, pose, root));
            SkyPass.drawMesh(band, RocheRingBand.TEXTURE, false);
        }
        BufferBuilder pieces = new BufferBuilder(PIECE_BYTES, VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        pieces(plan, t, look, left, up, new SkyPass.Sky(pieces, pose, root), flash);
        SkyPass.drawMesh(pieces, PIECE, true);
    }

    /** A picture filtered smoothly: the small ice maps show their pixels as blocks otherwise (as RocheCosmos does in the film). */
    private static void smooth(ResourceLocation image) {
        RenderSystem.bindTexture(Minecraft.getInstance().getTextureManager().getTexture(image).getId());
        com.mojang.blaze3d.platform.GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        com.mojang.blaze3d.platform.GlStateManager._texParameter(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
    }

    // ---- The ice world. ----------------------------------------------------------------------------------------------

    /**
     * The ice world as a sphere {@link #SKY} blocks off, as wide as it looks: pulled long toward Earth, its patches
     * going one by one from its near side as it unravels; its cracks glowing blue-white from inside, added on top. By day it is
     * seen through the air: never darker than the sky ({@code air}, the sky's own colour), its shadows a soft blue.
     */
    private static void body(RochePlan plan, double t, Vec3 sun, double day, Vec3 air, VertexConsumer out, VertexConsumer glow) {
        double intact = plan.intact(t);
        if (t < RochePlan.VISIBLE || intact <= 0.001) {
            return;
        }
        Vec3 dir = plan.bodyDirection(t);
        // it shrinks as it comes apart (what is left is a smaller and smaller clump)
        double rho = SKY * Math.sin(capped(plan.angularRadius(t))) * (0.5 + 0.5 * intact);
        Vec3 centre = dir.scale(SKY);
        Vec3 axis = plan.earthward(t);
        double stretch = plan.stretch(t);
        float fade = (float) smooth((t - RochePlan.VISIBLE) / 30.0);
        float crack = (float) plan.crackGlow(t);
        // by night lit by the Sun, a little more from the land's side than the Sun alone would (it never shows as a thin sliver); by
        // day mostly from the land's side, as JuMBO is (JumboSky.body): a world over the land by day must show whole
        Vec3 light = sun.add(dir.scale(-0.35)).normalize().lerp(sun.scale(0.55).subtract(dir).normalize(), day).normalize();
        // what its dark side is by day: the sky's own colour, a touch lighter, put back up by as much as its picture darkens it
        double[] shade = {dayShade(air.x), dayShade(air.y), dayShade(air.z)};
        // its own frame: a pole across its axis, so it turns slowly
        Vec3 pole = axis.cross(new Vec3(0.0, 1.0, 0.0));
        pole = pole.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : pole.normalize();
        Vec3 east = pole.cross(axis).normalize();
        double spin = t * 0.0009;
        for (int i = 0; i < LAT; i++) {
            double lat0 = Math.PI * ((double) i / LAT - 0.5);
            double lat1 = Math.PI * ((double) (i + 1) / LAT - 0.5);
            for (int j = 0; j < LON; j++) {
                double lon0 = Math.PI * 2.0 * j / LON;
                double lon1 = Math.PI * 2.0 * (j + 1) / LON;
                Vec3 mid = unit(pole, axis, east, (lat0 + lat1) * 0.5, (lon0 + lon1) * 0.5);
                Vec3 midAt = place(centre, mid, axis, rho, stretch);
                // only the half facing the land (it is drawn over the sky, writing no depth)
                if (mid.dot(midAt) > rho * 0.02) {
                    continue;
                }
                // it comes apart patch by patch, a little sooner on the side facing Earth (whole patches go: never a hollow shell)
                float key = (float) ((1.0 - mid.dot(axis)) * 0.5 * 0.25 + plan.noise(i / 2, j / 2, 91) * 0.75);
                if (key < 1.0 - intact) {
                    continue;
                }
                double[][] corners = {{lat1, lon0}, {lat1, lon1}, {lat0, lon1}, {lat0, lon0}};
                for (double[] c : corners) {
                    Vec3 n = unit(pole, axis, east, c[0], c[1]);
                    Vec3 at = place(centre, n, axis, rho, stretch);
                    double lit = Math.max(0.0, n.dot(light));
                    double night = 0.07 + 0.93 * lit;
                    // a thin cold rim by day, so it reads as a globe and not as a hole in the blue
                    double edge = 1.0 - Math.min(1.0, Math.max(0.0, -n.dot(dir)));
                    double rim = 0.3 * edge * edge * edge;
                    double sunlit = Math.sqrt(lit);
                    float alpha = fade * (float) Mth.lerp(day, 1.0, 0.9);
                    float u = (float) (c[1] / (Math.PI * 2.0) + spin);
                    float v = (float) (c[0] / Math.PI + 0.5);
                    out.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, v)
                        .setColor(channel(Mth.lerp(day, 0.93 * night, Mth.lerp(sunlit, shade[0], 1.0) + rim * 0.8)),
                            channel(Mth.lerp(day, 0.97 * night, Mth.lerp(sunlit, shade[1], 1.0) + rim * 0.95)),
                            channel(Mth.lerp(day, night, Mth.lerp(sunlit, shade[2], 1.0) + rim)), Math.round(alpha * 255.0F));
                    if (crack > 0.01F) {
                        float g = crack * fade * (float) (0.55 + 0.45 * lit);
                        glow.addVertex((float) at.x, (float) at.y, (float) at.z).setUv(u, v)
                            .setColor(channel(0.45 * g), channel(0.85 * g), channel(1.0 * g), 255);
                    }
                }
            }
        }
    }

    /** The day shade of its dark side for one channel of the sky's colour (its picture is about 0.85 bright on average). */
    private static double dayShade(double air) {
        return Math.min(1.0, (air * 1.04 + 0.03) / 0.85);
    }

    /** An angular size under megalophobia mode's cap: eased into it, so nothing stops growing from one moment to the next. */
    private static double capped(double radius) {
        double half = cap * 0.5;
        return cap >= Math.PI || radius <= half ? radius : half + half * (1.0 - Math.exp(-(radius - half) / half));
    }

    /** A point on the unit sphere in the ice world's own frame (its pole across its axis toward Earth). */
    private static Vec3 unit(Vec3 pole, Vec3 axis, Vec3 east, double lat, double lon) {
        double c = Math.cos(lat);
        return pole.scale(Math.sin(lat)).add(axis.scale(c * Math.cos(lon))).add(east.scale(c * Math.sin(lon)));
    }

    /** Where a point of its surface is, the sphere pulled {@code stretch} times as long along its axis toward Earth. */
    private static Vec3 place(Vec3 centre, Vec3 n, Vec3 axis, double rho, double stretch) {
        return centre.add(n.add(axis.scale(n.dot(axis) * (stretch - 1.0))).scale(rho));
    }

    private static int channel(double v) {
        return Mth.clamp((int) Math.round(v * 255.0), 0, 255);
    }

    // ---- Its light: the star it is at first, and the flash of the break-up. ------------------------------------------

    /**
     * The first ten seconds it is only a point: a cold star, brighter than any other, with a glow and four short rays, that gives
     * way to the disc as that grows. By day too (it was a dark dot).
     */
    private static void star(RochePlan plan, double t, double day, VertexConsumer out) {
        double r = capped(plan.angularRadius(t));
        double wide = Math.toDegrees(r) * 2.0;
        double k = smooth((t - RochePlan.VISIBLE) / 30.0) * (1.0 - smooth((wide - 1.0) / 3.0));
        if (k <= 0.003) {
            return;
        }
        k *= Mth.lerp(day, 1.0, 0.85) * (0.92 + 0.08 * Math.sin(t * 0.9) * Math.sin(t * 0.23));
        Vec3 dir = plan.bodyDirection(t);
        double glow = SKY * (Math.toRadians(1.1) + r * 1.6);
        facing(out, dir, 0.0, glow, glow, 0.72 * k, 0.9 * k, k);
        for (int i = 0; i < 2; i++) {
            facing(out, dir, Math.PI * (0.25 + 0.5 * i), glow * 2.4, glow * 0.09, 0.6 * k, 0.8 * k, k);
        }
    }

    /**
     * The explosion's flash where it was, swelling and fading.
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion ... both 3rd person and cutscene", his click on 12-10: "2x today's on
     * screen"): {@link RochePlan#burstSkyGain} times as wide, so twice the flash he saw although Roche's own disc shrank to 0.50
     * the same day; fading longer ({@link RochePlan#burstFlash}), with a hot core. Megalophobia mode keeps the old size and fade.
     */
    private static void flash(RochePlan plan, double t, VertexConsumer out) {
        double boom = boom(plan, t);
        if (boom <= 0.003) {
            return;
        }
        double r = flashRadius(plan, t);
        Vec3 dir = plan.bodyDirection(RochePlan.UNRAVEL);
        facing(out, dir, 0.0, r, r, boom, boom, boom * 1.1);
        if (cap >= Math.PI && RochePlan.BURST_SCALE > 1.0F) {
            // brighter in the middle: a second, smaller flash added over the first
            double hot = boom * Math.min(1.0, RochePlan.burstGain(1.0) - 1.0);
            facing(out, dir, 0.0, r * 0.45, r * 0.45, hot, hot, hot);
        }
    }

    private static double boom(RochePlan plan, double t) {
        return cap < Math.PI ? plan.explosion(t) : plan.burstFlash(t);
    }

    /** The flash's half width in blocks on the sky. */
    private static double flashRadius(RochePlan plan, double t) {
        return SKY * Math.sin(capped(plan.angularRadius(t))) * (1.4 + 2.2 * smooth((t - RochePlan.UNRAVEL) / 40.0))
            * (cap < Math.PI ? 0.7 : RochePlan.burstSkyGain());
    }

    /**
     * A light on the sky at {@code dir}, facing the middle of the sky and not the camera: one as wide as the flash would lean over as
     * the player looks round. {@code turn}: how far it is turned; half its length and half its width in blocks; its colour, 0 to 1.
     */
    private static void facing(VertexConsumer out, Vec3 dir, double turn, double length, double width, double r, double g, double b) {
        // (never straight overhead: the ice world comes in at 28 degrees from there at the least)
        Vec3 level = dir.cross(new Vec3(0.0, 1.0, 0.0)).normalize();
        Vec3 rise = level.cross(dir);
        Vec3 l = level.scale(Math.cos(turn)).add(rise.scale(Math.sin(turn))).scale(length);
        Vec3 w = rise.scale(Math.cos(turn)).subtract(level.scale(Math.sin(turn))).scale(width);
        Vec3 at = dir.scale(SKY);
        double[][] corners = {{-1.0, -1.0}, {1.0, -1.0}, {1.0, 1.0}, {-1.0, 1.0}};
        for (double[] c : corners) {
            Vec3 p = at.add(l.scale(c[0])).add(w.scale(c[1]));
            out.addVertex((float) p.x, (float) p.y, (float) p.z).setUv((float) (c[0] * 0.5 + 0.5), (float) (c[1] * 0.5 + 0.5))
                .setColor(channel(r), channel(g), channel(b), 255);
        }
    }

    // ---- Its pieces: the stream and the ring. ---------------------------------------------------------------------

    /**
     * Each piece lets go of the ice world's near side at its own tick (the plates first, those going furthest round last), and is
     * carried along the sky to its place on the ring's band; fine dust fills the band in behind them. All have arrived as the
     * ring closes ({@link RochePlan#RING_CLOSED}; some were still on their way six seconds later). By day they are pale, by night
     * bright. {@code sparks}: whether the explosion's own are drawn (not for whoever came after it broke up, nor for a kept ring).
     */
    private static void pieces(RochePlan plan, double t, RocheRingBand.Look look, Vector3f left, Vector3f up, VertexConsumer out,
                               boolean sparks) {
        double gain = Mth.lerp(look.day(), 1.0, 0.5) * look.keep() * (1.0 - 0.4 * look.small());
        if (t < RochePlan.PIECES_FROM || gain <= 0.003) {
            return;
        }
        if (sparks && cap >= Math.PI && RochePlan.BURST_SCALE > 1.0F) {
            double boom = boom(plan, t);
            if (boom > 0.003) {
                sparks(plan, t, left, up, out, flashRadius(plan, t), boom);
            }
        }
        Pieces p = Pieces.of(plan);
        Vec3 sun = look.sun();
        double widest = cap >= Math.PI ? 1.0 : Math.sin(cap);
        double thrown = cap >= Math.PI ? 0.5 * RochePlan.burstGain(0.6) : 0.5;
        for (int i = 0; i < PIECES + DUST; i++) {
            // thinning: the band empties from its inner edge
            if (t < p.release[i] || p.place[i] < look.thin()) {
                continue;
            }
            boolean dust = i >= PIECES;
            double u2 = p.size[i];
            // its place on the band
            double across = (p.place[i] * 2.0 - 1.0) * RocheRingBand.HALF * (dust ? 1.0 : 0.8) * look.narrow();
            double near = Math.cos(across);
            double off = Math.sin(across);
            double a = p.cos[i] * near;
            double b = p.sin[i] * near;
            double x = p.top.x * a + p.side.x * b + p.normal.x * off;
            double y = p.top.y * a + p.side.y * b + p.normal.y * off;
            double z = p.top.z * a + p.side.z * b + p.normal.z * off;
            double k = smooth((t - p.release[i]) / p.travel[i]);
            if (k < 1.0) {
                // from a spot on the world's face when it let go; those let go near the explosion are first thrown out, then
                // pulled round into the ring
                double spread = Math.min(p.spread[i], widest) * 1.6;
                double burst = (p.release[i] >= RochePlan.UNRAVEL - 30 ? thrown : 0.15) * Math.sin(Math.PI * Math.min(1.0, k * 1.6));
                int j = i * 3;
                double ox = p.off[j];
                double oy = p.off[j + 1];
                double oz = p.off[j + 2];
                double len = Math.sqrt(ox * ox + oy * oy + oz * oz);
                double out0 = len < 1.0E-5 ? 0.0 : burst / len;
                double fx = p.from[j] + ox * spread;
                double fy = p.from[j + 1] + oy * spread;
                double fz = p.from[j + 2] + oz * spread;
                double n = (1.0 - k) / Math.sqrt(fx * fx + fy * fy + fz * fz);
                x = fx * n + x * k + ox * out0;
                y = fy * n + y * k + oy * out0;
                z = fz * n + z * k + oz * out0;
                double l = 1.0 / Math.max(1.0E-6, Math.sqrt(x * x + y * y + z * z));
                x *= l;
                y *= l;
                z *= l;
            }
            // plates are big, the rest small; dust finer still and fainter
            boolean plate = !dust && p.release[i] < RochePlan.PIECES_FROM + 40;
            double size = SKY * Math.toRadians(dust ? 0.12 + 0.1 * u2 : plate ? Mth.lerp(k, 0.9, 0.6) : 0.28 + 0.4 * u2);
            double lit = 0.45 + 0.55 * Math.max(0.0, 0.5 - 0.5 * (x * sun.x + y * sun.y + z * sun.z));
            double strength = gain * lit * (dust ? 0.35 : 0.9) * smooth((t - p.release[i]) / 8.0);
            double gold = look.gold(y);
            quad(out, x * SKY, y * SKY, z * SKY, left, up, size, channel(strength), channel(strength * (0.97 - 0.15 * gold)),
                channel(Math.min(1.0, strength * 1.05) * (1.0 - 0.35 * gold)));
        }
    }

    /**
     * What stays the same of a strike's pieces, worked out once for it (for each of 1,320 pieces, every frame, it took 0.7 ms for a
     * ring that does nothing any more): when each lets go and from where, how long it travels, its place on the band.
     */
    private static final class Pieces {
        /** By the plan itself: gone with the strike or the ring that had it. */
        private static final Map<RochePlan, Pieces> KNOWN = new WeakHashMap<>();

        /** The ring's own frame: its highest point, along it, across it (as {@link RochePlan#ringDirection}). */
        final Vec3 top;
        final Vec3 side;
        final Vec3 normal;
        final float[] cos = new float[PIECES + DUST];
        final float[] sin = new float[PIECES + DUST];
        /** Across the band, 0 at its inner edge to 1 at its outer one. */
        final float[] place = new float[PIECES + DUST];
        final float[] size = new float[PIECES + DUST];
        final float[] release = new float[PIECES + DUST];
        final float[] travel = new float[PIECES + DUST];
        /** Where the world was as it let go, three numbers each; how wide that looked; its spot on the world's face, off that. */
        final float[] from = new float[(PIECES + DUST) * 3];
        final float[] spread = new float[PIECES + DUST];
        final float[] off = new float[(PIECES + DUST) * 3];

        static Pieces of(RochePlan plan) {
            return KNOWN.computeIfAbsent(plan, Pieces::new);
        }

        private Pieces(RochePlan plan) {
            this.top = plan.ringDirection(0.0, 0.0);
            this.side = plan.ringSide();
            this.normal = this.top.cross(this.side).normalize();
            for (int i = 0; i < PIECES + DUST; i++) {
                float u0 = plan.noise(i, 41, 7);
                float u1 = plan.noise(i, 43, 9);
                float u2 = plan.noise(i, 47, 11);
                double along = (u0 * 2.0 - 1.0) * RocheRingBand.SPAN;
                double far = Math.abs(u0 * 2.0 - 1.0);
                double release = RochePlan.PIECES_FROM + (RochePlan.PIECES_TO - RochePlan.PIECES_FROM) * (0.8 * Math.pow(far, 0.8) + 0.2 * u2);
                if (i >= PIECES) {
                    release = Math.max(release, RochePlan.RING_FROM - 120.0 + 120.0 * far);
                }
                this.cos[i] = (float) Math.cos(along);
                this.sin[i] = (float) Math.sin(along);
                this.place[i] = u1;
                this.size[i] = u2;
                this.release[i] = (float) release;
                this.travel[i] = (float) Math.min(70.0 + 150.0 * far, RochePlan.RING_CLOSED - release);
                Vec3 at = plan.bodyDirection(release);
                Vec3 jitter = new Vec3(u1 - 0.5, u2 - 0.5, u0 - 0.5);
                Vec3 off = jitter.subtract(at.scale(jitter.dot(at)));
                this.spread[i] = (float) Math.sin(plan.angularRadius(release));
                put(this.from, i, at);
                put(this.off, i, off);
            }
        }

        private static void put(float[] into, int i, Vec3 v) {
            into[i * 3] = (float) v.x;
            into[i * 3 + 1] = (float) v.y;
            into[i * 3 + 2] = (float) v.z;
        }
    }

    /**
     * 2026-12-10 (Fable, Adam 12-04 "a bigger explosion", his click on 12-10: "2x"): the bigger explosion's sparks: bright
     * bits thrown out across the sky from where it broke, quick at first and slowing, gone with the flash. Only light:
     * they never join the ring (its pieces are the same as before). Only called when RochePlan.BURST_SCALE is above 1.
     * {@code reach}: the flash's half width in blocks; {@code light}: the flash's brightness, 0 to 1.
     */
    private static void sparks(RochePlan plan, double t, Vector3f left, Vector3f up, VertexConsumer out, double reach, double light) {
        double s = t - RochePlan.UNRAVEL;
        int n = Math.round(90.0F * (RochePlan.BURST_SCALE - 1.0F));
        if (n <= 0 || s <= 0.0) {
            return;
        }
        Vec3 centre = plan.bodyDirection(t);
        double gone = 1.0 - Math.exp(-s / 14.0);
        for (int i = 0; i < n; i++) {
            float u0 = plan.noise(i, 83, 13);
            float u1 = plan.noise(i, 89, 17);
            float u2 = plan.noise(i, 97, 19);
            // a way across the line of sight (the sky is a shell: there is no nearer or further)
            Vec3 way = new Vec3(u0 - 0.5, u1 - 0.5, u2 - 0.5);
            Vec3 off = way.subtract(centre.scale(way.dot(centre)));
            if (off.lengthSqr() < 1.0E-9) {
                continue;
            }
            Vec3 at = centre.scale(SKY).add(off.normalize().scale(reach * (0.2 + 0.4 * u2) * gone)).normalize().scale(SKY);
            int c = channel(light * (0.5 + 0.5 * u0));
            quad(out, at.x, at.y, at.z, left, up, SKY * Math.toRadians(0.3 + 0.4 * u1), c, c, channel(Math.min(1.0, light * 1.1)));
        }
    }

    /** A square facing the camera, {@code half} blocks to each side. */
    private static void quad(VertexConsumer out, double atX, double atY, double atZ, Vector3f left, Vector3f up, double half, int r, int g, int b) {
        float lx = (float) (left.x() * half);
        float ly = (float) (left.y() * half);
        float lz = (float) (left.z() * half);
        float ux = (float) (up.x() * half);
        float uy = (float) (up.y() * half);
        float uz = (float) (up.z() * half);
        float x = (float) atX;
        float y = (float) atY;
        float z = (float) atZ;
        out.addVertex(x - lx - ux, y - ly - uy, z - lz - uz).setUv(0.0F, 1.0F).setColor(r, g, b, 255);
        out.addVertex(x + lx - ux, y + ly - uy, z + lz - uz).setUv(1.0F, 1.0F).setColor(r, g, b, 255);
        out.addVertex(x + lx + ux, y + ly + uy, z + lz + uz).setUv(1.0F, 0.0F).setColor(r, g, b, 255);
        out.addVertex(x - lx + ux, y - ly + uy, z - lz + uz).setUv(0.0F, 0.0F).setColor(r, g, b, 255);
    }
}
