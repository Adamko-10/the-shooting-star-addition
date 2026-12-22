package dev.ss05.halley.compat.tss.client;

import cyou.rimuru.rimulib.client.cinematic.CutsceneDirector;
import cyou.rimuru.rimulib.api.SkillApi;
import cyou.rimuru.rimulib.client.api.MenuApi;
import cyou.rimuru.rimulib.client.api.UiApi;
import cyou.rimuru.rimulib.client.net.RimuNetClient;
import cyou.rimuru.rimulib.skill.Skill;
import cyou.rimuru.rimulib.skill.SkillSet;
import cyou.rimuru.shootingstardemo.client.fx.FxManager;
import cyou.rimuru.shootingstardemo.net.SpellFxPayload;
import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.client.AdditionPanel;
import dev.ss05.halley.client.FilmPanels;
import dev.ss05.halley.client.HalleyClientConfig;
import dev.ss05.halley.client.HalleyFx;
import dev.ss05.halley.client.HalleyHud;
import dev.ss05.halley.client.luna.MoonFx;
import dev.ss05.halley.client.luna.MoonHud;
import dev.ss05.halley.client.proxima.ProximaFx;
import dev.ss05.halley.client.proxima.ProximaCosmos;
import dev.ss05.halley.client.proxima.ProximaHud;
import dev.ss05.halley.compat.tss.ConvergenceFx;
import dev.ss05.halley.compat.tss.StrikeFx;
import dev.ss05.halley.net.ServerSettings;
import dev.ss05.halley.compat.tss.TssLink;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.input.KeyEvent;

/**
 * The client half of {@link TssLink}: the only client code that touches The Shooting Star. It catches Halley's and
 * Luna's effect packets ({@link StrikeFx}, through RimuLib's network) and starts their effects in the remote's effect
 * manager, and their films in RimuLib's director.
 *
 * <h2>When The Shooting Star updates</h2>
 * Fix the imports here and in the adapters. The small mixins in {@code compat/tss/mixin} (film overlay, menu plate)
 * switch themselves off if their targets move; the skills and their effects keep working without them.
 */
public final class StarClientBridge {
    private static boolean installed;

    private StarClientBridge() {
    }

