package dev.ss05.halley.client.jumbo;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.JumboPass;
import dev.ss05.halley.JumboPlan;
import dev.ss05.halley.JumboState;
import dev.ss05.halley.client.FilmView;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.render.ShaderPacks;
import dev.ss05.halley.client.render.SkyPass;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * SA-03B JuMBO in the land's sky, for everyone in the world (docs/2.0.0-PLAN.md; the previz's "JuMBO, part 1" table):
 * a small banded disc low in the west that climbs and grows until it is 49 degrees wide, its bands sliding at their own
 * speeds, four small moons going round it, its night side glowing dull red with lightning. At the TIME LOCK it stops:
 * bands, moons and bolts held, its colour drained to blue-grey. When it is let pass it thaws and drifts away overhead,
 * shrinking to a point. Where it is comes from {@link JumboPlan} alone, so players who join while it is held see it too.
 *
 * <p>Drawn inside the game's own sky drawing, as Roche's ice world is (compat/mixin/LevelRendererSkyMixin): behind the
 * clouds and the land with or without a shader pack.
 */
public final class JumboSky {
    private static final ResourceLocation BODY = HalleyAddon.id("textures/jumbo/body.png");
    private static final ResourceLocation FROZEN = HalleyAddon.id("textures/jumbo/frozen.png");
    private static final ResourceLocation STORMS = HalleyAddon.id("textures/jumbo/storms.png");
    private static final ResourceLocation MOON = HalleyAddon.id("textures/jumbo/moon.png");
    private static final ResourceLocation MARK = HalleyAddon.id("textures/jumbo/mark.png");
    private static final ResourceLocation WHITE = HalleyAddon.id("textures/jumbo/white.png");
    /** Luna's own surface: the flung moon's, as the film's moons have it (JumboCosmos.MOON). */
    private static final ResourceLocation LUNA = HalleyAddon.id("textures/luna/surface.png");
    /** Megalophobia mode: nothing of JuMBO's wider than this in the land's sky, in degrees. */
    private static final double MEGALO_WIDTH = 10.0;
    private static final BufferBuilder FLUNG_BUILDER = new BufferBuilder(1 << 16);
    private static final BufferBuilder LINE_BUILDER = new BufferBuilder(1 << 16);
    private static final BufferBuilder BODY_BUILDER = new BufferBuilder(1 << 18);
    private static final BufferBuilder GLOW_BUILDER = new BufferBuilder(1 << 18);
    private static final BufferBuilder MOON_BUILDER = new BufferBuilder(1 << 14);
    private static final BufferBuilder MARK_BUILDER = new BufferBuilder(1 << 15);
    private static final double SKY = 100.0;
    private static final int LAT = 32;
    private static final int LON = 64;
    private static boolean failed;

    private JumboSky() {
    }

    /** Where JuMBO stands in the sky this frame, or null when there is none to draw. */
    private record Look(double t, Vec3 dir, double width, boolean frozen, float fade) {
    }

