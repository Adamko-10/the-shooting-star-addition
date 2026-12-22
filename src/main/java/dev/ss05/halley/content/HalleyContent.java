package dev.ss05.halley.content;

import dev.ss05.halley.HalleyAddon;
import dev.ss05.halley.MoonConfig;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.food.Foods;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.RegistryObject;

/** The addon's own blocks, sounds and damage type. Nothing here depends on The Shooting Star. */
public final class HalleyContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, HalleyAddon.MOD_ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, HalleyAddon.MOD_ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, HalleyAddon.MOD_ID);
    private static final DeferredRegister<MobEffect> EFFECTS = DeferredRegister.create(Registries.MOB_EFFECT, HalleyAddon.MOD_ID);
    private static final DeferredRegister<net.minecraft.core.particles.ParticleType<?>> PARTICLES =
        DeferredRegister.create(Registries.PARTICLE_TYPE, HalleyAddon.MOD_ID);

    /**
     * JuMBO's wind dust (2026-12-03, Adam: "the particles feel vanilla"): soft dust and steam our own, only ever made on
     * the client (never sent), carried by the wind ({@code client/jumbo/WindParticles}).
     */
    public static final RegistryObject<net.minecraft.core.particles.SimpleParticleType> JUMBO_DUST =
        PARTICLES.register("jumbo_dust", () -> new net.minecraft.core.particles.SimpleParticleType(true));

    /** The comet's heart and trail as items, so they can be mined and carried off like The Shooting Star's own blocks. */
    /**
     * The comet's nucleus, left standing in the crater: glowing blue ice. Tough, but a pickaxe mines it and it drops
     * itself (like Gungnir's own blocks).
     */
    public static final RegistryObject<Block> COMET_HEART = BLOCKS.register("comet_heart", () -> new Block(BlockBehaviour.Properties.of()
        .strength(2.5F, 6.0F)
        .mapColor(MapColor.ICE)
        .sound(SoundType.AMETHYST)
        .lightLevel(state -> 15)
        .emissiveRendering((state, level, pos) -> true)
        .requiresCorrectToolForDrops()
        .isValidSpawn((state, level, pos, type) -> false)
        .pushReaction(PushReaction.BLOCK)));

    /** The frozen streak the nucleus scored down the floor of the trench. Pickaxe-minable, drops itself. */
    public static final RegistryObject<Block> COMET_TRAIL = BLOCKS.register("comet_trail", () -> new Block(BlockBehaviour.Properties.of()
        .strength(1.0F, 6.0F)
        .mapColor(MapColor.COLOR_LIGHT_BLUE)
        .sound(SoundType.GLASS)
        .lightLevel(state -> 10)
        .emissiveRendering((state, level, pos) -> true)
        .friction(0.98F)
        .requiresCorrectToolForDrops()
        .isValidSpawn((state, level, pos, type) -> false)
        .pushReaction(PushReaction.BLOCK)));

    /**
     * What the fallen moon is made of (SS-06). Mined like soft stone; its item is eaten like a golden carrot.
     * (Properties are refined in content; the item and its food live with the other moon cheese pieces.)
     */
    public static final RegistryObject<Block> MOON_CHEESE = BLOCKS.register("moon_cheese", () -> new Block(BlockBehaviour.Properties.of()
        .strength(1.2F, 6.0F)
        .mapColor(MapColor.COLOR_YELLOW)
        .sound(SoundType.TUFF)
        // drawn self-lit (only how it looks, no light is cast), so a fallen moon still reads as a moon at night
        .emissiveRendering((state, level, pos) -> true)));

    /**
     * Moon cheese with a hole in it: the eyes of the cheese, scattered all through the fallen moon (one block in eight
     * or so). Otherwise it is just moon cheese: mined, placed and eaten the same.
     */
    public static final RegistryObject<Block> HOLEY_MOON_CHEESE = BLOCKS.register("holey_moon_cheese", () -> new Block(BlockBehaviour.Properties.of()
        .strength(1.2F, 6.0F)
        .mapColor(MapColor.COLOR_YELLOW)
        .sound(SoundType.TUFF)
        .emissiveRendering((state, level, pos) -> true)));

    /** The single block at the very heart of the fallen moon: glowing, molten. Eating it gives the molten might. */
    public static final RegistryObject<Block> MOLTEN_MOON_CHEESE = BLOCKS.register("molten_moon_cheese", () -> new Block(BlockBehaviour.Properties.of()
        .strength(1.5F, 6.0F)
        .mapColor(MapColor.COLOR_ORANGE)
        .sound(SoundType.HONEY_BLOCK)
        .lightLevel(state -> 15)
        .emissiveRendering((state, level, pos) -> true)));

    /** What eating molten moon cheese gives: the raised max health (see {@link MoltenMightEffect}); Strength is vanilla's own effect, applied alongside it. */
    public static final RegistryObject<MoltenMightEffect> MOLTEN_MIGHT = EFFECTS.register("molten_might", MoltenMightEffect::new);

    /** Eaten like a golden carrot (6 hunger, 14.4 saturation); right-click a block to place it, right-click in the air to eat it. */
    /** The comet's heart and trail as items, so they can be mined and carried off like The Shooting Star's own blocks. */
    public static final RegistryObject<BlockItem> COMET_HEART_ITEM =
        ITEMS.register("comet_heart", () -> new BlockItem(COMET_HEART.get(), new Item.Properties()));
    public static final RegistryObject<BlockItem> COMET_TRAIL_ITEM =
        ITEMS.register("comet_trail", () -> new BlockItem(COMET_TRAIL.get(), new Item.Properties()));

    /** What SA-04 Proxima's plasma leaves in its glassy bowl: glowing, crackling, minable (a pickaxe), drops itself. */
    public static final RegistryObject<SolarResidueBlock> SOLAR_RESIDUE =
        BLOCKS.register("solar_residue", () -> new SolarResidueBlock(BlockBehaviour.Properties.of()
            .strength(3.0F, 9.0F)
            .mapColor(MapColor.COLOR_MAGENTA)
            .sound(SoundType.AMETHYST)
            .lightLevel(state -> 12)
            .emissiveRendering((state, level, pos) -> true)
            .requiresCorrectToolForDrops()
            .isValidSpawn((state, level, pos, type) -> false)));
    public static final RegistryObject<BlockItem> SOLAR_RESIDUE_ITEM =
        ITEMS.register("solar_residue", () -> new BlockItem(SOLAR_RESIDUE.get(), new Item.Properties()));

    /**
     * What SA-03A Roche leaves in its craters: a piece of the torn ice world that never melts, a dark stone heart and a
     * faint light inside (light 9), ticking now and then. A pickaxe takes it; it drops itself.
     */
    public static final RegistryObject<RingShardBlock> RING_SHARD = BLOCKS.register("ring_shard",
        () -> new RingShardBlock(BlockBehaviour.Properties.of()
            .strength(2.5F, 6.0F)
            .mapColor(MapColor.ICE)
            .sound(SoundType.GLASS)
            .lightLevel(state -> 9)
            .friction(0.98F)
            .requiresCorrectToolForDrops()
            .isValidSpawn((state, level, pos, type) -> false)));
    public static final RegistryObject<BlockItem> RING_SHARD_ITEM =
        ITEMS.register("ring_shard", () -> new BlockItem(RING_SHARD.get(), new Item.Properties()));

    /** The thin ash SA-04 Proxima leaves over the land it scorched: a layer like snow that never melts. Drops nothing. */
    public static final RegistryObject<SnowLayerBlock> PROXIMA_ASH =
        BLOCKS.register("proxima_ash", () -> new SnowLayerBlock(BlockBehaviour.Properties.of()
            .mapColor(MapColor.COLOR_GRAY)
            .replaceable()
            .forceSolidOff()
            .strength(0.1F)
            .sound(SoundType.SAND)
            .isViewBlocking((state, level, pos) -> state.getValue(SnowLayerBlock.LAYERS) >= 8)
            .pushReaction(PushReaction.DESTROY)));
    public static final RegistryObject<BlockItem> PROXIMA_ASH_ITEM =
        ITEMS.register("proxima_ash", () -> new BlockItem(PROXIMA_ASH.get(), new Item.Properties()));

    /** Cheese, so eating any of it first clears your effects like milk does ({@link CheeseItem}). */
    public static final RegistryObject<BlockItem> MOON_CHEESE_ITEM =
        ITEMS.register("moon_cheese", () -> new CheeseItem(MOON_CHEESE.get(), new Item.Properties().food(Foods.GOLDEN_CARROT)));
    public static final RegistryObject<BlockItem> HOLEY_MOON_CHEESE_ITEM =
        ITEMS.register("holey_moon_cheese", () -> new CheeseItem(HOLEY_MOON_CHEESE.get(), new Item.Properties().food(Foods.GOLDEN_CARROT)));

    /**
     * Always edible, like a golden apple, and fills the hunger bar and its saturation to the top (nutrition 20
     * at saturation modifier 0.5: 20 hunger, 20 saturation). Only the plain hunger/saturation part lives in this {@code FoodProperties}
     * (vanilla's {@code FoodProperties.Builder.effect(MobEffectInstance, float)} bakes its effect in at registration
     * time, before the config has loaded) - Molten Might and Strength are granted by {@link MoltenMoonCheeseItem}
     * instead, read live from {@link MoonConfig} at the moment it's actually eaten.
     */
    private static final FoodProperties MOLTEN_MOON_CHEESE_FOOD = new FoodProperties.Builder()
        .nutrition(20)
        .saturationModifier(0.5F)
        .alwaysEdible()
        .build();
    public static final RegistryObject<MoltenMoonCheeseItem> MOLTEN_MOON_CHEESE_ITEM =
        ITEMS.register("molten_moon_cheese", () -> new MoltenMoonCheeseItem(MOLTEN_MOON_CHEESE.get(), new Item.Properties().food(MOLTEN_MOON_CHEESE_FOOD)));

    // Sounds. The remote's own clicks (the cover and the button) are The Shooting Star's, everything after is ours.
    public static final RegistryObject<SoundEvent> MARK = sound("halley_mark");
    public static final RegistryObject<SoundEvent> COUNTDOWN = sound("halley_countdown");
    public static final RegistryObject<SoundEvent> SIGHT = sound("halley_sight");
    public static final RegistryObject<SoundEvent> APPROACH = sound("halley_approach");
    public static final RegistryObject<SoundEvent> BOOM = sound("halley_boom");
    public static final RegistryObject<SoundEvent> TOUCHDOWN = sound("halley_touchdown");
    public static final RegistryObject<SoundEvent> PLOUGH = sound("halley_plough");
    public static final RegistryObject<SoundEvent> IMPACT = sound("halley_impact");
    public static final RegistryObject<SoundEvent> FROST = sound("halley_frost");
    public static final RegistryObject<SoundEvent> HUM = sound("halley_hum");
    public static final RegistryObject<SoundEvent> EVAC = sound("halley_evac");
    public static final RegistryObject<SoundEvent> DUSK = sound("halley_dusk");
    public static final RegistryObject<SoundEvent> BURST = sound("halley_burst");
    // Luna.
    /** The uplink locking on as the button goes down. */
    public static final RegistryObject<SoundEvent> MOON_UPLINK = sound("luna_uplink");
    /** The alarm under "EARTH SYSTEM SHUT DOWN". */
    public static final RegistryObject<SoundEvent> MOON_ALARM = sound("luna_alarm");
    /** The moon cracking open in the sky. */
    public static final RegistryObject<SoundEvent> MOON_CRACK = sound("luna_crack");
    /** The moon tearing loose from its place in the sky. */
    public static final RegistryObject<SoundEvent> MOON_TEAR = sound("luna_tear");
    /** The long, rising roar of the fall. */
    public static final RegistryObject<SoundEvent> MOON_FALL = sound("luna_fall");
    /** Burning through the atmosphere. */
    public static final RegistryObject<SoundEvent> MOON_ENTRY = sound("luna_entry");
    /** The ground rumbling and the air howling in the last seconds before it lands. */
    public static final RegistryObject<SoundEvent> MOON_RUMBLE = sound("luna_rumble");
    /** The impact. */
    public static final RegistryObject<SoundEvent> MOON_IMPACT = sound("luna_impact");
    /** The shock wave rolling over (a moment after the impact, later the further off you are). */
    public static final RegistryObject<SoundEvent> MOON_SHOCKWAVE = sound("luna_shockwave");
    /** Grinding down into the earth while the ground heaves up round it. */
    public static final RegistryObject<SoundEvent> MOON_SETTLE = sound("luna_settle");
    /** Aftershocks: the ground settling, rock sliding off the rim. */
    public static final RegistryObject<SoundEvent> MOON_AFTERSHOCK = sound("luna_aftershock");
    /** The molten seam round the moon hissing and spitting. */
    public static final RegistryObject<SoundEvent> MOON_SIZZLE = sound("luna_sizzle");
    /** Debris and rubble raining down afterwards. */
    public static final RegistryObject<SoundEvent> MOON_DEBRIS = sound("luna_debris");
    /** From the alarm to the fall: a roar rising in the sky as the moon shudders and its crust grinds. */
    public static final RegistryObject<SoundEvent> MOON_BUILDUP = sound("luna_buildup");
    /** The air drawn in, after the hush and just before the impact. */
    public static final RegistryObject<SoundEvent> MOON_INHALE = sound("luna_inhale");
    /** Proxima's coronal front coming in: its Type II radio burst, a whine drifting down (art/make_proxima_sounds.sh). */
    /** Proxima's lens firing, its flash, ground zero and a shock front passing (art/make_proxima_sounds.sh). */
    /** SA-03A Roche (2.0.0, art/sonniss_sounds.sh; most of them since 2.0.1 art/make_roche_film.sh): its sky, its pieces landing, its craters. */
    public static final RegistryObject<SoundEvent> ROCHE_HUM = sound("roche_hum");
    public static final RegistryObject<SoundEvent> ROCHE_GROAN = sound("roche_groan");
    public static final RegistryObject<SoundEvent> ROCHE_CRACK = sound("roche_crack");
    public static final RegistryObject<SoundEvent> ROCHE_TEAR = sound("roche_tear");
    public static final RegistryObject<SoundEvent> ROCHE_RING = sound("roche_ring");
    public static final RegistryObject<SoundEvent> ROCHE_WHISTLE = sound("roche_whistle");
    public static final RegistryObject<SoundEvent> ROCHE_HIT = sound("roche_hit");
    public static final RegistryObject<SoundEvent> ROCHE_IMPACT = sound("roche_impact");
    public static final RegistryObject<SoundEvent> ROCHE_STEAM = sound("roche_steam");
    public static final RegistryObject<SoundEvent> ROCHE_FROST = sound("roche_frost");
    /**
     * 2026-12-22 (Fable, 2.0.1): Roche's own in place of those it borrowed from Luna, and one sound for each kind of landing (its film's
     * soundtrack, roche_film, is in sounds.json only, streamed by StrikeMusic). client/roche/RocheSounds plays them.
     */
    public static final RegistryObject<SoundEvent> ROCHE_HIT_HEAVY = sound("roche_hit_heavy");
    public static final RegistryObject<SoundEvent> ROCHE_HIT_FAR = sound("roche_hit_far");
    public static final RegistryObject<SoundEvent> ROCHE_SPLASH = sound("roche_splash");
    public static final RegistryObject<SoundEvent> ROCHE_IMPACT_FAR = sound("roche_impact_far");
    public static final RegistryObject<SoundEvent> ROCHE_FALL = sound("roche_fall");
    public static final RegistryObject<SoundEvent> ROCHE_RUMBLE = sound("roche_rumble");
    public static final RegistryObject<SoundEvent> ROCHE_BUILDUP = sound("roche_buildup");
    public static final RegistryObject<SoundEvent> ROCHE_INHALE = sound("roche_inhale");
    public static final RegistryObject<SoundEvent> ROCHE_BURST = sound("roche_burst");
    public static final RegistryObject<SoundEvent> ROCHE_WIND = sound("roche_wind");
    /** A Ring Shard ticking, now and then (content/RingShardBlock). */
    public static final RegistryObject<SoundEvent> ROCHE_SHARD = sound("roche_shard");
    public static final RegistryObject<SoundEvent> PROXIMA_FLASH = sound("proxima_flash");
    public static final RegistryObject<SoundEvent> PROXIMA_IMPACT = sound("proxima_impact");
    public static final RegistryObject<SoundEvent> PROXIMA_WAVE = sound("proxima_wave");
    /**
     * Proxima's film (art/sonniss_sounds.sh, cut to its shots): the uplink under the press, the pull up through the air,
     * space's drone, the star's roar, the shell's creaks, the iris, the loops snapping, the lens locking, the gate, the
     * front's roar, the air drawn in before the impact, the wind coming back after.
     */
    public static final RegistryObject<SoundEvent> PROXIMA_FRONT = sound("proxima_front");
    public static final RegistryObject<SoundEvent> PROXIMA_INHALE = sound("proxima_inhale");
    /**
     * 2026-12-18 (Fable, sounds): SA-03B JuMBO's own sounds (art/make_jumbo_film.sh), cut from its films' soundtracks
     * (jumbo_film, jumbo_pass_film: sounds.json only, streamed by StrikeMusic) and its world track; they replace every
     * borrowed and vanilla sound JuMBO played. client/jumbo/JumboFx and JumboPush play them.
     */
    public static final RegistryObject<SoundEvent> JUMBO_DRONE = sound("jumbo_drone");
    public static final RegistryObject<SoundEvent> JUMBO_BRAKE = sound("jumbo_brake");
    public static final RegistryObject<SoundEvent> JUMBO_LURCH = sound("jumbo_lurch");
    public static final RegistryObject<SoundEvent> JUMBO_STOP = sound("jumbo_stop");
    public static final RegistryObject<SoundEvent> JUMBO_WALL = sound("jumbo_wall");
    public static final RegistryObject<SoundEvent> JUMBO_INHALE = sound("jumbo_inhale");
    public static final RegistryObject<SoundEvent> JUMBO_HIT = sound("jumbo_hit");
    public static final RegistryObject<SoundEvent> JUMBO_JOLT = sound("jumbo_jolt");
    public static final RegistryObject<SoundEvent> JUMBO_SPLIT = sound("jumbo_split");
    public static final RegistryObject<SoundEvent> JUMBO_CRUMBLE = sound("jumbo_crumble");
    public static final RegistryObject<SoundEvent> JUMBO_QUAKE = sound("jumbo_quake");
    public static final RegistryObject<SoundEvent> JUMBO_RUMBLE = sound("jumbo_rumble");
    public static final RegistryObject<SoundEvent> JUMBO_WIND = sound("jumbo_wind");
    public static final RegistryObject<SoundEvent> JUMBO_GUST = sound("jumbo_gust");
    public static final RegistryObject<SoundEvent> JUMBO_TWISTER = sound("jumbo_twister");
    public static final RegistryObject<SoundEvent> JUMBO_DRAWBACK = sound("jumbo_drawback");
    public static final RegistryObject<SoundEvent> JUMBO_CREST = sound("jumbo_crest");
    public static final RegistryObject<SoundEvent> JUMBO_SEA = sound("jumbo_sea");
    public static final RegistryObject<SoundEvent> JUMBO_SPLASH = sound("jumbo_splash");
    public static final RegistryObject<SoundEvent> JUMBO_FLING = sound("jumbo_fling");
    public static final RegistryObject<SoundEvent> JUMBO_CRACKLE = sound("jumbo_crackle");
    public static final RegistryObject<SoundEvent> JUMBO_OVERLOAD = sound("jumbo_overload");
    public static final RegistryObject<SoundEvent> JUMBO_WINDUP = sound("jumbo_windup");
    public static final RegistryObject<SoundEvent> JUMBO_LOCK = sound("jumbo_lock");
    public static final RegistryObject<SoundEvent> JUMBO_TICK = sound("jumbo_tick");
    public static final RegistryObject<SoundEvent> JUMBO_THAW = sound("jumbo_thaw");
    public static final RegistryObject<SoundEvent> JUMBO_PASS_WINDUP = sound("jumbo_pass_windup");
    public static final RegistryObject<SoundEvent> JUMBO_PUSH = sound("jumbo_push");
    public static final RegistryObject<SoundEvent> JUMBO_WAVE_BACK = sound("jumbo_wave_back");
    // 2026-12-18 (Fable, round 5): a tree snapping as the wind tears it (a real wood crack; played by world/JumboStrike)
    public static final RegistryObject<SoundEvent> JUMBO_TREECRACK = sound("jumbo_treecrack");
    /**
     * 2026-12-18 (Fable, sounds): SA-04B Proxima CME's own sounds (art/make_proxima_cme_film.sh), cut from its films' soundtracks
     * (proxima_cme_film, proxima_cme_film_ext: sounds.json only, streamed by StrikeMusic); they replace every borrowed and vanilla sound
     * the CME played. client/proxima/ProximaCmeFx plays them for everyone the caster's soundtrack does not reach.
     */
    public static final RegistryObject<SoundEvent> PROXIMA_CME_GATE = sound("proxima_cme_gate");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_SHOCK = sound("proxima_cme_shock");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_FLASH = sound("proxima_cme_flash");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_FALL = sound("proxima_cme_fall");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_FALL_EXT = sound("proxima_cme_fall_ext");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_INHALE = sound("proxima_cme_inhale");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_IMPACT = sound("proxima_cme_impact");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_WAVE = sound("proxima_cme_wave");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_AFTER = sound("proxima_cme_after");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_WINDUP_FAR = sound("proxima_cme_windup_far");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_WINDUP_FAR_EXT = sound("proxima_cme_windup_far_ext");
    // 2026-12-18 (Fable, round 5): the implosion's bounce as the land hears it, far off (the film's and the extended film's cut)
    public static final RegistryObject<SoundEvent> PROXIMA_CME_BOUNCE_FAR = sound("proxima_cme_bounce_far");
    public static final RegistryObject<SoundEvent> PROXIMA_CME_BOUNCE_FAR_EXT = sound("proxima_cme_bounce_far_ext");

    /** Damage from the shock wave outside the crater (inside it, things are erased the way the other skills erase). */
    public static final ResourceKey<DamageType> WAKE = ResourceKey.create(Registries.DAMAGE_TYPE, HalleyAddon.id("halley_wake"));

    private HalleyContent() {
    }

    /** Whether a block is one the fallen moon is made of: moon cheese, holey moon cheese or the molten heart. */
    public static boolean isMoonCheese(BlockState state) {
        return state.is(MOON_CHEESE.get()) || state.is(HOLEY_MOON_CHEESE.get()) || state.is(MOLTEN_MOON_CHEESE.get());
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(HalleyAddon.id(name)));
    }

    /** {@link #MOLTEN_MIGHT} wrapped as a {@code Holder}, the way {@code MobEffectInstance} wants it; looked up lazily
     * (only called once eaten), so the registry is always populated by then - unlike NeoForge's DeferredHolder,
     * Forge's RegistryObject isn't itself a Holder. */
    private static Holder<MobEffect> moltenMightHolder() {
        return BuiltInRegistries.MOB_EFFECT.wrapAsHolder(MOLTEN_MIGHT.get());
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        SOUNDS.register(modBus);
        EFFECTS.register(modBus);
        PARTICLES.register(modBus);
        modBus.addListener(HalleyContent::addToCreativeTabs);
    }

    private static void addToCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FOOD_AND_DRINKS) {
            event.accept(MOON_CHEESE_ITEM);
            event.accept(HOLEY_MOON_CHEESE_ITEM);
            event.accept(MOLTEN_MOON_CHEESE_ITEM);
        } else if (event.getTabKey() == CreativeModeTabs.NATURAL_BLOCKS) {
            event.accept(COMET_HEART_ITEM);
            event.accept(COMET_TRAIL_ITEM);
            event.accept(SOLAR_RESIDUE_ITEM);
            event.accept(PROXIMA_ASH_ITEM);
            event.accept(MOON_CHEESE_ITEM);
            event.accept(HOLEY_MOON_CHEESE_ITEM);
            event.accept(MOLTEN_MOON_CHEESE_ITEM);
        }
    }

    /**
     * Molten moon cheese's item: eating it first clears your effects like milk ({@link CheeseItem}); the plain
     * hunger/saturation eating is vanilla's (via {@link #MOLTEN_MOON_CHEESE_FOOD}),
     * but Molten Might and Strength are granted here, right after, read live from {@link MoonConfig} at the moment
     * it's eaten - not baked in at registration time, so a server operator's config always takes effect.
     */
    public static final class MoltenMoonCheeseItem extends CheeseItem {
        public MoltenMoonCheeseItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity entity) {
            ItemStack result = super.finishUsingItem(stack, level, entity);
            MoonConfig.Tuning tuning = MoonConfig.tuning();
            int duration = tuning.moltenMinutes() * 60 * 20;
            entity.addEffect(new MobEffectInstance(moltenMightHolder(), duration, 0));
            entity.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, duration, tuning.moltenStrength() - 1));
            return result;
        }
    }
}
