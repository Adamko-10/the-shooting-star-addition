package dev.ss05.halley.content;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.MoonConfig;
import java.util.List;
import java.util.function.Function;
import java.util.function.UnaryOperator;
import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.consume_effects.ClearAllStatusEffectsConsumeEffect;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;

/** The addon's own blocks, sounds and damage type. Nothing here depends on The Shooting Star. */
public final class HalleyContent {
    /**
     * JuMBO's wind dust (2026-12-03, Adam: "the particles feel vanilla"): soft dust and steam our own, only ever made on
     * the client (never sent), carried by the wind ({@code client/jumbo/WindParticles}).
     */
    public static final SimpleParticleType JUMBO_DUST = Registry.register(BuiltInRegistries.PARTICLE_TYPE, HalleyAddon.id("jumbo_dust"),
        FabricParticleTypes.simple(true));
    /**
     * The comet's nucleus, left standing in the crater: glowing blue ice. Tough, but a pickaxe mines it and it drops
     * itself (like Gungnir's own blocks).
     */
    public static final Block COMET_HEART = block("comet_heart", p -> p
        .strength(2.5F, 6.0F)
        .mapColor(MapColor.ICE)
        .sound(SoundType.AMETHYST)
        .lightLevel(state -> 15)
        .emissiveRendering((state, level, pos) -> true)
        .requiresCorrectToolForDrops()
        .isValidSpawn((state, level, pos, type) -> false)
        .pushReaction(PushReaction.BLOCK));

    /** The frozen streak the nucleus scored down the floor of the trench. Pickaxe-minable, drops itself. */
    public static final Block COMET_TRAIL = block("comet_trail", p -> p
        .strength(1.0F, 6.0F)
        .mapColor(MapColor.COLOR_LIGHT_BLUE)
        .sound(SoundType.GLASS)
        .lightLevel(state -> 10)
        .emissiveRendering((state, level, pos) -> true)
        .friction(0.98F)
        .requiresCorrectToolForDrops()
        .isValidSpawn((state, level, pos, type) -> false)
        .pushReaction(PushReaction.BLOCK));

    /**
     * What the fallen moon is made of (SS-06). Mined like soft stone; its item is eaten like a golden carrot.
     * (Properties are refined in content; the item and its food live with the other moon cheese pieces.)
     */
    public static final Block MOON_CHEESE = block("moon_cheese", p -> p
        .strength(1.2F, 6.0F)
        .mapColor(MapColor.COLOR_YELLOW)
        .sound(SoundType.TUFF)
        // drawn self-lit (only how it looks, no light is cast), so a fallen moon still reads as a moon at night
        .emissiveRendering((state, level, pos) -> true));

    /**
     * Moon cheese with a hole in it: the eyes of the cheese, scattered all through the fallen moon (one block in eight
     * or so). Otherwise it is just moon cheese: mined, placed and eaten the same.
     */
    public static final Block HOLEY_MOON_CHEESE = block("holey_moon_cheese", p -> p
        .strength(1.2F, 6.0F)
        .mapColor(MapColor.COLOR_YELLOW)
        .sound(SoundType.TUFF)
        .emissiveRendering((state, level, pos) -> true));

    /** The single block at the very heart of the fallen moon: glowing, molten. Eating it gives the molten might. */
    public static final Block MOLTEN_MOON_CHEESE = block("molten_moon_cheese", p -> p
        .strength(1.5F, 6.0F)
        .mapColor(MapColor.COLOR_ORANGE)
        .sound(SoundType.HONEY_BLOCK)
        .lightLevel(state -> 15)
        .emissiveRendering((state, level, pos) -> true));

    /** What eating molten moon cheese gives: the raised max health (see {@link MoltenMightEffect}); Strength is vanilla's own effect, applied alongside it. */
    public static final Holder<MobEffect> MOLTEN_MIGHT = Registry.registerForHolder(BuiltInRegistries.MOB_EFFECT,
        ResourceKey.create(Registries.MOB_EFFECT, HalleyAddon.id("molten_might")), new MoltenMightEffect());