    private static Look look(float partial) {
        int phase = JumboState.skyPhase();
        if (phase == JumboState.HELD) {
            return new Look(JumboPlan.LOCK, JumboPlan.direction(JumboPlan.LOCK), JumboPlan.width(JumboPlan.LOCK), true, 1.0F);
        }
        if (JumboState.pushed() && phase == JumboState.PASSING) {
            // 2026-12-16 (Fable, L1; Adam's pick "Pushed away fast"): it stands until the push, then goes fast, with a slow
            // tail down to its set (JumboPass); its own motion starts again as its time comes back
            double since = JumboState.sincePass();
            if (since >= JumboPlan.DRIFT) {
                return null;
            }
            float fade = (float) Mth.clamp((JumboPass.altitude(since) + 6.0) / 8.0, 0.0, 1.0);
            return new Look(JumboPlan.LOCK + JumboPass.motion(since), JumboPass.direction(since), JumboPass.width(since),
                JumboPass.thawed(since) <= 0.0, fade);
        }
        if (phase == JumboState.PASSING) {
            double since = JumboState.sincePass();
            double d = Mth.clamp(since / JumboPlan.DRIFT, 0.0, 1.0);
            if (d >= 1.0) {
                return null;
            }
            // 2.0.0 (Adam: "letting jumbo pass should make it slowly go around the earth"): it goes on round the Earth,
            // sliding down the sky to the west and setting below the horizon, a little smaller as it pulls away
            double ease = d * d * (3.0 - 2.0 * d);
            double alt = Math.toRadians(Mth.lerp(ease, JumboPlan.altitude(JumboPlan.LOCK), -14.0));
            Vec3 lock = JumboPlan.direction(JumboPlan.LOCK);
            double flat = Math.hypot(lock.x, lock.z);
            double turn = Math.toRadians(10.0 * ease);
            double ax = lock.x / flat * Math.cos(turn) - lock.z / flat * Math.sin(turn);
            double az = lock.x / flat * Math.sin(turn) + lock.z / flat * Math.cos(turn);
            Vec3 dir = new Vec3(ax * Math.cos(alt), Math.sin(alt), az * Math.cos(alt));
            double width = JumboPlan.width(JumboPlan.LOCK) * (1.0 - 0.3 * ease);
            // gone once it is under the horizon
            float fade = (float) Mth.clamp((Math.toDegrees(alt) + 6.0) / 8.0, 0.0, 1.0);
            return new Look(JumboPlan.LOCK + since, dir, width, since < JumboPlan.THAW, fade);
        }
        if (JumboState.phase() != JumboState.NONE) {
            // held or passing in another world: not in this sky (Codex C25)
            return null;
        }
        JumboFx fx = JumboFx.current();
        if (fx == null || fx.finished(partial)) {
            return null;
        }
        double t = fx.time(partial);
        if (t < JumboPlan.VISIBLE) {
            return null;
        }
        // past the lock, before the server says so: hold it as it stopped
        double at = Math.min(t, JumboPlan.LOCK);
        float fade = (float) Mth.clamp((t - JumboPlan.VISIBLE) / 30.0, 0.0, 1.0);
        return new Look(at, JumboPlan.direction(at), JumboPlan.width(at), t >= JumboPlan.LOCK, fade);
    }