    public static synchronized void install() {
        if (installed) {
            return;
        }
        try {
            // (Fabric: RimuLib's network takes vanilla payloads, by their Type)
            RimuNetClient.receive(StrikeFx.TYPE, (strike, context) -> Minecraft.getInstance().execute(() -> {
                if (strike.skill() == SkillApi.index(TssLink.SKILL)) {
                    start(strike);
                } else if (strike.skill() == SkillApi.index(TssLink.MOON)) {
                    startMoon(strike);
                } else if (strike.skill() == SkillApi.index(TssLink.SA04)) {
                    if ((strike.flags() & StrikeFx.FLAG_VARIANT_B) != 0) {
                        startProximaCme(strike);
                    } else {
                        startProxima(strike);
                    }
                } else if (strike.skill() == SkillApi.index(TssLink.SA03)) {
                    if ((strike.flags() & StrikeFx.FLAG_VARIANT_B) != 0) {
                        startJumbo(strike);
                    } else {
                        startRoche(strike);
                    }
                }
            }));
            RimuNetClient.receive(dev.ss05.halley.compat.tss.JumboFissureFx.TYPE, (f, context) -> Minecraft.getInstance().execute(
                () -> dev.ss05.halley.client.jumbo.JumboFx.fissureNear(new dev.ss05.halley.JumboWeather.Fissure(f.x0(), f.z0(), f.x1(), f.z1(),
                    f.width(), f.depth(), f.lava(), f.opens(), f.index()))));
            RimuNetClient.receive(dev.ss05.halley.compat.tss.JumboLumpFx.TYPE, (lump, context) -> Minecraft.getInstance().execute(
                () -> dev.ss05.halley.client.jumbo.WindParticles.lump(lump.x(), lump.y(), lump.z(), lump.radius(), lump.vx(), lump.vy(), lump.vz(),
                    net.minecraft.world.level.block.Block.stateById(lump.block()), lump.seed())));
            RimuNetClient.receive(dev.ss05.halley.compat.tss.JumboStateFx.TYPE, (state, context) -> Minecraft.getInstance().execute(
                () -> {
                    dev.ss05.halley.JumboState.received(state.phase(), state.world(), state.sinceLock(), state.sincePass(), state.timeOut());
                    dev.ss05.halley.JumboState.push(state.pushed(), state.pusher(), new net.minecraft.world.phys.Vec3(state.x(), state.y(), state.z()), state.yaw());
                    // 2026-12-16 (Fable, L1): its film, for everyone near whoever pressed L, as it begins (not for one who
                    // joins while JuMBO is already on its way)
                    if (dev.ss05.halley.JumboState.pushed() && dev.ss05.halley.JumboState.skyPhase() == dev.ss05.halley.JumboState.PASSING
                        && dev.ss05.halley.client.jumbo.JumboFx.active().isEmpty()) {
                        // whoever has no effect of the strike here (they came once it was passing, or their game lost it)
                        // gets the push's own: the push is drawn by an effect. One who came while JuMBO was on its way or
                        // held has the strike's whole effect by now (startJumbo), and it draws the push itself
                        FxManager.add(JumboFxAdapter.pushOnly());
                    }
                    if (state.phase() == dev.ss05.halley.JumboState.PASSING && state.film() && state.sincePass() < 5) {
                        JumboPassCutscene.start();
                    }
                }));
            RimuNetClient.receive(dev.ss05.halley.compat.tss.BaldSkyFx.TYPE, (sky, context) -> Minecraft.getInstance().execute(
                () -> dev.ss05.halley.client.jumbo.BaldClouds.received(sky.world(), sky.x(), sky.z(), sky.wide(), sky.age())));
            RimuNetClient.receive(dev.ss05.halley.compat.tss.ProximaCmeSkyFx.TYPE, (sky, context) -> Minecraft.getInstance().execute(
                () -> dev.ss05.halley.client.proxima.ProximaCmeAfter.received(sky.world(), sky.target(), sky.seed(), sky.params(), sky.since())));
            RimuNetClient.receive(dev.ss05.halley.compat.tss.RocheRingFx.TYPE, (ring, context) -> Minecraft.getInstance().execute(
                () -> rocheRing(ring)));
            // 2.0.0: SA-03's card: Z switches Roche/JuMBO (each keeps its own sliders); L and U answer a JuMBO held in time
            AdditionPanel.onVariant = StarClientBridge::switchSa03;
            AdditionPanel.onVariantSa04 = StarClientBridge::switchSa04;
            AdditionPanel.onJumboChoice = unpause -> {
                if (RimuNetClient.canSend(dev.ss05.halley.compat.tss.JumboChoiceFx.TYPE)) {
                    RimuNetClient.sendToServer(new dev.ss05.halley.compat.tss.JumboChoiceFx(unpause));
                }
            };
            RimuNetClient.receive(ConvergenceFx.TYPE, (fx, context) -> Minecraft.getInstance().execute(() -> ConvergenceClient.start(fx)));
            // the addon's plates in the remote's menu (H) and their keys (the menu holds the mouse: things in it are picked
            // by looking at them), through RimuLib's public API; never a key the remote uses or one being rebound
            UiApi.onMenuDraw((graphics, partial) -> {
                if (!MenuApi.capturesInput()) {
                    return;
                }
                // the Stellar Convergence picks go to the server whatever is shown (other skills' sliders change meanwhile)
                ConvergencePlate.sync(false);
                if (HalleyClientConfig.menuPlates()) {
                    // 1.9.0's look B: the general plate, and under it the selected skill's own card
                    AdditionPanel.Card card = card();
                    AdditionPanel.draw(graphics, card, card == AdditionPanel.Card.LOCKED
                        ? (g, font, top, w) -> LockedCard.draw(g, font, top, w, selectedLocked) : ConvergencePlate::drawCard);
                }
            });
            // 1.9.0: a key the shown card uses wins over a skill's own key (Adam: G on Luna's card picked SS-21 Quasar);
            // the menu's own keys (H, the films' key) and a key being rebound stay the menu's. RimuLib passes
            // KeyEvent.key() directly: SDL scancodes, converted to the plates' GLFW codes here.
            MenuApi.onKey(key -> MenuApi.capturesInput() && HalleyClientConfig.menuPlates() && !menuReserves(key, 0)
                && (AdditionPanel.key(glfw(key), card()) || ConvergencePlate.key(glfw(key))));
            // once the server has said hello, tell it this player's Stellar Convergence picks
            Runnable before = ServerSettings.onReceived;
            ServerSettings.onReceived = () -> {
                before.run();
                ConvergencePlate.sync(true);
            };
            installed = true;
        } catch (Throwable failed) {
            HalleyAddon.LOG.error("Halley and Luna couldn't hook their effects into The Shooting Star; strikes will "
                + "happen but won't be shown. See compat/tss/client/StarClientBridge.java.", failed);
        }
    }

    /**
     * G on SA-03's card: Roche to JuMBO and back. RimuLib keeps one set of sliders for the row, so the one being left
     * is saved (client config) and the other's put back. RimuLib internals (SkillTuning's table): if they change, the two
     * share the row's sliders and only a warning is logged.
     */
    private static void switchSa03() {
        boolean toJumbo = !HalleyClientConfig.sa03Jumbo();
        keepSliders(TssLink.SA03, sliders -> HalleyClientConfig.setSa03Sliders(!toJumbo, sliders), HalleyClientConfig.sa03Sliders(toJumbo));
        HalleyClientConfig.setSa03Jumbo(toJumbo);
    }

    /** 2026-12-17 (Fable, C3): G on SA-04's card: the solar flare to the CME and back, each with its own sliders. */
    private static void switchSa04() {
        boolean toCme = !HalleyClientConfig.sa04Cme();
        keepSliders(TssLink.SA04, sliders -> HalleyClientConfig.setSa04Sliders(!toCme, sliders), HalleyClientConfig.sa04Sliders(toCme));
        HalleyClientConfig.setSa04Cme(toCme);
    }

    /** The row's sliders now go to {@code keep}, and {@code back} (what was kept for the other variant) is put in their place. */
    private static void keepSliders(Skill row, java.util.function.Consumer<String> keep, String back) {
        try {
            Field field = cyou.rimuru.rimulib.client.magic.SkillTuning.class.getDeclaredField("VALUES");
            field.setAccessible(true);
            @SuppressWarnings("unchecked")
            java.util.Map<Skill, float[]> values = (java.util.Map<Skill, float[]>) field.get(null);
            float[] now = values.get(row);
            if (now != null) {
                StringBuilder saved = new StringBuilder();
                for (float v : now) {
                    saved.append(saved.length() == 0 ? "" : ",").append(v);
                }
                keep.accept(saved.toString());
            }
            if (back.isBlank()) {
                values.remove(row);
            } else {
                String[] parts = back.split(",");
                float[] put = new float[parts.length];
                for (int i = 0; i < parts.length; i++) {
                    put[i] = Float.parseFloat(parts[i]);
                }
                values.put(row, put);
            }
            java.lang.reflect.Method namespace = cyou.rimuru.rimulib.client.magic.SkillTuning.class.getDeclaredMethod("namespace", Skill.class);
            namespace.setAccessible(true);
            Field dirty = cyou.rimuru.rimulib.client.magic.SkillTuning.class.getDeclaredField("DIRTY");
            dirty.setAccessible(true);
            @SuppressWarnings("unchecked")
            Set<String> marked = (Set<String>) dirty.get(null);
            marked.add((String) namespace.invoke(null, row));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failed) {
            HalleyAddon.LOG.warn("{}'s sliders couldn't be kept apart for its two skills; they share the row's: {}", row.id(), failed.toString());
        }
    }