    /** Eaten like a golden carrot (6 hunger, 14.4 saturation); right-click a block to place it, right-click in the air to eat it. */
    /** The comet's heart and trail as items, so they can be mined and carried off like The Shooting Star's own blocks. */
    public static final Item COMET_HEART_ITEM = item("comet_heart", key -> new BlockItem(COMET_HEART, new Item.Properties().setId(key)));
    public static final Item COMET_TRAIL_ITEM = item("comet_trail", key -> new BlockItem(COMET_TRAIL, new Item.Properties().setId(key)));

    /** Cheese, so eating any of it first clears your effects like milk does. */
    private static final Consumable CHEESE = Consumables.defaultFood().onConsume(ClearAllStatusEffectsConsumeEffect.INSTANCE).build();
    public static final Item MOON_CHEESE_ITEM = item("moon_cheese", key -> new BlockItem(MOON_CHEESE, new Item.Properties().setId(key).food(Foods.GOLDEN_CARROT, CHEESE)));
    public static final Item HOLEY_MOON_CHEESE_ITEM = item("holey_moon_cheese", key -> new BlockItem(HOLEY_MOON_CHEESE, new Item.Properties().setId(key).food(Foods.GOLDEN_CARROT, CHEESE)));

    /** What SA-04 Proxima's plasma leaves in its glassy bowl: glowing, crackling, minable (a pickaxe), drops itself. */
    public static final SolarResidueBlock SOLAR_RESIDUE = Registry.register(BuiltInRegistries.BLOCK, HalleyAddon.id("solar_residue"),
        new SolarResidueBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, HalleyAddon.id("solar_residue")))
            .strength(3.0F, 9.0F)
            .mapColor(MapColor.COLOR_MAGENTA)
            .sound(SoundType.AMETHYST)
            .lightLevel(state -> 12)
            .emissiveRendering((state, level, pos) -> true)
            .requiresCorrectToolForDrops()
            .isValidSpawn((state, level, pos, type) -> false)));
    public static final Item SOLAR_RESIDUE_ITEM = item("solar_residue", key -> new BlockItem(SOLAR_RESIDUE, new Item.Properties().setId(key)));

    /**
     * What SA-03A Roche leaves in its craters: a piece of the torn ice world that never melts, a dark stone heart and a
     * faint light inside (light 9), ticking now and then. A pickaxe takes it; it drops itself.
     */
    public static final RingShardBlock RING_SHARD = Registry.register(BuiltInRegistries.BLOCK, HalleyAddon.id("ring_shard"),
        new RingShardBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, HalleyAddon.id("ring_shard")))
            .strength(2.5F, 6.0F)
            .mapColor(MapColor.ICE)
            .sound(SoundType.GLASS)
            .lightLevel(state -> 9)
            .friction(0.98F)
            .requiresCorrectToolForDrops()
            .isValidSpawn((state, level, pos, type) -> false)));
    public static final Item RING_SHARD_ITEM = item("ring_shard", key -> new BlockItem(RING_SHARD, new Item.Properties().setId(key)));

    /** The thin ash SA-04 Proxima leaves over the land it scorched: a layer like snow that never melts. Drops nothing. */
    public static final SnowLayerBlock PROXIMA_ASH = Registry.register(BuiltInRegistries.BLOCK, HalleyAddon.id("proxima_ash"),
        new SnowLayerBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, HalleyAddon.id("proxima_ash")))
            .mapColor(MapColor.COLOR_GRAY)
            .replaceable()
            .forceSolidOff()
            .strength(0.1F)
            .sound(SoundType.SAND)
            .isViewBlocking((state, level, pos) -> state.getValue(SnowLayerBlock.LAYERS) >= 8)
            .pushReaction(PushReaction.DESTROY)));
    public static final Item PROXIMA_ASH_ITEM = item("proxima_ash", key -> new BlockItem(PROXIMA_ASH, new Item.Properties().setId(key)));

    /**
     * Always edible, like a golden apple, and fills the hunger bar and its saturation to the top (nutrition
     * 20 at saturation modifier 0.5: 20 hunger, 20 saturation); gives Molten Might and Strength for {@code molten_minutes} and heals to
     * the new full health (the healing and the raised max health are read live from {@link MoonConfig} every time
     * the effect (re)starts, inside {@link MoltenMightEffect}; the duration and the Strength level below are fixed
     * when this item is built, which happens once the common config has already loaded).
     */
    private static Consumable moltenConsumable() {
        MoonConfig.Tuning tuning = MoonConfig.tuning();
        int ticks = tuning.moltenMinutes() * 60 * 20;
        // like milk first (it is cheese), then its own effects, which so stay
        return Consumables.defaultFood().onConsume(ClearAllStatusEffectsConsumeEffect.INSTANCE).onConsume(new ApplyStatusEffectsConsumeEffect(List.of(
            new MobEffectInstance(MOLTEN_MIGHT, ticks, 0),
            new MobEffectInstance(MobEffects.STRENGTH, ticks, tuning.moltenStrength() - 1)))).build();
    }

    public static final Item MOLTEN_MOON_CHEESE_ITEM = item("molten_moon_cheese", key -> new BlockItem(MOLTEN_MOON_CHEESE, new Item.Properties().setId(key)
        .food(new FoodProperties.Builder().nutrition(20).saturationModifier(0.5F).alwaysEdible().build(), moltenConsumable())));

    // Sounds. The remote's own clicks (the cover and the button) are The Shooting Star's, everything after is ours.
    public static final SoundEvent MARK = sound("halley_mark");
    public static final SoundEvent COUNTDOWN = sound("halley_countdown");
    public static final SoundEvent SIGHT = sound("halley_sight");
    public static final SoundEvent APPROACH = sound("halley_approach");
    public static final SoundEvent BOOM = sound("halley_boom");
    public static final SoundEvent TOUCHDOWN = sound("halley_touchdown");
    public static final SoundEvent PLOUGH = sound("halley_plough");
    public static final SoundEvent IMPACT = sound("halley_impact");
    public static final SoundEvent FROST = sound("halley_frost");
    public static final SoundEvent HUM = sound("halley_hum");
    public static final SoundEvent EVAC = sound("halley_evac");
    public static final SoundEvent DUSK = sound("halley_dusk");
    public static final SoundEvent BURST = sound("halley_burst");
    // Luna.
    /** The uplink locking on as the button goes down. */
    public static final SoundEvent MOON_UPLINK = sound("luna_uplink");
    /** The alarm under "EARTH SYSTEM SHUT DOWN". */
    public static final SoundEvent MOON_ALARM = sound("luna_alarm");
    /** The moon cracking open in the sky. */
    public static final SoundEvent MOON_CRACK = sound("luna_crack");
    /** The moon tearing loose from its place in the sky. */
    public static final SoundEvent MOON_TEAR = sound("luna_tear");
    /** The long, rising roar of the fall. */
    public static final SoundEvent MOON_FALL = sound("luna_fall");
    /** Burning through the atmosphere. */
    public static final SoundEvent MOON_ENTRY = sound("luna_entry");
    /** The ground rumbling and the air howling in the last seconds before it lands. */
    public static final SoundEvent MOON_RUMBLE = sound("luna_rumble");
    /** The impact. */
    public static final SoundEvent MOON_IMPACT = sound("luna_impact");
    /** The shock wave rolling over (a moment after the impact, later the further off you are). */
    public static final SoundEvent MOON_SHOCKWAVE = sound("luna_shockwave");
    /** Grinding down into the earth while the ground heaves up round it. */
    public static final SoundEvent MOON_SETTLE = sound("luna_settle");
    /** Aftershocks: the ground settling, rock sliding off the rim. */
    public static final SoundEvent MOON_AFTERSHOCK = sound("luna_aftershock");
    /** The molten seam round the moon hissing and spitting. */
    public static final SoundEvent MOON_SIZZLE = sound("luna_sizzle");
    /** Debris and rubble raining down afterwards. */
    public static final SoundEvent MOON_DEBRIS = sound("luna_debris");
    /** From the alarm to the fall: a roar rising in the sky as the moon shudders and its crust grinds. */
    public static final SoundEvent MOON_BUILDUP = sound("luna_buildup");
    /** The air drawn in, after the hush and just before the impact. */
    public static final SoundEvent MOON_INHALE = sound("luna_inhale");
    /** Proxima's coronal front coming in: its Type II radio burst, a whine drifting down (art/make_proxima_sounds.sh). */
    /** Proxima's lens firing, its flash, ground zero and a shock front passing (art/make_proxima_sounds.sh). */
    /** SA-03A Roche (2.0.0, art/sonniss_sounds.sh; most of them since 2.0.1 art/make_roche_film.sh): its sky, its pieces landing, its craters. */
    public static final SoundEvent ROCHE_HUM = sound("roche_hum");
    public static final SoundEvent ROCHE_GROAN = sound("roche_groan");
    public static final SoundEvent ROCHE_CRACK = sound("roche_crack");
    public static final SoundEvent ROCHE_TEAR = sound("roche_tear");
    public static final SoundEvent ROCHE_RING = sound("roche_ring");
    public static final SoundEvent ROCHE_WHISTLE = sound("roche_whistle");
    public static final SoundEvent ROCHE_HIT = sound("roche_hit");
    public static final SoundEvent ROCHE_IMPACT = sound("roche_impact");
    public static final SoundEvent ROCHE_STEAM = sound("roche_steam");
    public static final SoundEvent ROCHE_FROST = sound("roche_frost");
    /**
     * 2026-12-22 (Fable, 2.0.1): Roche's own in place of those it borrowed from Luna, and one sound for each kind of landing (its film's
     * soundtrack, roche_film, is in sounds.json only, streamed by StrikeMusic). client/roche/RocheSounds plays them.
     */
    public static final SoundEvent ROCHE_HIT_HEAVY = sound("roche_hit_heavy");
    public static final SoundEvent ROCHE_HIT_FAR = sound("roche_hit_far");
    public static final SoundEvent ROCHE_SPLASH = sound("roche_splash");
    public static final SoundEvent ROCHE_IMPACT_FAR = sound("roche_impact_far");
    public static final SoundEvent ROCHE_FALL = sound("roche_fall");
    public static final SoundEvent ROCHE_RUMBLE = sound("roche_rumble");
    public static final SoundEvent ROCHE_BUILDUP = sound("roche_buildup");
    public static final SoundEvent ROCHE_INHALE = sound("roche_inhale");
    public static final SoundEvent ROCHE_BURST = sound("roche_burst");
    public static final SoundEvent ROCHE_WIND = sound("roche_wind");
    /** A Ring Shard ticking, now and then (content/RingShardBlock). */
    public static final SoundEvent ROCHE_SHARD = sound("roche_shard");
    public static final SoundEvent PROXIMA_FLASH = sound("proxima_flash");
    public static final SoundEvent PROXIMA_IMPACT = sound("proxima_impact");
    public static final SoundEvent PROXIMA_WAVE = sound("proxima_wave");
    /**
     * Proxima's film (art/sonniss_sounds.sh, cut to its shots): the uplink under the press, the pull up through the air,
     * space's drone, the star's roar, the shell's creaks, the iris, the loops snapping, the lens locking, the gate, the
     * front's roar, the air drawn in before the impact, the wind coming back after.
     */
    public static final SoundEvent PROXIMA_FRONT = sound("proxima_front");
    public static final SoundEvent PROXIMA_INHALE = sound("proxima_inhale");
    /**
     * 2026-12-18 (Fable, sounds): SA-03B JuMBO's own sounds (art/make_jumbo_film.sh), cut from its films' soundtracks
     * (jumbo_film, jumbo_pass_film: sounds.json only, streamed by StrikeMusic) and its world track; they replace every
     * borrowed and vanilla sound JuMBO played. client/jumbo/JumboFx and JumboPush play them.
     */
    public static final SoundEvent JUMBO_DRONE = sound("jumbo_drone");
    public static final SoundEvent JUMBO_BRAKE = sound("jumbo_brake");
    public static final SoundEvent JUMBO_LURCH = sound("jumbo_lurch");
    public static final SoundEvent JUMBO_STOP = sound("jumbo_stop");
    public static final SoundEvent JUMBO_WALL = sound("jumbo_wall");
    public static final SoundEvent JUMBO_INHALE = sound("jumbo_inhale");
    public static final SoundEvent JUMBO_HIT = sound("jumbo_hit");
    public static final SoundEvent JUMBO_JOLT = sound("jumbo_jolt");
    public static final SoundEvent JUMBO_SPLIT = sound("jumbo_split");
    public static final SoundEvent JUMBO_CRUMBLE = sound("jumbo_crumble");
    public static final SoundEvent JUMBO_QUAKE = sound("jumbo_quake");
    public static final SoundEvent JUMBO_RUMBLE = sound("jumbo_rumble");
    public static final SoundEvent JUMBO_WIND = sound("jumbo_wind");
    public static final SoundEvent JUMBO_GUST = sound("jumbo_gust");
    public static final SoundEvent JUMBO_TWISTER = sound("jumbo_twister");
    public static final SoundEvent JUMBO_DRAWBACK = sound("jumbo_drawback");
    public static final SoundEvent JUMBO_CREST = sound("jumbo_crest");
    public static final SoundEvent JUMBO_SEA = sound("jumbo_sea");
    public static final SoundEvent JUMBO_SPLASH = sound("jumbo_splash");
    public static final SoundEvent JUMBO_FLING = sound("jumbo_fling");
    public static final SoundEvent JUMBO_CRACKLE = sound("jumbo_crackle");
    public static final SoundEvent JUMBO_OVERLOAD = sound("jumbo_overload");
    public static final SoundEvent JUMBO_WINDUP = sound("jumbo_windup");
    public static final SoundEvent JUMBO_LOCK = sound("jumbo_lock");
    public static final SoundEvent JUMBO_TICK = sound("jumbo_tick");
    public static final SoundEvent JUMBO_THAW = sound("jumbo_thaw");
    public static final SoundEvent JUMBO_PASS_WINDUP = sound("jumbo_pass_windup");
    public static final SoundEvent JUMBO_PUSH = sound("jumbo_push");
    public static final SoundEvent JUMBO_WAVE_BACK = sound("jumbo_wave_back");
    // 2026-12-18 (Fable, round 5): a tree snapping as the wind tears it (a real wood crack; played by world/JumboStrike)
    public static final SoundEvent JUMBO_TREECRACK = sound("jumbo_treecrack");
    /**
     * 2026-12-18 (Fable, sounds): SA-04B Proxima CME's own sounds (art/make_proxima_cme_film.sh), cut from its films' soundtracks
     * (proxima_cme_film, proxima_cme_film_ext: sounds.json only, streamed by StrikeMusic); they replace every borrowed and vanilla sound
     * the CME played. client/proxima/ProximaCmeFx plays them for everyone the caster's soundtrack does not reach.
     */
    public static final SoundEvent PROXIMA_CME_GATE = sound("proxima_cme_gate");
    public static final SoundEvent PROXIMA_CME_SHOCK = sound("proxima_cme_shock");
    public static final SoundEvent PROXIMA_CME_FLASH = sound("proxima_cme_flash");
    public static final SoundEvent PROXIMA_CME_FALL = sound("proxima_cme_fall");
    public static final SoundEvent PROXIMA_CME_FALL_EXT = sound("proxima_cme_fall_ext");
    public static final SoundEvent PROXIMA_CME_INHALE = sound("proxima_cme_inhale");
    public static final SoundEvent PROXIMA_CME_IMPACT = sound("proxima_cme_impact");
    public static final SoundEvent PROXIMA_CME_WAVE = sound("proxima_cme_wave");
    public static final SoundEvent PROXIMA_CME_AFTER = sound("proxima_cme_after");
    public static final SoundEvent PROXIMA_CME_WINDUP_FAR = sound("proxima_cme_windup_far");
    public static final SoundEvent PROXIMA_CME_WINDUP_FAR_EXT = sound("proxima_cme_windup_far_ext");
    // 2026-12-18 (Fable, round 5): the implosion's bounce as the land hears it, far off (the film's and the extended film's cut)
    public static final SoundEvent PROXIMA_CME_BOUNCE_FAR = sound("proxima_cme_bounce_far");
    public static final SoundEvent PROXIMA_CME_BOUNCE_FAR_EXT = sound("proxima_cme_bounce_far_ext");

    /**
     * Keeps the chunks under a strike loaded and ticking until it is over (the trench and the crater are cut a chunk
     * at a time, and things in them have to be there to be hit). Never saved, never times out: released by the strike.
     */
    public static final TicketType CHUNKS = Registry.register(BuiltInRegistries.TICKET_TYPE, HalleyAddon.id("halley"),
        new TicketType(TicketType.NO_TIMEOUT, TicketType.FLAG_LOADING | TicketType.FLAG_SIMULATION | TicketType.FLAG_KEEP_DIMENSION_ACTIVE));

    /** Damage from the shock wave outside the crater (inside it, things are erased the way the other skills erase). */
    public static final ResourceKey<DamageType> WAKE = ResourceKey.create(Registries.DAMAGE_TYPE, HalleyAddon.id("halley_wake"));

    private HalleyContent() {
    }

    /** Whether a block is one the fallen moon is made of: moon cheese, holey moon cheese or the molten heart. */
    public static boolean isMoonCheese(BlockState state) {
        return state.is(MOON_CHEESE) || state.is(HOLEY_MOON_CHEESE) || state.is(MOLTEN_MOON_CHEESE);
    }

    private static Block block(String name, UnaryOperator<BlockBehaviour.Properties> properties) {
        ResourceKey<Block> key = ResourceKey.create(Registries.BLOCK, HalleyAddon.id(name));
        return Registry.register(BuiltInRegistries.BLOCK, key, new Block(properties.apply(BlockBehaviour.Properties.of()).setId(key)));
    }

    private static SoundEvent sound(String name) {
        return Registry.register(BuiltInRegistries.SOUND_EVENT, HalleyAddon.id(name), SoundEvent.createVariableRangeEvent(HalleyAddon.id(name)));
    }

    private static Item item(String name, Function<ResourceKey<Item>, Item> factory) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, HalleyAddon.id(name));
        return Registry.register(BuiltInRegistries.ITEM, key, factory.apply(key));
    }

    // The vanilla tab fields on CreativeModeTabs are private in 26.3; their registry keys are still these fixed ids.
    private static final ResourceKey<CreativeModeTab> FOOD_AND_DRINKS_TAB =
        ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("food_and_drinks"));
    private static final ResourceKey<CreativeModeTab> NATURAL_BLOCKS_TAB =
        ResourceKey.create(Registries.CREATIVE_MODE_TAB, Identifier.withDefaultNamespace("natural_blocks"));

    /** Registers everything (loading this class does it); called once while mods initialise. */
    public static void register() {
        HalleyAddon.LOG.debug("SS-05 Halley's blocks and sounds are registered ({}, {})", COMET_HEART, MARK.location());
        ItemGroupEvents.modifyEntriesEvent(FOOD_AND_DRINKS_TAB).register(output -> {
            output.accept(MOON_CHEESE_ITEM);
            output.accept(HOLEY_MOON_CHEESE_ITEM);
            output.accept(MOLTEN_MOON_CHEESE_ITEM);
        });
        ItemGroupEvents.modifyEntriesEvent(NATURAL_BLOCKS_TAB).register(output -> {
            output.accept(COMET_HEART_ITEM);
            output.accept(COMET_TRAIL_ITEM);
            output.accept(SOLAR_RESIDUE_ITEM);
            output.accept(RING_SHARD_ITEM);
            output.accept(PROXIMA_ASH_ITEM);
            output.accept(MOON_CHEESE_ITEM);
            output.accept(HOLEY_MOON_CHEESE_ITEM);
            output.accept(MOLTEN_MOON_CHEESE_ITEM);
        });
    }
}