    /** From inside the game's sky drawing; {@code pose}: the sky's camera turn. */
    public static void draw(Matrix4f pose, float partial, Camera camera) {
        if (failed || !FilmView.shows(FilmView.JUMBO)) {
            return;
        }
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null || level.dimensionType().hasCeiling() || level.dimensionType().hasFixedTime()) {
            return;
        }
        Look look = look(partial);
        if (look == null) {
            return;
        }
        // megalophobia mode: never wider than about 10 degrees in the land's sky
        if (HalleyClientConfig.megalophobia() && look.width() > MEGALO_WIDTH) {
            look = new Look(look.t(), look.dir(), MEGALO_WIDTH, look.frozen(), look.fade());
        }
        float fogStart = RenderSystem.getShaderFogStart();
        float[] colour = RenderSystem.getShaderColor().clone();
        RenderSystem.setShaderFogStart(Float.MAX_VALUE);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        boolean root = ShaderPacks.active();
        try {
            double a = level.getTimeOfDay(partial) * Math.PI * 2.0;
            Vec3 sun = new Vec3(-Math.sin(a), Math.cos(a), 0.0);
            double day = Mth.clamp((sun.y + 0.15) / 0.35, 0.0, 1.0);
            BufferBuilder body = BODY_BUILDER;
            body.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            BufferBuilder glow = GLOW_BUILDER;
            glow.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            BufferBuilder moons = MOON_BUILDER;
            moons.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            body(look, sun, day, new SkyPass.Sky(body, pose, root), new SkyPass.Sky(glow, pose, root));
            moons(look, sun, day, camera.getLeftVector(), camera.getUpVector(), new SkyPass.Sky(moons, pose, root));
            SkyPass.drawMesh(body, look.frozen() ? FROZEN : BODY, false);
            // 2026-12-16 (Fable, L1): as it thaws its frozen face fades off it (it used to change in one tick)
            double thaw = JumboState.pushed() ? JumboPass.thawed(JumboState.sincePass()) : 1.0;
            if (thaw > 0.0 && thaw < 1.0) {
                BufferBuilder cold = BODY_BUILDER;
                cold.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                BufferBuilder unlit = FLUNG_BUILDER;
                unlit.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                body(new Look(look.t(), look.dir(), look.width(), true, look.fade() * (float) (1.0 - thaw)), sun, day,
                    new SkyPass.Sky(cold, pose, root), new SkyPass.Sky(unlit, pose, root));
                SkyPass.drawMesh(cold, FROZEN, false);
                BufferBuilder.RenderedBuffer left = unlit.endOrDiscardIfEmpty();
                if (left != null) {
                    left.release();
                }
            }
            SkyPass.drawMesh(glow, STORMS, true);
            SkyPass.drawMesh(moons, MOON, false);
            // the rework (2026-12-03): one of its moons flung past, close over the land
            JumboFx fx = JumboFx.current();
            double[] size = new double[1];
            Vec3 flungDir = fx != null && JumboState.skyPhase() == JumboState.NONE ? dev.ss05.halley.JumboWeather.flungMoon(fx.time(partial), size) : null;
            if (flungDir != null) {
                // 2026-12-18 (Fable, round 5; Adam: "make the moon flinging past earth visible in both no cutscene and
                // cutscene"): the film moons' look (Luna's surface, lit by the Sun, a cold rim) instead of the flat 16 x 16
                // disc, and a soft ring of light round it, added, so it shows through the storm's dust; megalophobia mode
                // caps it as it caps JuMBO
                double wide = HalleyClientConfig.megalophobia() ? Math.min(size[0], MEGALO_WIDTH) : size[0];
                BufferBuilder halo = LINE_BUILDER;
                halo.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                halo(flungDir, wide, day, new SkyPass.Sky(halo, pose, root));
                SkyPass.drawMesh(halo, WHITE, true);
                BufferBuilder flung = FLUNG_BUILDER;
                flung.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                flung(flungDir, wide, sun, day, new SkyPass.Sky(flung, pose, root));
                SkyPass.drawMesh(flung, LUNA, false);
            }
            // 2.0.0 (Adam: "there should be an indicator that the remote froze jumbo"): a ring of frozen clock marks round
            // it while it is held, breaking up as it thaws
            float held = JumboState.skyPhase() == JumboState.HELD ? 1.0F
                : JumboState.skyPhase() == JumboState.PASSING ? (float) Math.max(0.0, 1.0 - JumboState.sincePass() / JumboPlan.THAW) : 0.0F;
            // the rework (2026-12-03, Adam: "the day/night line frozen across the sky while held"): with Earth's spin
            // stopped, the line between day and night stands still across the sky, the night half of it darker
            // not with a shader pack (2026-12-04, his screenshot with Complementary: the pack drew it as a band of big flat
            // orange and purple triangles round the sky, the night half under it dark grey)
            if (held > 0.01F && !root) {
                BufferBuilder line = LINE_BUILDER;
                line.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                terminator(sun, held, new SkyPass.Sky(line, pose, root));
                SkyPass.drawMesh(line, WHITE, false);
            }
            if (JumboState.pushed()) {
                // 2026-12-16 (Fable, L1): the marks stay, run round faster and faster, and are blown off it by the push
                held = (float) (1.0 - JumboPass.blown(JumboState.sincePass()));
            }
            if (held > 0.01F) {
                BufferBuilder marks = MARK_BUILDER;
                marks.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                ring(look, held, partial, new SkyPass.Sky(marks, pose, root));
                SkyPass.drawMesh(marks, MARK, true);
            }
        } catch (RuntimeException | LinkageError broken) {
            for (BufferBuilder b : new BufferBuilder[]{BODY_BUILDER, GLOW_BUILDER, MOON_BUILDER, FLUNG_BUILDER, LINE_BUILDER, MARK_BUILDER}) {
                if (b.building()) {
                    b.end().release();
                }
            }
            failed = true;
            HalleyAddon.LOG.error("SA-03B JuMBO stopped drawing in the sky", broken);
        } finally {
            RenderSystem.enableCull();
            RenderSystem.enableBlend();
            RenderSystem.blendFuncSeparate(com.mojang.blaze3d.platform.GlStateManager.SourceFactor.SRC_ALPHA,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ONE, com.mojang.blaze3d.platform.GlStateManager.SourceFactor.ONE,
                com.mojang.blaze3d.platform.GlStateManager.DestFactor.ZERO);
            RenderSystem.setShaderColor(colour[0], colour[1], colour[2], colour[3]);
            RenderSystem.setShaderFogStart(fogStart);
        }
    }

    /**
     * The flung moon: a sphere with Luna's surface, lit by the Sun, its limb rimmed in cold light (the look of the film's
     * moons, proxima_space's lit body), its dark side a dim but whole disc (it used to fade to a third by day, and was lost in
     * the dust). 2026-12-18 (Fable, round 5): was moon.png on a 14 x 28 sphere.
     */
    private static void flung(Vec3 dir, double widthDeg, Vec3 sun, double day, VertexConsumer out) {
        double rho = SKY * Math.sin(Math.toRadians(widthDeg * 0.5));
        Vec3 centre = dir.scale(SKY);
        Vec3 a = dir.cross(new Vec3(0.0, 1.0, 0.0));
        a = a.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : a.normalize();
        Vec3 b = a.cross(dir).normalize();
        int lat = 18;
        int lon = 36;
        for (int i = 0; i < lat; i++) {
            for (int j = 0; j < lon; j++) {
                double[][] corners = {{i + 1, j}, {i + 1, j + 1}, {i, j + 1}, {i, j}};
                Vec3 mid = sphere(a, b, dir, Math.PI * ((i + 0.5) / lat - 0.5), Math.PI * 2.0 * (j + 0.5) / lon);
                if (mid.dot(dir) > 0.05) {
                    continue;
                }
                for (double[] c : corners) {
                    double la = Math.PI * (c[0] / lat - 0.5);
                    double lo = Math.PI * 2.0 * c[1] / lon;
                    Vec3 n = sphere(a, b, dir, la, lo);
                    Vec3 at = centre.add(n.scale(rho));
                    double lit = Math.max(0.0, n.dot(sun));
                    // the limb: 0 where it faces the land straight on, 1 at its edge
                    double edge = 1.0 - Math.min(1.0, Math.max(0.0, -n.dot(dir)));
                    double rim = edge * edge * edge;
                    double bright = 0.14 + 0.12 * day + (0.86 - 0.12 * day) * lit;
                    float alpha = (float) Mth.lerp(day, 1.0, Mth.clamp(0.85 + lit * 2.6, 0.0, 1.0));
                    // the image's north (its top row) at the sphere's top
                    out.vertex(at.x, at.y, at.z).uv((float) (c[1] / lon), (float) (1.0 - c[0] / lat))
                        .color(channel(bright + 0.28 * rim), channel(bright + 0.36 * rim), channel(bright + 0.5 * rim),
                            Math.round(alpha * 255.0F)).endVertex();
                }
            }
        }
    }

    /**
     * The flung moon's soft ring of light (2026-12-18, Fable, round 5): from its limb out to 1.8 of its radius, pale cold
     * white fading to nothing, drawn added, so it reads as a bright patch through the storm's brown dust where the dim
     * disc alone would not. Stronger by night (by day the sky's own light washes it); just under the disc (it is drawn first).
     */
    private static void halo(Vec3 dir, double widthDeg, double day, VertexConsumer out) {
        double rho = SKY * Math.sin(Math.toRadians(widthDeg * 0.5));
        Vec3 centre = dir.scale(SKY);
        Vec3 a = dir.cross(new Vec3(0.0, 1.0, 0.0));
        a = a.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : a.normalize();
        Vec3 b = a.cross(dir).normalize();
        // radius (in the moon's radii) and strength of each ring of the halo: bright at the limb, gone at 1.8
        double[] at = {0.96, 1.08, 1.3, 1.8};
        double[] strength = {0.42, 0.3, 0.12, 0.0};
        double gain = 0.55 + 0.45 * (1.0 - day);
        int steps = 48;
        for (int r = 0; r < at.length - 1; r++) {
            for (int i = 0; i < steps; i++) {
                double p0 = Math.PI * 2.0 * i / steps;
                double p1 = Math.PI * 2.0 * (i + 1) / steps;
                double[][] corners = {{p0, r}, {p1, r}, {p1, r + 1}, {p0, r + 1}};
                for (double[] c : corners) {
                    int k = (int) c[1];
                    Vec3 pt = centre.add(a.scale(Math.cos(c[0]) * rho * at[k])).add(b.scale(Math.sin(c[0]) * rho * at[k]));
                    out.vertex(pt.x, pt.y, pt.z).uv(0.5F, 0.5F)
                        .color(0xD8, 0xE6, 0xFF, Math.round((float) (strength[k] * gain) * 255.0F)).endVertex();
                }
            }
        }
    }

    private static Vec3 sphere(Vec3 a, Vec3 b, Vec3 c, double lat, double lon) {
        double cl = Math.cos(lat);
        return b.scale(Math.sin(lat)).add(a.scale(cl * Math.cos(lon))).add(c.scale(cl * Math.sin(lon)));
    }

    /**
     * The frozen day/night line: the great circle 90 degrees from the Sun, a warm band of twilight along it, and the whole
     * night half of the sky beyond it a shade darker.
     */
    private static void terminator(Vec3 sun, float held, VertexConsumer out) {
        Vec3 u = sun.cross(new Vec3(0.0, 0.0, 1.0));
        u = u.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : u.normalize();
        Vec3 v = sun.cross(u).normalize();
        // across the line, from the day side (+) into the night (-): angle in degrees, colour, alpha
        double[] at = {5.0, 1.0, -2.5, -9.0, -30.0, -90.0};
        int[] rgb = {0xFFB27A, 0xFF8A62, 0x5A3E78, 0x1A2040, 0x141A36, 0x10142C};
        float[] alpha = {0.0F, 0.5F, 0.42F, 0.3F, 0.26F, 0.26F};
        int steps = 72;
        for (int b = 0; b < at.length - 1; b++) {
            for (int i = 0; i < steps; i++) {
                double p0 = Math.PI * 2.0 * i / steps;
                double p1 = Math.PI * 2.0 * (i + 1) / steps;
                double[][] corners = {{p0, b}, {p1, b}, {p1, b + 1}, {p0, b + 1}};
                for (double[] c : corners) {
                    int k = (int) c[1];
                    double d = Math.toRadians(at[k]);
                    Vec3 ring = u.scale(Math.cos(c[0])).add(v.scale(Math.sin(c[0])));
                    Vec3 pt = ring.scale(Math.cos(d)).add(sun.scale(Math.sin(d))).scale(SKY);
                    out.vertex(pt.x, pt.y, pt.z).uv(0.5F, 0.5F)
                        .color(rgb[k] >> 16 & 0xFF, rgb[k] >> 8 & 0xFF, rgb[k] & 0xFF, Math.round(alpha[k] * held * 255.0F)).endVertex();
                }
            }
        }
    }

    /**
     * The time lock's ring: 60 clock marks round its rim (every fifth a long one), a thin pale circle, the marks breathing
     * slowly; scattering outward as it thaws ({@code held} 1 to 0).
     */
    private static void ring(Look look, float held, float partial, VertexConsumer out) {
        double rho = SKY * Math.sin(Math.toRadians(look.width() * 0.5));
        Vec3 centre = look.dir().scale(SKY);
        Vec3[] f = frame(look.dir());
        double now = (Minecraft.getInstance().level == null ? 0.0 : Minecraft.getInstance().level.getGameTime()) + partial;
        double breathe = 0.75 + 0.25 * Math.sin(now * 0.08);
        boolean pushed = JumboState.pushed();
        double since = pushed ? JumboState.sincePass() : 0.0;
        double scatter = 1.0 + (1.0 - held) * (pushed ? 1.8 : 0.35);
        int head = pushed ? JumboPass.steps(since) : 0;
        float blur = pushed ? (float) JumboPass.blur(since) : 0.0F;
        for (int i = 0; i < 60; i++) {
            double a = Math.PI * 2.0 * i / 60.0;
            Vec3 radial = f[0].scale(Math.cos(a)).add(f[2].scale(Math.sin(a)));
            Vec3 tangent = f[0].scale(-Math.sin(a)).add(f[2].scale(Math.cos(a)));
            boolean hour = i % 5 == 0;
            double len = rho * (hour ? 0.11 : 0.05);
            double wide = rho * (hour ? 0.016 : 0.01);
            Vec3 mid = centre.add(radial.scale(rho * (1.14 * scatter + (hour ? 0.0 : 0.03))));
            float alpha = (float) (held * look.fade() * breathe * (hour ? 0.95 : 0.6));
            if (head > 0) {
                // the running one and its tail, over the others gone dim; all of them dimmer as they blur into a ring
                alpha = alpha * (0.45F + 1.2F * Math.max(0.0F, 1.0F - Math.floorMod(head - i, 60) / 14.0F)) * (1.0F - 0.6F * blur);
            }
            strip(out, mid, radial, tangent, len, wide, 0xD8ECFF, alpha);
        }
        // the circle: short pieces round the rim
        for (int i = 0; i < 120; i++) {
            double a = Math.PI * 2.0 * (i + 0.5) / 120.0;
            Vec3 radial = f[0].scale(Math.cos(a)).add(f[2].scale(Math.sin(a)));
            Vec3 tangent = f[0].scale(-Math.sin(a)).add(f[2].scale(Math.cos(a)));
            Vec3 mid = centre.add(radial.scale(rho * 1.06 * scatter));
            strip(out, mid, tangent, radial, rho * Math.PI * 2.0 * 1.06 / 120.0 * 0.6, rho * (0.006 + 0.03 * blur), 0xBFDFFF,
                held * look.fade() * (0.5F + 0.3F * blur));
        }
    }

    /** A glowing strip: {@code len} along {@code along}, {@code wide} across. */
    private static void strip(VertexConsumer out, Vec3 mid, Vec3 along, Vec3 across, double len, double wide, int rgb, float alpha) {
        Vec3 l = along.scale(len);
        Vec3 w = across.scale(wide * 2.5);
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int b = rgb & 255;
        int a = Math.round(Mth.clamp(alpha, 0.0F, 1.0F) * 255.0F);
        Vec3 p0 = mid.subtract(l).subtract(w);
        Vec3 p1 = mid.add(l).subtract(w);
        Vec3 p2 = mid.add(l).add(w);
        Vec3 p3 = mid.subtract(l).add(w);
        out.vertex(p0.x, p0.y, p0.z).uv(0.0F, 0.0F).color(r, g, b, a).endVertex();
        out.vertex(p1.x, p1.y, p1.z).uv(1.0F, 0.0F).color(r, g, b, a).endVertex();
        out.vertex(p2.x, p2.y, p2.z).uv(1.0F, 1.0F).color(r, g, b, a).endVertex();
        out.vertex(p3.x, p3.y, p3.z).uv(0.0F, 1.0F).color(r, g, b, a).endVertex();
    }

    /** Its frame on the sky: the pole tilted a little off the sky's up, so its bands lie at a slant. */
    private static Vec3[] frame(Vec3 dir) {
        Vec3 up = new Vec3(0.25, 1.0, 0.1).normalize();
        Vec3 pole = up.subtract(dir.scale(up.dot(dir)));
        pole = pole.lengthSqr() < 1.0E-6 ? new Vec3(1.0, 0.0, 0.0) : pole.normalize();
        Vec3 east = pole.cross(dir).normalize();
        return new Vec3[]{pole, dir, east};
    }

    /**
     * The giant as a sphere {@link #SKY} blocks off, as wide as it looks: lit by the real Sun (by day only its sunlit
     * part shows, as the Moon's does), its bands turning at their own speeds; its night side glowing dull red, with
     * lightning flickering in its storms (held white once it is frozen), added on top.
     */
    private static void body(Look look, Vec3 sun, double day, VertexConsumer out, VertexConsumer glow) {
        double rho = SKY * Math.sin(Math.toRadians(look.width() * 0.5));
        Vec3 centre = look.dir().scale(SKY);
        Vec3[] f = frame(look.dir());
        // lit mostly from the land's side, the Sun pulling the terminator its way (a giant over the land by day must show)
        Vec3 light = sun.scale(0.55).add(look.dir().scale(-1.0)).normalize();
        double t = look.t();
        for (int i = 0; i < LAT; i++) {
            double lat0 = Math.PI * ((double) i / LAT - 0.5);
            double lat1 = Math.PI * ((double) (i + 1) / LAT - 0.5);
            // each band at its own speed (the giant's winds), stopped when it is frozen (its clock is held at the lock)
            double spin = t * 0.00045 * (1.0 + 0.35 * Math.sin((lat0 + lat1) * 3.0));
            for (int j = 0; j < LON; j++) {
                double lon0 = Math.PI * 2.0 * j / LON;
                double lon1 = Math.PI * 2.0 * (j + 1) / LON;
                Vec3 mid = unit(f, (lat0 + lat1) * 0.5, (lon0 + lon1) * 0.5);
                // only the half facing the land
                if (mid.dot(look.dir()) > 0.02) {
                    continue;
                }
                // lightning in this patch: flickering, or held as it was at the lock
                double bolt = flash(i, j, look.frozen() ? JumboPlan.LOCK : t);
                double[][] corners = {{lat1, lon0}, {lat1, lon1}, {lat0, lon1}, {lat0, lon0}};
                for (double[] c : corners) {
                    Vec3 n = unit(f, c[0], c[1]);
                    Vec3 at = centre.add(n.scale(rho));
                    double lit = Math.max(0.0, n.dot(light));
                    double bright = 0.08 + 0.92 * lit;
                    float alpha = look.fade() * (float) Mth.lerp(day, 1.0, Mth.clamp(lit * 2.6, 0.0, 1.0));
                    float u = (float) (c[1] / (Math.PI * 2.0) + spin);
                    float v = (float) (c[0] / Math.PI + 0.5);
                    out.vertex(at.x, at.y, at.z).uv(u, v)
                        .color(channel(bright), channel(bright), channel(bright), Math.round(alpha * 255.0F)).endVertex();
                    // the night side's dull red glow and the bolts (none by day: they'd only wash out)
                    double night = Math.pow(1.0 - lit, 2.0) * (1.0 - day * 0.85);
                    double g = look.fade() * (0.28 * night + bolt * (0.4 + 0.6 * night));
                    if (g > 0.004) {
                        glow.vertex(at.x, at.y, at.z).uv(u, v)
                            .color(channel(g * (0.85 + bolt * 0.15)), channel(g * (0.22 + bolt * 0.7)), channel(g * (0.12 + bolt * 0.85)), 255).endVertex();
                    } else {
                        glow.vertex(at.x, at.y, at.z).uv(u, v).color(0, 0, 0, 255).endVertex();
                    }
                }
            }
        }
    }

    /** 0 to 1: a bolt in this patch now (a few patches light up at a time, each for a moment). */
    private static double flash(int i, int j, double t) {
        int slot = (int) Math.floor(t / 7.0);
        double n = hash(i / 3, j / 3, slot);
        if (n < 0.965) {
            return 0.0;
        }
        double k = (t / 7.0) - slot;
        return (1.0 - k) * (0.6 + 0.4 * hash(i, j, slot + 31));
    }

    /** Four small moons on tilted rings round it, behind it when on their far side; held still once it is frozen. */
    private static void moons(Look look, Vec3 sun, double day, Vector3f left, Vector3f up, VertexConsumer out) {
        double rho = SKY * Math.sin(Math.toRadians(look.width() * 0.5));
        Vec3 centre = look.dir().scale(SKY);
        Vec3[] f = frame(look.dir());
        double t = look.t();
        double[] ring = {1.35, 1.6, 1.95, 2.4};
        double[] speed = {0.0042, 0.0031, 0.0022, 0.0014};
        double[] size = {0.045, 0.06, 0.04, 0.07};
        for (int m = 0; m < 4; m++) {
            double ang = m * 1.7 + t * speed[m];
            double c = Math.cos(ang);
            double s = Math.sin(ang);
            // the rings lie near JuMBO's equator, seen almost edge on: sideways on the sky, a little toward or away
            Vec3 offset = f[2].scale(c * ring[m] * rho).add(f[0].scale(s * 0.18 * ring[m] * rho)).add(f[1].scale(s * ring[m] * rho));
            // on the far side, behind the disc
            if (s > 0.0 && Math.abs(c) * ring[m] < 1.0) {
                continue;
            }
            Vec3 at = centre.add(offset).normalize().scale(SKY);
            double half = Math.max(0.12, rho * size[m]);
            // fuller the further it stands from the Sun in the sky
            double lit = 0.6 + 0.4 * (0.5 - 0.5 * at.normalize().dot(sun));
            int k = channel(Math.min(1.0, lit) * look.fade());
            int alpha = Math.round(look.fade() * (float) Mth.lerp(day, 1.0, 0.85) * 255.0F);
            quad(out, at, left, up, half, k, k, k, alpha);
        }
    }

    private static Vec3 unit(Vec3[] f, double lat, double lon) {
        double c = Math.cos(lat);
        return f[0].scale(Math.sin(lat)).add(f[1].scale(c * Math.cos(lon))).add(f[2].scale(c * Math.sin(lon)));
    }

    private static double hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) >>> 1) / (double) Integer.MAX_VALUE;
    }

    private static int channel(double v) {
        return Mth.clamp((int) Math.round(v * 255.0), 0, 255);
    }

    private static void quad(VertexConsumer out, Vec3 at, Vector3f left, Vector3f up, double half, int r, int g, int b, int a) {
        float lx = (float) (left.x() * half);
        float ly = (float) (left.y() * half);
        float lz = (float) (left.z() * half);
        float ux = (float) (up.x() * half);
        float uy = (float) (up.y() * half);
        float uz = (float) (up.z() * half);
        float x = (float) at.x;
        float y = (float) at.y;
        float z = (float) at.z;
        out.vertex(x - lx - ux, y - ly - uy, z - lz - uz).uv(0.0F, 1.0F).color(r, g, b, a).endVertex();
        out.vertex(x + lx - ux, y + ly - uy, z + lz - uz).uv(1.0F, 1.0F).color(r, g, b, a).endVertex();
        out.vertex(x + lx + ux, y + ly + uy, z + lz + uz).uv(1.0F, 0.0F).color(r, g, b, a).endVertex();
        out.vertex(x - lx + ux, y - ly + uy, z - lz + uz).uv(0.0F, 0.0F).color(r, g, b, a).endVertex();
    }
}