    /** Which of our skills is selected in the remote's menu: its card shows under the general plate. */
    /** The locked skill (TON 618 Addition's) selected in the menu, when {@link #card()} says LOCKED. */
    private static dev.ss05.halley.compat.tss.LockedSkill selectedLocked;

    private static AdditionPanel.Card card() {
        try {
            Skill selected = cyou.rimuru.rimulib.client.magic.ClientSkills.selected(SkillSet.of(TssLink.SKILL));
            if (selected == TssLink.SKILL) {
                return AdditionPanel.Card.HALLEY;
            }
            if (selected == TssLink.MOON) {
                return AdditionPanel.Card.LUNA;
            }
            if (selected == TssLink.SA03) {
                return HalleyClientConfig.sa03Jumbo() ? AdditionPanel.Card.JUMBO : AdditionPanel.Card.ROCHE;
            }
            if (selected == TssLink.SA04) {
                return HalleyClientConfig.sa04Cme() ? AdditionPanel.Card.PROXIMA_CME : AdditionPanel.Card.PROXIMA;
            }
            if (selected == TssLink.CONVERGENCE) {
                return AdditionPanel.Card.CONVERGENCE;
            }
            if (selected instanceof dev.ss05.halley.compat.tss.LockedSkill locked) {
                selectedLocked = locked;
                return AdditionPanel.Card.LOCKED;
            }
        } catch (RuntimeException | LinkageError unknown) {
            // RimuLib's selection is internal: if it changes, only the general plate shows
        }
        return AdditionPanel.Card.NONE;
    }

    /**
     * The Shooting Star's own effect packet for a strike, which its effects are built from: (skill, caster, origin,
     * target, yaw, seed, targets, flags, power, speed, width). Its class name is obfuscated since 1.5.0 and unmapped
     * (on NeoForge 1.5.0: {@code l1l1i1lii1}; 1.5.1: {@code ll1lil1iill}; 1.5.2: {@code ll1i111l11}, same fields). On
     * Fabric 26.3 it read as {@code net.SpellFxPayload} in 1.5.0; in 1.5.2 Fabric names it {@code il11ill1iil} (found by CI
     * on Fabric 1.21.1; not checked on 26.3).
     */
    static SpellFxPayload payload(StrikeFx s) {
        return new SpellFxPayload(s.skill(), s.casterId(), s.origin().x, s.origin().y, s.origin().z, s.target().x, s.target().y,
            s.target().z, s.yaw(), s.seed(), s.targets(), s.flags() & ~StrikeFx.FLAG_VARIANT_B, s.power(), s.speed(), 1.0F, 0);
    }

    /** Whether this client plays the strike's film: the caster's own, or anyone's when they play it for everyone. */
    private static boolean films(boolean mine, StrikeFx strike) {
        return CutsceneDirector.automatic() && (mine || (strike.flags() & StrikeFx.FLAG_FOR_EVERYONE) != 0);
    }

    private static void start(StrikeFx strike) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        HalleyFxAdapter fx = new HalleyFxAdapter(strike);
        FxManager.add(fx);
        if (films(fx.halley().mine, strike)) {
            CutsceneDirector.play(HalleyCutscene.of(fx));
        }
    }

    /** SA-03A's effects (and its film, for the caster, or everyone near it when the caster plays it for everyone). */
    private static void startRoche(StrikeFx strike) {
        if (dev.ss05.halley.RocheParams.startTick(strike.targets()) > 0) {
            joinRoche(strike);
            return;
        }
        RocheFxAdapter fx = new RocheFxAdapter(strike);
        FxManager.add(fx);
        if (films(fx.roche().mine, strike) && (fx.roche().mine || near(strike))) {
            CutsceneDirector.play(RocheCutscene.of(fx));
        }
    }

    /**
     * SA-03A for a player who came into its world or range after the cast: its effects from the tick the server names, and
     * no film. One this game still shows goes on as it is.
     */
    private static void joinRoche(StrikeFx strike) {
        boolean shown = showsRoche(strike.seed());
        HalleyAddon.LOG.info("SA-03A Roche was sent to a player who came after its cast, at plan tick {}: {}",
            dev.ss05.halley.RocheParams.startTick(strike.targets()), shown ? "this game still shows it" : "its effects start there");
        if (!shown) {
            FxManager.add(new RocheFxAdapter(strike));
        }
    }

    /**
     * Whether this game still shows the Roche of this seed (two casters' are told apart by it): it is in both the remote's
     * list, which ticks it, and ours, which draws it. As in {@link #joinJumbo}, one a change of world left in only one of
     * them (it would stand still, or sound unseen) is taken out.
     */
    private static boolean showsRoche(long seed) {
        List<dev.ss05.halley.client.roche.RocheFx> drawn = dev.ss05.halley.client.roche.RocheFx.active();
        // (an older Roche may still be out of the remote's list for its overlays: see newestHudsOnly)
        allHuds();
        List<Object> list = running();
        if (list == null) {
            // the remote's effect list was not found: our own has to do
            return drawn.stream().anyMatch(fx -> fx.plan.seed == seed);
        }
        if (list.stream().anyMatch(fx -> fx instanceof RocheFxAdapter on && on.roche().plan.seed == seed && drawn.contains(on.roche()))) {
            return true;
        }
        list.removeIf(fx -> fx instanceof RocheFxAdapter old && old.roche().plan.seed == seed);
        List.copyOf(drawn).stream().filter(fx -> fx.plan.seed == seed).forEach(dev.ss05.halley.client.roche.RocheFx::removed);
        return false;
    }

    /** A ring Roche left in this world's sky, from the server; a stray effect of its strike must not hold its place. */
    private static void rocheRing(dev.ss05.halley.compat.tss.RocheRingFx ring) {
        showsRoche(ring.seed());
        dev.ss05.halley.client.roche.RocheRings.received(ring.world(), ring.target(), ring.seed(), ring.ticks(), ring.formed());
    }

    /**
     * SA-03B's effects (and its film, for the caster, or for everyone within render distance of the cast when the
     * caster plays it for everyone: a JuMBO strike is sent to the whole dimension).
     * 2026-12-12 (Fable, J1): until now a JuMBO cast only added its effects; this starts its film the way
     * {@link #startRoche} does. NOT RUN IN A GAME (written on a PC without The Shooting Star's jars).
     */
    private static void startJumbo(StrikeFx strike) {
        if (JumboFxAdapter.startTick(strike) > 0) {
            joinJumbo(strike);
            return;
        }
        JumboFxAdapter fx = new JumboFxAdapter(strike);
        FxManager.add(fx);
        jumboFilm = fx;
        if (films(fx.jumbo().mine, strike) && (fx.jumbo().mine || near(strike))) {
            CutsceneDirector.play(JumboCutscene.of(fx));
        }
    }

    /**
     * SA-03B for a player who came into its world after the cast (the server sends the strike again with the plan tick
     * it is at): its effects from that tick on, and no film (a film would begin at its first shot). The server sends it
     * again after a respawn or a trip through another world, so a JuMBO this game still shows goes on as it is (told
     * from another by its seed). Shown means in both lists: the remote's running effects, which tick it, and
     * JumboFx.active(), which draws it. What the remote does with its effects when the world changes is not known, so one
     * left in only one of the two (it would stand still, or sound unseen) is taken out before the new one starts. Which
     * of the two happened is logged (it happens once per arrival).
     */
    private static void joinJumbo(StrikeFx strike) {
        List<dev.ss05.halley.client.jumbo.JumboFx> drawn = dev.ss05.halley.client.jumbo.JumboFx.active();
        List<Object> list = running();
        // (list null: the remote's effect list was not found, our own has to do)
        boolean shown = list == null ? drawn.stream().anyMatch(fx -> fx.seed() == strike.seed())
            : list.stream().anyMatch(fx -> fx instanceof JumboFxAdapter jumbo && jumbo.seed() == strike.seed() && drawn.contains(jumbo.jumbo()));
        if (shown) {
            HalleyAddon.LOG.info("SA-03B JuMBO was sent again at plan tick {}: this game still shows it, nothing new is started.",
                JumboFxAdapter.startTick(strike));
            return;
        }
        HalleyAddon.LOG.info("SA-03B JuMBO was already under way when this game came: its effects start at plan tick {}.",
            JumboFxAdapter.startTick(strike));
        if (list != null) {
            list.removeIf(fx -> fx instanceof JumboFxAdapter jumbo && jumbo.seed() == strike.seed());
            List.copyOf(drawn).stream().filter(fx -> fx.seed() == strike.seed()).forEach(dev.ss05.halley.client.jumbo.JumboFx::removed);
        }
        FxManager.add(JumboFxAdapter.startedLate(strike));
    }

    /**
     * A JuMBO strike is sent to the whole dimension (a Roche far too): someone else's film plays only when the cast is within this
     * client's render distance less a chunk, the margin FilmLand.keep uses (the film's land reaches past the cast, and
     * keep pulls in any camera over land that is still not loaded).
     * 2026-12-12 (Fable, second check): was the full render distance, measured to the cast only (VERIFY-flat VB1).
     */
    private static boolean near(StrikeFx strike) {
        Minecraft mc = Minecraft.getInstance();
        double r = Math.max(0, mc.options.getEffectiveRenderDistance() - 1) * 16.0;
        return mc.player != null && mc.player.position().distanceToSqr(strike.origin()) <= r * r;
    }

    /**
     * The newest JuMBO cast, whose film may be playing (there is one JuMBO to a server). {@link #renderFilmHud} draws
     * its film only while its effect is still among JumboFx.active(), so one left over from another world draws nothing.
     */
    private static JumboFxAdapter jumboFilm;

    /** SA-04's effects (and its film, for the caster, or everyone near it when the caster plays it for everyone). */
    private static void startProxima(StrikeFx strike) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        ProximaFxAdapter fx = new ProximaFxAdapter(strike);
        FxManager.add(fx);
        // a random flare has no film (nobody cast it)
        if (films(fx.proxima().mine, strike) && !fx.proxima().plan.params.natural()) {
            CutsceneDirector.play(ProximaCutscene.of(fx));
        }
    }

    /** 2026-12-17 (Fable, C3): SA-04B's effects (and its film, for the caster, or everyone near it when the caster plays it for everyone). */
    private static void startProximaCme(StrikeFx strike) {
        // (told again after coming back to its world: one that is still drawn here goes on as it is)
        if (dev.ss05.halley.client.proxima.ProximaCmeFx.active().stream().anyMatch(on -> on.plan.seed == strike.seed())) {
            return;
        }
        ProximaCmeFxAdapter fx = new ProximaCmeFxAdapter(strike);
        FxManager.add(fx);
        // (it is sent much further than the flare: someone else's film only where its land is near)
        if (!fx.late() && films(fx.cme().mine, strike) && (fx.cme().mine || near(strike))) {
            CutsceneDirector.play(ProximaCmeCutscene.of(fx));
        }
    }

    /** SS-06's effects (and its film, for the caster, or everyone near it when the caster plays it for everyone). */
    private static void startMoon(StrikeFx strike) {
        if (Minecraft.getInstance().level == null) {
            return;
        }
        MoonFxAdapter fx = new MoonFxAdapter(strike);
        FxManager.add(fx);
        if (films(fx.moon().mine, strike)) {
            CutsceneDirector.play(MoonCutscene.of(fx));
        }
    }

    /**
     * From compat/mixin: SS-05's and SS-06's overlays on the caster's film (the remote draws its own skills' there):
     * the newest strike's only, as for the remote's own (see {@link #newestHudsOnly}).
     */
    public static void renderFilmHud(GuiGraphicsExtractor graphics, float partial) {
        // called from both of FxManager's overlay passes (see FxManagerMixin); a frame has one GuiGraphicsExtractor (the rescue
        // after the HUD brings its own, and only draws when neither pass did, see hudRescue)
        if (graphics == lastFilmHud) {
            return;
        }
        lastFilmHud = graphics;
        filmHudDrawn = true;
        // in RimuLib's overlay units (UiApi.overlay: one size at any GUI scale)
        if (!HalleyFx.active().isEmpty()) {
            UiApi.overlay(graphics, () -> {
                HalleyFx fx = HalleyFx.active().getLast();
                HalleyHud.film(graphics, fx, partial, UiApi.width(graphics), UiApi.height(graphics), world -> FxManager.project(world, graphics));
                FilmTitle.halley(graphics, fx, partial, UiApi.width(graphics), UiApi.height(graphics), world -> FxManager.project(world, graphics));
            });
        }
        if (!MoonFx.active().isEmpty()) {
            UiApi.overlay(graphics, () -> {
                MoonFx fx = MoonFx.active().getLast();
                MoonHud.film(graphics, fx, partial, UiApi.width(graphics), UiApi.height(graphics), world -> FxManager.project(world, graphics));
                FilmTitle.luna(graphics, fx, partial, UiApi.width(graphics), UiApi.height(graphics), world -> FxManager.project(world, graphics));
            });
        }
        if (!ProximaFx.active().isEmpty()) {
            ProximaFx proxima = ProximaFx.active().getLast();
            ProximaCosmos.render(graphics, proxima, partial);
            // The extracted scene image is below these captions and title cards.
            UiApi.overlay(graphics, () -> {
                ProximaHud.film(graphics, proxima, partial, UiApi.width(graphics), UiApi.height(graphics));
                FilmTitle.caption(graphics, ProximaHud.caption(proxima, partial), UiApi.width(graphics), UiApi.height(graphics));
                FilmTitle.centauri(graphics, proxima, partial, UiApi.width(graphics), UiApi.height(graphics));
                FilmTitle.dyson(graphics, proxima, partial, UiApi.width(graphics), UiApi.height(graphics));
                FilmTitle.solarFlare(graphics, proxima, partial, UiApi.width(graphics), UiApi.height(graphics));
                FilmTitle.proxima(graphics, proxima, partial, UiApi.width(graphics), UiApi.height(graphics));
            });
        }
        if (!dev.ss05.halley.client.roche.RocheFx.active().isEmpty()) {
            // the one whose film is playing (Codex C23: a second caster's Roche took the first one's space shots away)
            dev.ss05.halley.client.roche.RocheFx filmed = dev.ss05.halley.client.roche.RocheFx.active().getLast();
            for (dev.ss05.halley.client.roche.RocheFx fx : dev.ss05.halley.client.roche.RocheFx.active()) {
                if (!Float.isNaN(fx.filmTime(partial))) {
                    filmed = fx;
                }
            }
            dev.ss05.halley.client.roche.RocheFx roche = filmed;
            // its film's space shots: a scene of their own over the world, under the captions
            dev.ss05.halley.client.roche.RocheCosmos.render(graphics, roche, partial);
            UiApi.overlay(graphics, () -> {
                dev.ss05.halley.client.roche.RocheHud.film(graphics, roche, partial, UiApi.width(graphics), UiApi.height(graphics));
                FilmTitle.caption(graphics, dev.ss05.halley.client.roche.RocheHud.caption(roche, partial), UiApi.width(graphics),
                    UiApi.height(graphics), dev.ss05.halley.client.roche.RocheHud.CAPTION, dev.ss05.halley.client.roche.RocheHud.DETAIL);
                FilmTitle.roche(graphics, roche, partial, UiApi.width(graphics), UiApi.height(graphics));
                FilmTitle.ring(graphics, roche, partial, UiApi.width(graphics), UiApi.height(graphics));
                dev.ss05.halley.client.roche.RocheHud.last(graphics, roche, partial, UiApi.width(graphics), UiApi.height(graphics));
            });
        }
        renderCmeHud(graphics, partial);
        // 2026-12-12 (Fable, J1) SA-03B JuMBO's film: its space shots, then its letterbox, captions and cards, like
        // Roche's above. Everything keys on the film's own clock, so a film that is off or held back draws nothing.
        JumboFxAdapter jumbo = jumboFilm;
        // (not under LET IT PASS's film, which may be started while this one is on its last shots)
        if (jumbo != null && JumboPassCutscene.weight(partial) <= 0.0F
            && dev.ss05.halley.client.jumbo.JumboFx.active().contains(jumbo.jumbo())) {
            float ct = jumbo.filmTime(partial);
            float weight = jumbo.filmWeight();
            if (!Float.isNaN(ct)) {
                dev.ss05.halley.client.jumbo.JumboCosmos.render(graphics, ct, weight, partial);
                UiApi.overlay(graphics, () -> {
                    dev.ss05.halley.client.jumbo.JumboFilmHud.film(graphics, ct, weight, UiApi.width(graphics),
                        UiApi.height(graphics));
                    FilmTitle.caption(graphics, dev.ss05.halley.client.jumbo.JumboFilmHud.caption(ct, weight),
                        UiApi.width(graphics), UiApi.height(graphics), dev.ss05.halley.client.jumbo.JumboFilmHud.INK,
                        dev.ss05.halley.client.jumbo.JumboFilmHud.PALE);
                    FilmTitle.jumbo(graphics, ct, weight, UiApi.width(graphics), UiApi.height(graphics));
                });
            }
        }
        renderPassHud(graphics, partial);
        // 26.3: Stellar Convergence's film panels are drawn here (the other versions draw them at the end of the frame)
        FilmPanels.overlay(graphics);
    }

    /** 2026-12-17 (Fable, C3): the Proxima CME's film: its space shots, then its letterbox, captions and cards. */
    private static void renderCmeHud(GuiGraphicsExtractor graphics, float partial) {
        // the one whose film plays (a second caster's must not take the first one's space shots away)
        for (dev.ss05.halley.client.proxima.ProximaCmeFx fx : dev.ss05.halley.client.proxima.ProximaCmeFx.active()) {
            float ct = fx.filmTime(partial);
            float weight = fx.filmWeight();
            if (Float.isNaN(ct) || weight <= 0.0F) {
                continue;
            }
            dev.ss05.halley.client.proxima.ProximaCmeCosmos.render(graphics, fx, ct, weight);
            dev.ss05.halley.client.proxima.ProximaCmeOrbit.render(graphics, fx, ct, weight);
            UiApi.overlay(graphics, () -> {
                int w = UiApi.width(graphics);
                int h = UiApi.height(graphics);
                dev.ss05.halley.client.proxima.ProximaCmeHud.film(graphics, fx, partial, w, h);
                // 2026-12-17 (Fable, C3, round 3): in SA-04A's crimson and pale (it was a cool pink and blue-white)
                FilmTitle.caption(graphics, dev.ss05.halley.client.proxima.ProximaCmeHud.caption(fx, partial), w, h);
                CmeTitle.draw(graphics, fx, ct, weight, w, h);
            });
            return;
        }
    }

    /** 2026-12-16 (Fable, L1): LET IT PASS's film, as JuMBO's own above; its clock is the world's, since L was pressed. */
    private static void renderPassHud(GuiGraphicsExtractor graphics, float partial) {
        float weight = JumboPassCutscene.weight(partial);
        dev.ss05.halley.client.jumbo.JumboPassHud.watching = weight > 0.0F;
        if (weight <= 0.0F) {
            return;
        }
        float s = (float) dev.ss05.halley.JumboState.sincePass();
        dev.ss05.halley.client.jumbo.JumboPassCosmos.render(graphics, s, weight);
        UiApi.overlay(graphics, () -> {
            dev.ss05.halley.client.jumbo.JumboPassHud.film(graphics, s, weight, UiApi.width(graphics), UiApi.height(graphics));
            FilmTitle.caption(graphics, dev.ss05.halley.client.jumbo.JumboPassHud.caption(s, weight), UiApi.width(graphics),
                UiApi.height(graphics), dev.ss05.halley.client.jumbo.JumboFilmHud.INK, dev.ss05.halley.client.jumbo.JumboFilmHud.PALE);
            FilmTitle.jumboPass(graphics, s, weight, UiApi.width(graphics), UiApi.height(graphics));
        });
    }

    private static GuiGraphicsExtractor lastFilmHud;
    /** Whether our film overlay was drawn since the frame's HUD began (1.9.0, {@link #hudRescue}). */
    private static boolean filmHudDrawn;
    private static boolean rescueFailed;
    private static boolean rescued;

    /** From HudRescueMixin, just before the game's HUD: a new frame's overlay is still to draw. */
    public static void beforeHud() {
        filmHudDrawn = false;
        // Stellar Convergence's film: everything back for the HUD, and this frame's picture kept before the HUD (SS-21
        // Quasar draws its own full-screen scene at the HUD's start, which got into every part and panel)
        ConvergenceFilm.beforeHud();
    }

    /**
     * From HudRescueMixin, just after the game's HUD: when something cut the HUD short this frame (TON 618 does while a
     * RimuLib film plays) and one of our strikes runs, its film overlay is drawn here instead, on the same layer. (Main
     * also draws Proxima's late sky gate under a shader pack here; 26.3 has no late sky gate, see ProximaCosmos.)
     */
    public static void hudRescue(GuiGraphicsExtractor graphics, float partial) {
        if (filmHudDrawn || HalleyFx.active().isEmpty() && MoonFx.active().isEmpty() && ProximaFx.active().isEmpty()
            && dev.ss05.halley.client.roche.RocheFx.active().isEmpty() && dev.ss05.halley.client.proxima.ProximaCmeFx.active().isEmpty()
            // 2026-12-12 (Fable, J1): JuMBO has a film overlay now too (without this, TON 618 would hide all of it)
            && dev.ss05.halley.client.jumbo.JumboFx.active().isEmpty() && JumboPassCutscene.weight(partial) <= 0.0F) {
            return;
        }
        try {
            if (!rescued) {
                rescued = true;
                HalleyAddon.LOG.info("The game's HUD was cut short while one of our strikes ran (TON 618 does it during films): "
                    + "our film overlays are drawn after it instead");
            }
            renderFilmHud(graphics, partial);
        } catch (RuntimeException | LinkageError failed) {
            if (!rescueFailed) {
                rescueFailed = true;
                HalleyAddon.LOG.warn("Couldn't draw the films' overlays after a HUD another mod cut short: {}", failed.toString());
            }
        }
    }

    /** The remote's running effects, oldest first: FxManager's one static list, found by type (its name is obfuscated). */
    private static List<Object> running;
    private static boolean looked;
    /** The whole list while the older effects are taken out of it, else null. */
    private static List<Object> hidden;

    /**
     * From compat/mixin, before the remote draws its effects' overlays: only the newest effect of each kind keeps its
     * overlay (two Gungnirs at once, with no cooldown, drew two over each other; the user picked "newest only",
     * 2026-11-03). The older ones are taken out of the list while it draws and put back right after
     * ({@link #allHuds}); they go on running as before.
     */
    public static void newestHudsOnly() {
        allHuds();
        List<Object> list = running();
        if (list == null || list.size() < 2) {
            return;
        }
        Set<Class<?>> seen = new HashSet<>();
        List<Object> newest = new ArrayList<>(list.size());
        for (int i = list.size() - 1; i >= 0; i--) {
            if (seen.add(list.get(i).getClass())) {
                newest.add(0, list.get(i));
            }
        }
        if (newest.size() < list.size()) {
            hidden = new ArrayList<>(list);
            list.clear();
            list.addAll(newest);
        }
    }

    /** The effects taken out for a split-screen part's frame (put back before the HUD), else null. */
    private static List<Object> splitHidden;
    private static Field skillField;
    private static boolean skillLooked;

    /**
     * 1.9.0, Stellar Convergence's split screen (Adam: "make everything else invisible in that screen"): for this frame,
     * only {@code keep}'s effects (and those of skills that aren't in {@code weapons}) stay in the remote's effect list,
     * so the others aren't drawn into this part. Each effect knows its skill (SpellFx's one field of RimuLib's Skill type).
     * Put back by {@link #allSkills}, before the HUD, and at every frame's start.
     */
    static void onlySkill(cyou.rimuru.rimulib.skill.Skill keep, java.util.Collection<cyou.rimuru.rimulib.skill.Skill> weapons) {
        allSkills();
        List<Object> list = running();
        if (list == null || keep == null) {
            return;
        }
        Field field = skillField();
        if (field == null) {
            return;
        }
        List<Object> kept = new ArrayList<>(list.size());
        for (Object fx : list) {
            Object skill;
            try {
                skill = field.get(fx);
            } catch (ReflectiveOperationException | RuntimeException failed) {
                skill = null;
            }
            // our own strikes stay: FilmView keeps them out of the other parts, and they need their effect to draw at all
            // (taken out, Halley's comet and Proxima's gate vanished from their own parts too)
            boolean ours = fx instanceof HalleyFxAdapter || fx instanceof MoonFxAdapter || fx instanceof ProximaFxAdapter
                || fx instanceof RocheFxAdapter || fx instanceof JumboFxAdapter || fx instanceof ProximaCmeFxAdapter;
            if (ours || skill == null || skill == keep || !weapons.contains(skill)) {
                kept.add(fx);
            }
        }
        if (kept.size() < list.size()) {
            splitHidden = new ArrayList<>(list);
            list.clear();
            list.addAll(kept);
        }
    }

    /** Every effect back in the remote's list (after a split-screen part's frame). */
    static void allSkills() {
        if (splitHidden != null && running != null) {
            running.clear();
            running.addAll(splitHidden);
        }
        splitHidden = null;
    }

    private static Field skillField() {
        if (!skillLooked) {
            skillLooked = true;
            for (Field field : cyou.rimuru.shootingstardemo.client.fx.SpellFx.class.getDeclaredFields()) {
                if (!Modifier.isStatic(field.getModifiers()) && field.getType() == cyou.rimuru.rimulib.skill.Skill.class) {
                    field.setAccessible(true);
                    skillField = field;
                    break;
                }
            }
            if (skillField == null) {
                HalleyAddon.LOG.warn("Couldn't tell the remote's effects apart by skill; the split screen shows every strike in each part");
            }
        }
        return skillField;
    }

    /** From compat/mixin, after the remote drew its overlays: the older effects go back into its list. */
    public static void allHuds() {
        if (hidden != null) {
            running.clear();
            running.addAll(hidden);
            hidden = null;
        }
    }

    @SuppressWarnings("unchecked")
    private static List<Object> running() {
        if (!looked) {
            looked = true;
            for (Field field : FxManager.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && field.getType() == List.class) {
                    try {
                        field.setAccessible(true);
                        running = (List<Object>) field.get(null);
                    } catch (ReflectiveOperationException | RuntimeException failed) {
                        HalleyAddon.LOG.warn("Couldn't find the remote's running effects; every overlay is drawn", failed);
                    }
                    break;
                }
            }
        }
        return running;
    }

    /** How hard the camera may shake during a Stellar Convergence when capped: one big weapon's worth (Luna peaks at 1.3). */
    private static final float SHAKE_CAP = 1.0F;
    /** FxManager's two static floats, its trauma (impact kicks, which it holds to 1 itself) and rumble (every effect's shake, added up). */
    private static List<Field> shakeFields;

    /** With Stellar Convergence's shake off, while one is on its way or just hit. */
    public static boolean shakeOff() {
        return !ConvergenceClient.active().isEmpty() && HalleyClientConfig.convergenceShake() == HalleyClientConfig.ConvergenceShake.OFF;
    }

    /**
     * From compat/mixin, before the remote shakes the camera: while a Stellar Convergence is on its way or just hit, its
     * plate's setting (the user, 2026-11-05). Every weapon adds its shake to the remote's, so five at once shook five
     * times as hard: capped holds it to {@link #SHAKE_CAP}, off skips it (true: no shake this frame), full leaves it.
     */
    public static boolean holdShake() {
        if (ConvergenceClient.active().isEmpty()) {
            return false;
        }
        HalleyClientConfig.ConvergenceShake mode = HalleyClientConfig.convergenceShake();
        if (mode == HalleyClientConfig.ConvergenceShake.OFF) {
            return true;
        }
        if (mode == HalleyClientConfig.ConvergenceShake.CAPPED) {
            try {
                // both held to the cap: trauma is at most 1 anyway, so which is which doesn't matter
                for (Field field : shakeFields()) {
                    field.setFloat(null, Math.min(field.getFloat(null), SHAKE_CAP));
                }
            } catch (ReflectiveOperationException | RuntimeException failed) {
                HalleyAddon.LOG.warn("Couldn't cap the remote's screen shake; it shakes in full", failed);
                shakeFields = List.of();
            }
        }
        return false;
    }

    private static List<Field> shakeFields() {
        if (shakeFields == null) {
            List<Field> found = new ArrayList<>();
            for (Field field : FxManager.class.getDeclaredFields()) {
                if (Modifier.isStatic(field.getModifiers()) && !Modifier.isFinal(field.getModifiers()) && field.getType() == float.class) {
                    field.setAccessible(true);
                    found.add(field);
                }
            }
            if (found.size() != 2) {
                HalleyAddon.LOG.warn("The remote's screen shake isn't where it was ({} static floats); Stellar Convergence's shake "
                    + "can't be capped, only switched off. See StarClientBridge.holdShake.", found.size());
                found.clear();
            }
            shakeFields = List.copyOf(found);
        }
        return shakeFields;
    }

    /**
     * Whether the remote's menu has a use for this key right now (before the addon's plates take theirs): a skill's key
     * is being rebound, or it is the menu's, the films' or a skill's own key. When unsure, yes.
     */
    public static boolean menuUses(int key, int scancode) {
        try {
            if (MenuApi.binding() != null) {
                return true;
            }
            if (matches(MenuApi.menuKey(), key, scancode) || matches(MenuApi.filmKey(), key, scancode)) {
                return true;
            }
            SkillSet remote = SkillApi.setOf(TssLink.SKILL);
            for (Skill skill : remote != null ? remote.skills : java.util.List.<Skill>of()) {
                if (matches(MenuApi.key(skill), key, scancode)) {
                    return true;
                }
            }
            return false;
        } catch (Throwable unsure) {
            return true;
        }
    }

    /** Whether the menu keeps this key for itself whatever the plates show: a key being rebound, H, the films' key. */
    public static boolean menuReserves(int key, int scancode) {
        try {
            return MenuApi.binding() != null || matches(MenuApi.menuKey(), key, scancode) || matches(MenuApi.filmKey(), key, scancode);
        } catch (Throwable unsure) {
            return true;
        }
    }

    /** 26.3's KeyMapping matches a KeyEvent (the key as the menu got it). */
    private static boolean matches(KeyMapping mapping, int key, int scancode) {
        return mapping != null && mapping.matches(new KeyEvent(key, scancode, 0));
    }

    /** The plate's letters, digits and punctuation, from SDL scancodes to GLFW codes. */
    private static int glfw(int key) {
        if (key >= InputConstants.KEY_A && key <= InputConstants.KEY_Z) {
            return 'A' + key - InputConstants.KEY_A;
        }
        if (key >= 30 && key <= 38) {
            return '1' + key - 30;
        }
        return switch (key) {
            case 39 -> '0';
            case InputConstants.KEY_MINUS -> '-';
            case InputConstants.KEY_EQUALS -> '=';
            // 1.9.0's plates: . for the title cards, Backspace folds them
            case InputConstants.KEY_PERIOD -> '.';
            // [ closes the menu on a pick (Proxima's ] stays its skill key), \ toggles hold-to-cast, ;/' Extended/Educational
            case InputConstants.KEY_LBRACKET -> '[';
            case InputConstants.KEY_BACKSLASH -> '\\';
            case InputConstants.KEY_SEMICOLON -> ';';
            case InputConstants.KEY_APOSTROPHE -> '\'';
            case InputConstants.KEY_BACKSPACE -> AdditionPanel.KEY_FOLD;
            // 2.0.1: the What's new page: Tab opens and closes it, Escape closes it, Page Up / Page Down scroll it
            case InputConstants.KEY_TAB -> dev.ss05.halley.client.ChangelogPanel.KEY;
            case InputConstants.KEY_ESCAPE -> dev.ss05.halley.client.ChangelogPanel.KEY_ESCAPE;
            case InputConstants.KEY_PAGEUP -> dev.ss05.halley.client.ChangelogPanel.KEY_PAGE_UP;
            case InputConstants.KEY_PAGEDOWN -> dev.ss05.halley.client.ChangelogPanel.KEY_PAGE_DOWN;
            default -> -1;
        };
    }
}
