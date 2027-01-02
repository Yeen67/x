package com.example.gz;

import net.minecraft.commands.Commands;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.component.Tool;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Unit;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.sounds.SoundEvent;
import java.util.function.Supplier;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Mod("gz")
public class Gz {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("gz");
    static final DeferredItem<Item> BEE = ITEMS.registerSimpleItem("wind_bee");
    static final DeferredItem<Item> BATTERY = ITEMS.registerSimpleItem("storm_battery");
    static final DeferredItem<Item> LEECH = ITEMS.registerSimpleItem("leech_charm");
    static final DeferredItem<Item> BOOTS = ITEMS.registerSimpleItem("spring_boots");
    static final DeferredItem<Item> CANDLE = ITEMS.registerSimpleItem("second_candle");

    static final DeferredItem<Item> HEEL = ITEMS.registerSimpleItem("rocket_heel");
    static final DeferredItem<Item> ANCHOR = ITEMS.registerSimpleItem("meteor_anchor");
    static final DeferredItem<Item> SCARF = ITEMS.registerSimpleItem("comet_scarf");

    static final DeferredItem<Item> FLINT = ITEMS.registerSimpleItem("sharp_flint");
    static final DeferredItem<Item> POWDER = ITEMS.registerSimpleItem("blast_powder");
    static final DeferredItem<Item> THORNS = ITEMS.registerSimpleItem("thorn_vine");
    static final DeferredItem<Item> HEART = ITEMS.registerSimpleItem("iron_heart");
    static final DeferredItem<Item> SANDALS = ITEMS.registerSimpleItem("swift_sandals");
    static final DeferredItem<Item> COIN = ITEMS.registerSimpleItem("lucky_coin");
    static final DeferredItem<Item> SEAL = ITEMS.registerSimpleItem("hunter_seal");

    static final DeferredItem<Item> ROCKETS = ITEMS.registerSimpleItem("firework_pod");
    static final DeferredItem<Item> FANG = ITEMS.registerSimpleItem("night_fang");
    static final DeferredItem<Item> WARD = ITEMS.registerSimpleItem("blood_ward");
    static final DeferredItem<Item> MAGNET = ITEMS.registerSimpleItem("magnet_stone");
    static final DeferredItem<Item> SHIELD = ITEMS.registerSimpleItem("oak_shield_charm");

    static final DeferredItem<Item> SHARD = ITEMS.registerSimpleItem("xp_emerald");


    private static class Hero {
        int level, xp, points, cooldown, strikes, rush, bowWait;
        int sprintTime, dashTime, waveWait, moving;
        double lastX, lastZ;
        float impact;
        final java.util.Set<UUID> pierced = new java.util.HashSet<>();
        Role role;
        boolean prompted, equipped, wings, returned;

        int[] offer;

        int need() {
            return 10 + level * 6;
        }
    }

    private final Map<UUID, Hero> heroes = new HashMap<>();

    static final DeferredItem<Item> BLEED = ITEMS.registerSimpleItem("serrated_edge");

    // цепочки эффектов: удары копятся в очереди и могут вызывать новые (не глубже трёх)
    private record Hit(ServerPlayer player, LivingEntity target, float damage, int depth) {}
    private static class Bleed {
        ServerPlayer player;
        int stacks, time;
    }
    private final List<Hit> hits = new ArrayList<>();
    private final Map<LivingEntity, Bleed> bleeding = new HashMap<>();
    private ServerPlayer credit;
    private int creditDepth;

    // квест: 1 зарядить портал, 2 войти в ад, 3 зарядить алтарь, 4 убить владыку
    private boolean victory;
    private BlockPos returnGate, firstGate;
    private static final String GUARD = "Страж врат";
    private boolean charging, guardAlive;
    private static final String FINAL_BOSS = "Визер пепла";
    private int quest, questProgress, questGoal;
    private BlockPos questPos = BlockPos.ZERO;

    static final DeferredItem<Item> ANVIL = ITEMS.registerSimpleItem("falling_anvil");
    static final DeferredItem<Item> HIVE = ITEMS.registerSimpleItem("guard_hive");
    static final DeferredItem<Item> DRONE = ITEMS.registerSimpleItem("quiet_drone");
    static final DeferredItem<Item> WOLF = ITEMS.registerSimpleItem("loyal_collar");
    static final DeferredItem<Item> HORNS = ITEMS.registerSimpleItem("ram_horns");
    static final DeferredItem<Item> AURA = ITEMS.registerSimpleItem("ember_aura");
    static final DeferredItem<Item> LENS = ITEMS.registerSimpleItem("wide_lens");
    static final DeferredItem<Item> CLOVER = ITEMS.registerSimpleItem("lucky_clover");
    static final DeferredItem<Item> SIGIL = ITEMS.registerSimpleItem("crimson_mark");
    static final DeferredItem<Item> FLYWHEEL = ITEMS.registerSimpleItem("time_flywheel");

    // помощники
    private final Map<UUID, List<Mob>> cats = new HashMap<>();
    private final Map<UUID, List<Mob>> bees = new HashMap<>();
    private final Map<UUID, List<Mob>> drones = new HashMap<>();
    private record WolfSlot(UUID owner, int slot) {}
    private final Map<WolfSlot, Mob> wolves = new HashMap<>();
    private final Map<WolfSlot, Integer> wolfDelay = new HashMap<>();
    private final List<Anvil> anvils = new ArrayList<>();
    private Mob keeper;

    private static class Anvil {
        final ServerPlayer player;
        final LivingEntity target;
        final String tag = "gz_anvil_" + UUID.randomUUID().toString().substring(0, 8);
        double height = 14;

        Anvil(ServerPlayer player, LivingEntity target) {
            this.player = player;
            this.target = target;
        }
    }

    static final DeferredItem<Item> FEATHER = ITEMS.registerSimpleItem("cloud_feather");

    // полоски здоровья: текст, сидящий на враге
    private static class Bar {
        Entity display;
        int shown = -1;
    }
    private final Map<LivingEntity, Bar> bars = new HashMap<>();


    // купол-убежище
    private static final int DOME = 5;
    private final Map<BlockPos, BlockState> domeBlocks = new java.util.LinkedHashMap<>();
    private BlockPos domePos;
    private ServerLevel domeLevel;
    private boolean domeEntered;
    private int domeCooldown;

    static final DeferredItem<Item> HOME = ITEMS.registerSimpleItem("home_potion");
    static final DeferredItem<Item> PEARL = ITEMS.registerSimpleItem("endless_pearl");


    private final Map<UUID, Integer> safeFall = new HashMap<>();

    static final DeferredItem<Item> SPIT = ITEMS.registerSimpleItem("llama_spit");

    private static final String HERDER = "Погонщик лам";
    private Mob herder;
    private int herderTimer, nextHerder, nextGolem;
    private final List<Stolen> stolen = new ArrayList<>();
    private final List<Build> builds = new ArrayList<>();
    private final Map<Mob, Golem> golems = new HashMap<>();
    private final List<Shell> shells = new ArrayList<>();
    private final Map<UUID, Integer> aegis = new HashMap<>();
    private final List<Lob> lobs = new ArrayList<>();
    private final Map<Mob, Integer> fuses = new HashMap<>();

    private static class Lob {
        ServerLevel level;
        Vec3 from, to;
        ItemEntity egg;
        int time;
    }

    private static String kind(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getPath();
    }

    // яйцо летит навесом, а на земле заранее видно, куда оно упадёт
    private void lob(ServerLevel level, Mob chicken, ServerPlayer target) {
        Lob lob = new Lob();
        lob.level = level;
        lob.from = chicken.position().add(0, 0.8, 0);
        lob.to = target.position();
        lob.egg = new ItemEntity(level, lob.from.x, lob.from.y, lob.from.z, new ItemStack(Items.EGG));
        lob.egg.setNeverPickUp();
        lob.egg.setNoGravity(true);
        lob.egg.addTag("gz_pet");
        level.addFreshEntity(lob.egg);
        lobs.add(lob);
        at(level, chicken.getX(), chicken.getY(), chicken.getZ(), "playsound minecraft:entity.egg.throw hostile @a ~ ~ ~ 1.5 0.8");
    }

    private void lobTick() {
        for (Iterator<Lob> it = lobs.iterator(); it.hasNext(); ) {
            Lob lob = it.next();
            double part = ++lob.time / 40.0;
            Vec3 point = lob.from.lerp(lob.to, part).add(0, Math.sin(part * Math.PI) * 5, 0);
            lob.egg.setDeltaMovement(point.subtract(lob.egg.position()));
            lob.egg.setPos(point.x, point.y, point.z);
            lob.egg.needsSync = true;
            if (lob.time % 4 == 0) {
                for (int i = 0; i < 12; i++) {
                    double angle = i * Math.PI / 6;
                    at(lob.level, lob.to.x + Math.cos(angle) * 1.6, lob.to.y + 0.15, lob.to.z + Math.sin(angle) * 1.6,
                            "particle minecraft:flame ~ ~ ~ 0 0 0 0 1 force");
                }
            }
            if (lob.time < 40) continue;
            it.remove();
            lob.egg.discard();
            at(lob.level, lob.to.x, lob.to.y + 0.3, lob.to.z, "particle minecraft:item_snowball ~ ~ ~ 0.8 0.2 0.8 0.1 30 force");
            at(lob.level, lob.to.x, lob.to.y + 0.3, lob.to.z, "particle minecraft:explosion ~ ~ ~ 0.3 0.1 0.3 0 2 force");
            at(lob.level, lob.to.x, lob.to.y, lob.to.z, "playsound minecraft:entity.turtle.egg_break hostile @a ~ ~ ~ 2 1");
            for (ServerPlayer p : lob.level.getServer().getPlayerList().getPlayers()) {
                if (p.level() == lob.level && p.isAlive() && !inDome(p) && p.position().distanceTo(lob.to) < 1.8) {
                    p.hurtServer(lob.level, lob.level.damageSources().explosion(null, null), 5);
                }
            }
        }
    }

    // свинья раздувается и лопается; убитая тоже лопается, но без урона
    private void fuseTick() {
        for (var it = fuses.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Mob pig = entry.getKey();
            ServerLevel level = (ServerLevel) pig.level();
            int left = entry.getValue() - 1;
            if (left > 0 && pig.isAlive()) {
                entry.setValue(left);
                if (left % 4 == 0) {
                    at(level, pig.getX(), pig.getY() + 0.7, pig.getZ(), "particle minecraft:angry_villager ~ ~ ~ 0.5 0.4 0.5 0 4 force");
                    at(level, pig.getX(), pig.getY() + 0.5, pig.getZ(), "particle minecraft:flame ~ ~ ~ 0.4 0.3 0.4 0.03 10 force");
                }
                continue;
            }
            it.remove();
            boolean boom = pig.isAlive();
            double x = pig.getX(), y = pig.getY() + 0.5, z = pig.getZ();
            at(level, x, y, z, "particle minecraft:explosion_emitter ~ ~ ~ 0 0 0 0 1 force");
            at(level, x, y, z, "particle minecraft:flame ~ ~ ~ 0.3 0.3 0.3 0.35 80 force");
            at(level, x, y, z, "particle minecraft:large_smoke ~ ~ ~ 0.8 0.5 0.8 0.08 50 force");
            at(level, x, y, z, "particle minecraft:damage_indicator ~ ~ ~ 1 0.6 1 0.2 30 force");
            at(level, x, y, z, "particle minecraft:firework ~ ~ ~ 0.2 0.2 0.2 0.25 50 force");
            at(level, x, y, z, "playsound minecraft:entity.generic.explode hostile @a ~ ~ ~ 2 1.3");
            at(level, x, y, z, "playsound minecraft:entity.pig.death hostile @a ~ ~ ~ 2 0.7");
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                if (p.level() != level || !p.isAlive() || inDome(p) || p.distanceTo(pig) > 4.5) continue;
                p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 0));
                if (boom) p.hurtServer(level, level.damageSources().explosion(null, null), 5);
            }
            pig.discard();
        }
    }

    private record Stolen(UUID owner, int item) {}

    private static class Build {
        final ServerLevel level;
        final BlockPos pos;
        final List<BlockPos> placed = new ArrayList<>();
        int time;

        void clear() {
            for (BlockPos pos : placed) {
                if (level.getBlockState(pos).is(Blocks.IRON_BLOCK)) level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState());
            }
            placed.clear();
        }

        Build(ServerLevel level, BlockPos pos) {
            this.level = level;
            this.pos = pos;
        }
    }

    private static boolean foe(Entity e) {
        return e instanceof EnderDragon || e instanceof Enemy || e != null && e.entityTags().contains("gz_mob");
    }

    static final DeferredItem<Item> METRONOME = ITEMS.registerSimpleItem("battle_metronome");
    static final DeferredItem<Item> SNEAKERS = ITEMS.registerSimpleItem("rush_sneakers");
    static final DeferredItem<Item> ECHO = ITEMS.registerSimpleItem("echo_strike");
    static final DeferredItem<Item> FRENZY = ITEMS.registerSimpleItem("frenzy_crown");

    static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, "gz");
    static final List<Supplier<SoundEvent>> MUSIC = music();

    private static List<Supplier<SoundEvent>> music() {
        List<Supplier<SoundEvent>> list = new ArrayList<>();
        for (int track = 1; track <= 3; track++) {
            for (int layer = 0; layer < 4; layer++) list.add(sound("t" + track + "_" + layer));
        }
        return list;
    }

    private static Supplier<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("gz", name)));
    }

    static final DeferredItem<Item> SHOTGUN = ITEMS.registerSimpleItem("shotgun");

    static final DeferredItem<Item> WHISTLE = ITEMS.registerSimpleItem("pack_whistle");
    static final DeferredItem<Item> AUTO_BOW = ITEMS.registerSimpleItem("auto_bow");
    static final DeferredItem<Item> AEGIS = ITEMS.registerSimpleItem("aegis");

    static final DeferredItem<Item> SKATEBOARD = ITEMS.registerSimpleItem("skateboard");

    static final DeferredItem<Item> CHOP_CHEST = ITEMS.registerSimpleItem("chop_chest");
    static final DeferredItem<Item> CHOP_BOOTS = ITEMS.registerSimpleItem("chop_boots");
    static final DeferredItem<Item> ARCHER_JACKET = ITEMS.registerSimpleItem("archer_jacket");
    static final DeferredItem<Item> ARCHER_BOOTS = ITEMS.registerSimpleItem("archer_boots");
    static final DeferredItem<Item> STORM_CROWN = ITEMS.registerSimpleItem("storm_crown");
    static final DeferredItem<Item> STORM_ROBE = ITEMS.registerSimpleItem("storm_robe");
    static final DeferredItem<Item> GUARD_SHIELD = ITEMS.registerSimpleItem("guard_shield");
    static final DeferredItem<Item> GUARD_HELM = ITEMS.registerSimpleItem("guard_helm");
    static final DeferredItem<Item> GUARD_PLATE = ITEMS.registerSimpleItem("guard_plate");
    static final DeferredItem<Item> GUARD_LEGS = ITEMS.registerSimpleItem("guard_legs");
    static final DeferredItem<Item> SPEAR_CUIRASS = ITEMS.registerSimpleItem("spear_cuirass");
    static final DeferredItem<Item> SPEAR_LEGS = ITEMS.registerSimpleItem("spear_legs");
    static final DeferredItem<Item> MACE_HELM = ITEMS.registerSimpleItem("mace_helm");
    static final DeferredItem<Item> MACE_BOOTS = ITEMS.registerSimpleItem("mace_boots");
    static final DeferredItem<Item> ANGLER_HAT = ITEMS.registerSimpleItem("angler_hat");
    static final DeferredItem<Item> ANGLER_WADERS = ITEMS.registerSimpleItem("angler_waders");


    static final DeferredItem<Item> REACH = ITEMS.registerSimpleItem("long_grip");
    static final DeferredItem<Item> ARC = ITEMS.registerSimpleItem("moon_arc");
    static final DeferredItem<Item> GLASS = ITEMS.registerSimpleItem("glass_oath");
    static final DeferredItem<Item> CLOCK = ITEMS.registerSimpleItem("lead_clock");

    private static final List<DeferredItem<Item>> GEAR = List.of(
            CHOP_CHEST, CHOP_BOOTS, ARCHER_JACKET, ARCHER_BOOTS, STORM_CROWN, STORM_ROBE, GUARD_SHIELD, GUARD_HELM,
            GUARD_PLATE, GUARD_LEGS, SPEAR_CUIRASS, SPEAR_LEGS, MACE_HELM, MACE_BOOTS, ANGLER_HAT, ANGLER_WADERS);

    static final List<DeferredItem<Item>> ARTIFACTS = List.of(BEE, BATTERY, LEECH, BOOTS, CANDLE,
            HEEL, ANCHOR, SCARF, FLINT, POWDER, THORNS, HEART, SANDALS, COIN, SEAL,
            ROCKETS, FANG, WARD, MAGNET, SHIELD, BLEED,
            ANVIL, HIVE, DRONE, WOLF, HORNS, AURA, LENS, CLOVER, SIGIL, FLYWHEEL, FEATHER, SPIT,
            METRONOME, SNEAKERS, ECHO, FRENZY, AEGIS,
            CHOP_CHEST, CHOP_BOOTS, ARCHER_JACKET, ARCHER_BOOTS, STORM_CROWN, STORM_ROBE, GUARD_SHIELD, GUARD_HELM, GUARD_PLATE, GUARD_LEGS, SPEAR_CUIRASS, SPEAR_LEGS, MACE_HELM, MACE_BOOTS, ANGLER_HAT, ANGLER_WADERS, AUTO_BOW, WHISTLE, GLASS, CLOCK, REACH, ARC);

    static int index(Item item) {
        for (int i = 0; i < ARTIFACTS.size(); i++) {
            if (ARTIFACTS.get(i).get() == item) return i;
        }
        return -1;
    }

    // артефакты, поглощённые игроком
    private final Map<UUID, int[]> owned = new HashMap<>();
    private final List<Pending> pending = new ArrayList<>();

    private record Pending(int time, UUID player, String type, boolean elite, double x, double z, int hp) {}

    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("gz");
    static final DeferredBlock<Block> BRIDGE = BLOCKS.registerBlock("infinite_block",
            props -> new Block(props) {
                @Override
                protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
                    super.onPlace(state, level, pos, old, moving);
                    if (level instanceof ServerLevel server && !old.is(this)) server.scheduleTick(pos, this, 100);
                }

                @Override
                protected void tick(BlockState state, ServerLevel level, BlockPos pos, net.minecraft.util.RandomSource random) {
                    if (level.getBlockState(pos).is(this)) level.removeBlock(pos, false);
                }
            }, props -> props.strength(-1, 3600000).noLootTable().lightLevel(state -> 9));
    static final DeferredItem<Item> BRIDGE_ITEM = ITEMS.registerItem("infinite_block",
            props -> new net.minecraft.world.item.BlockItem(BRIDGE.get(), props.stacksTo(1)) {
                @Override
                public net.minecraft.world.InteractionResult place(net.minecraft.world.item.context.BlockPlaceContext context) {
                    ItemStack stack = context.getItemInHand();
                    int original = stack.getCount();
                    var result = super.place(context);
                    stack.setCount(original);
                    return result;
                }
            });

    static final DeferredBlock<Block> CACHE = BLOCKS.registerSimpleBlock("meteor_cache",
            props -> props.strength(-1, 3600000).lightLevel(state -> 12).noOcclusion());

    private final Map<BlockPos, int[]> caches = new HashMap<>();
    private final java.util.Set<ServerLevel> beaconLevels = new java.util.HashSet<>();
    private final Map<UUID, BlockPos> opened = new HashMap<>();
    private final List<Meteor> meteors = new ArrayList<>();
    private int nextChest, nextBoss;

    private static class Meteor {
        final BlockPos target;
        final ServerLevel level;
        final String tag = "gz_meteor_" + UUID.randomUUID().toString().substring(0, 8);
        double height;

        Meteor(ServerLevel level, BlockPos target) {
            this.level = level;
            this.target = target;
            this.height = level.dimensionType().hasCeiling() ? 10 : 45;
        }
    }

    static final DeferredBlock<Block> SHRINE = BLOCKS.registerSimpleBlock("blood_shrine",
            props -> props.strength(-1, 3600000).lightLevel(state -> 10).noOcclusion());

    private final Map<UUID, int[]> offers = new HashMap<>();
    private final Map<UUID, Integer> due = new HashMap<>();
    private final Map<UUID, int[]> grinder = new HashMap<>(); // очки, цель
    private final List<Rocket> rockets = new ArrayList<>();

    // мини-события: 1 алтарь, 2 круг, 3 беглец, 4 охота
    private int event, eventTime, eventProgress, eventGoal, nextEvent;
    private BlockPos eventPos = BlockPos.ZERO;
    private ServerLevel eventLevel;

    private static class Rocket {
        final ServerLevel level;
        final LivingEntity target;
        final float damage;
        double x, y, z;
        int age;
        final ServerPlayer owner;
        boolean gem, spit;

        Rocket(ServerPlayer p, LivingEntity target, float damage) {
            this.owner = p;
            this.level = p.level();
            this.target = target;
            this.damage = damage;
            x = p.getX();
            y = p.getY() + 2.2;
            z = p.getZ();
        }
    }

    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "gz");

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gz"))
                .icon(() -> new ItemStack(BATTERY.get()))
                .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
                .build());
    }

    private static class Style {
        int combo, timer, comboDelay, slideTicks, dodge, dodgeCooldown;
        int move; // 0 ничего, 1 подкат, 2 удар вниз
        int landingGrace;
        double divePeak;
        double peak; // высшая точка полёта
    }

    private final Map<UUID, Style> styles = new HashMap<>();

    static final String BOSS = "Хранитель грозы";
    static final String ELITE = "Элита";
    static final String RUNNER = "Золотой беглец";

    private boolean running, bossAlive;
    private int ticks, stage;

    public Gz(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
        BLOCKS.register(modBus);
        SOUNDS.register(modBus);
        NeoForge.EVENT_BUS.addListener(this::openCache);
        NeoForge.EVENT_BUS.addListener(this::talk);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent e) -> {
            if (e.getEntity().entityTags().contains("gz_rapper")) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ExplosionEvent.Detonate e) -> {
            if (!running) return;
            // у алтаря арена не разрушается вовсе, порталы - нигде
            e.getAffectedBlocks().removeIf(pos -> portalBlock(e.getLevel().getBlockState(pos))
                    || quest == 4 && e.getLevel().dimensionType().hasCeiling() && pos.closerThan(questPos, 32));
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDestroyBlockEvent e) -> {
            if (running && (portalBlock(e.getState()) || e.getEntity() == keeper)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent e) -> {
            if (running && e.getEntity() instanceof Mob mob && !mob.entityTags().contains("gz_pet")) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> {
            if (running) run(e.getServer(), "gamerule natural_health_regeneration true");
            endEvent();
            resetFinale();
            clearPets();
            clearBars();
            removeDome(false);
            builds.forEach(Build::clear);
            clearCaches(e.getServer());
        });
        modBus.addListener((RegisterPayloadHandlersEvent e) -> {
            var registrar = e.registrar("8");
            registrar.playToServer(MovePayload.TYPE, MovePayload.CODEC, this::move);
            registrar.playToClient(ItemsPayload.TYPE, ItemsPayload.CODEC);

            registrar.playToClient(StatePayload.TYPE, StatePayload.CODEC);
            registrar.playToClient(ChoicePayload.TYPE, ChoicePayload.CODEC);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.EntityTickEvent.Pre e) -> {
            if (e.getEntity().level() instanceof ServerLevel && !orbits.isEmpty() && orbits.containsKey(e.getEntity())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent e) -> {
            if (!(e.getEntity().level() instanceof ServerLevel)) return;
            if (rain != null && rain.stand == e.getEntity()) {
                e.setInvulnerable(true);
                return;
            }
            if (!orbits.containsKey(e.getEntity())) return;
            e.setInvulnerable(true);
            if (e.getSource().getEntity() instanceof ServerPlayer p) launchCrystal(e.getEntity(), p);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.ProjectileImpactEvent e) -> {
            if (e.getProjectile().level() instanceof ServerLevel && e.getRayTraceResult() instanceof net.minecraft.world.phys.EntityHitResult hit
                    && orbits.containsKey(hit.getEntity()) && e.getProjectile().getOwner() instanceof ServerPlayer p) {
                launchCrystal(hit.getEntity(), p);
                if (e.getProjectile().entityTags().contains("gz_arrow")) {
                    e.setCanceled(true);
                    e.getProjectile().discard();
                }
            }
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.AttackEntityEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && orbits.containsKey(e.getTarget())) {
                launchCrystal(e.getTarget(), p);
                e.setCanceled(true);
                return;
            }
            if (running && e.getEntity() instanceof ServerPlayer p && hero(p).role == Role.CATS) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingFallEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && style(p).move == 2) e.setDamageMultiplier(0);
        });
        NeoForge.EVENT_BUS.addListener(this::dodge);
        NeoForge.EVENT_BUS.addListener(this::boost);
        NeoForge.EVENT_BUS.addListener(this::shield);
        NeoForge.EVENT_BUS.addListener(this::useItem);
        // во время забега портал нельзя зажечь самому
        NeoForge.EVENT_BUS.addListener((BlockEvent.PortalSpawnEvent e) -> {
            if (running) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::death);
        NeoForge.EVENT_BUS.addListener(this::damage);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { choosing = false; running = false; bossAlive = false; styles.clear(); owned.clear(); pending.clear(); meteors.clear(); caches.clear(); opened.clear(); offers.clear(); due.clear(); grinder.clear(); rockets.clear(); heroes.clear(); hits.clear(); bleeding.clear(); bees.clear(); drones.clear(); wolves.clear(); wolfDelay.clear(); anvils.clear(); stolen.clear(); chases.clear(); beaconLevels.clear(); builds.clear(); golems.clear(); shells.clear(); aegis.clear(); lobs.clear(); fuses.clear(); gunners.clear(); arrows.clear(); swings.clear(); rapper = null; board = null; bubble = null; herder = null; safeFall.clear(); bars.clear(); keeper = null; quest = 0; reflected.clear(); event = 0; });
    }

    private static void run(MinecraftServer server, String command) {
        server.getCommands().performPrefixedCommand(
                server.createCommandSourceStack().withSuppressedOutput(), command);
    }

    private static void say(MinecraftServer server, String text) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            p.sendSystemMessage(Component.literal("[Забег] " + text));
        }
    }

    private void commands(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("zabeg")
            .then(Commands.literal("start").executes(c -> {
                startRun(c.getSource().getServer());
                return 1;
            }))
            .then(Commands.literal("stop").executes(c -> {
                stop(c.getSource().getServer(), "Забег остановлен");
                return 1;
            }))
            .then(Commands.literal("chest").executes(c -> {
                if (!running) return 0;
                dropNear(c.getSource().getPlayerOrException());
                return 1;
            }))
            .then(Commands.literal("event").executes(c -> {
                if (!running || Gz.this.event != 0) return 0;
                startEvent(c.getSource().getPlayerOrException());
                return 1;
            }))
            .then(Commands.literal("llama").executes(c -> {
                var online = c.getSource().getServer().getPlayerList().getPlayers();
                if (!running || online.isEmpty() || herder != null) return 0;
                spawnHerder(online.get(0));
                return 1;
            }))
            .then(Commands.literal("golem").executes(c -> {
                var online = c.getSource().getServer().getPlayerList().getPlayers();
                if (!running || online.isEmpty()) return 0;
                buildGolem(online.get(0));
                return 1;
            }))
            .then(Commands.literal("squid").executes(c -> {
                if (!running || quest == 9 || squid != null) return 0;
                return spawnSquid(c.getSource().getPlayerOrException()) ? 1 : 0;
            }))
            .then(Commands.literal("skater").executes(c -> {
                var online = c.getSource().getServer().getPlayerList().getPlayers();
                if (!running || online.isEmpty() || rapper != null) return 0;
                spawnRapper(online.get(0));
                return 1;
            }))
            .then(Commands.literal("boss").executes(c -> {
                if (!running || bossAlive) return 0;
                spawnBoss(c.getSource().getServer(), c.getSource().getPlayerOrException());
                return 1;
            })));
    }


    private static final String MARK = " ⚡";

    private final java.util.Set<UUID> reflected = new java.util.HashSet<>();
    enum Role {
        AXE("Рубака", Items.IRON_AXE, "Топор", "Каждый третий удар вблизи лечит на 2 ОЗ.", "Вихрь", "Урон и отбрасывание в радиусе 5 блоков.", 10),
        BOW("Стрелок", Items.BOW, "Лук", "Стрелы наносят на 35% больше урона с 8 блоков.", "Залп", "По стреле в пять ближайших врагов.", 9),
        STORM("Грозовед", Items.STONE_SWORD, "Клинок", "+20% к базовому шансу цепной молнии.", "Гроза", "Разряд по восьми целям в радиусе 12 блоков.", 14),
        GUARD("Страж", Items.IRON_SWORD, "Меч", "+8 ОЗ и 15% защиты от урона.", "Оплот", "На 5 секунд защищает себя и союзников рядом.", 18),
        SPEAR("Копейщик", Items.IRON_SPEAR, "Копьё", "+45% урона в ближнем бою с 3 блоков.", "Прорыв", "Рывок по взгляду и удар по врагам на пути.", 8),
        MACE("Булавоносец", Items.MACE, "Булава", "+50% урона в ближнем бою в воздухе.", "Подброс", "Взлёт для удара с высоты без урона от падения.", 9),
        FISHER("Рыбак", Items.TRIDENT, "Трезубец и удочка", "+30% к удаче для срабатывания эффектов.", "Невод", "Стягивает и замедляет врагов в радиусе 10 блоков.", 12),
        CATS("Кошатник", Items.COD, "Один боевой кот", "Сам не атакует. +1 кот каждые 3 уровня, до 5.", "Кошачий зов", "На 8 с зовёт ещё 3 котов и ускоряет их атаки.", 18);

        final String title, kit, passive, skill, info;
        final Item weapon;
        final int seconds;

        Role(String title, Item weapon, String kit, String passive, String skill, String info, int seconds) {
            this.title = title;
            this.weapon = weapon;
            this.kit = kit;
            this.passive = passive;
            this.skill = skill;
            this.info = info;
            this.seconds = seconds;
        }
    }

    private boolean choosing;
    private int timeout;

    private void startRun(MinecraftServer s) {
        if (running) stop(s, "Прошлый забег завершён");
        heroes.clear();
        styles.clear();
        swings.clear();
        var players = s.getPlayerList().getPlayers().stream().filter(p -> !p.isSpectator()).toList();
        choosing = !players.isEmpty();
        timeout = players.size() > 1 ? 900 : 0;
        for (var p : players) showClasses(p);
    }

    private void showClasses(ServerPlayer p) {
        hero(p).prompted = true;
        PacketDistributor.sendToPlayer(p, new ChoicePayload(List.of(-3, choosing ? timeout : 0)));
    }

    private void chooseRole(ServerPlayer p, int id) {
        if ((!choosing && !running) || p.isSpectator() || id < 0 || id >= Role.values().length) return;
        Hero h = hero(p);
        if (h.role != null) return;
        h.role = Role.values()[id];
        if (running) equip(p);
        else p.sendSystemMessage(Component.literal(h.role.title + " выбран. Ждём остальных игроков."));
    }

    private void lobby(MinecraftServer s, List<ServerPlayer> players) {
        var active = players.stream().filter(p -> !p.isSpectator()).toList();
        if (active.isEmpty()) return;
        for (var p : active) if (!hero(p).prompted) showClasses(p);
        if (active.stream().anyMatch(p -> hero(p).role == null)) {
            if (timeout == 0 || --timeout > 0) return;
            for (var p : active) if (hero(p).role == null) {
                hero(p).role = Role.AXE;
                PacketDistributor.sendToPlayer(p, new ChoicePayload(List.of(-4)));
            }
        }
        choosing = false;
        beginRun(s);
        startQuest(active.get(0));
        for (var p : active) equip(p);
    }

    private void equip(ServerPlayer p) {
        Role role = hero(p).role;
        hero(p).equipped = true;
        removeKit(p);
        if (role != Role.CATS) give(p, gear(role.weapon, role.title + " — " + role.kit, hero(p).level));
        if (role == Role.FISHER) give(p, gear(Items.FISHING_ROD, "Крюк", 0));
        give(p, multitool(p, 0));
        give(p, gear(BRIDGE_ITEM.get(), "Бесконечный блок", 0));
        give(p, new ItemStack(HOME.get(), 2));
        applyStats(p);
        sync(p);
        p.setHealth(p.getMaxHealth());
        sendState(p);
    }

    private void ability(ServerPlayer p) {
        Hero h = hero(p);
        Role role = h.role;
        if (!running || role == null || !p.isAlive() || p.isSpectator() || h.cooldown > 0) return;
        double range = switch (role) {
            case BOW -> 24;
            case STORM -> 12;
            case FISHER -> 10;
            case SPEAR -> 7;
            default -> 5;
        };
        var targets = enemies(p, p.getBoundingBox().inflate(range)).stream()
                .filter(e -> !(e instanceof ServerPlayer) && !p.isAlliedTo(e)
                        && p.distanceToSqr(e) <= range * range && p.hasLineOfSight(e))
                .sorted(java.util.Comparator.comparingDouble(p::distanceToSqr)).toList();
        if (targets.isEmpty() && (role == Role.AXE || role == Role.BOW || role == Role.STORM || role == Role.FISHER)) {
            p.sendSystemMessage(Component.literal("Нет видимых врагов в радиусе " + (int) range));
            return;
        }
        switch (role) {
            case AXE -> {
                for (var e : targets) {
                    var v = e.position().subtract(p.position()).normalize();
                    e.push(v.x, 0.4, v.z);
                    hits.add(new Hit(p, e, 12, 0));
                }
            }
            case BOW -> targets.stream().limit(5).forEach(e -> shootArrow(p, e, true));
            case STORM -> targets.stream().limit(8).forEach(e -> {
                hits.add(new Hit(p, e, 10, 0));
                at(p.level(), e.getX(), e.getY() + 1, e.getZ(),
                        "particle minecraft:electric_spark ~ ~ ~ 0.3 0.8 0.3 0.1 40 force");
            });
            case GUARD -> {
                for (var ally : p.level().players()) {
                    if (!ally.isSpectator() && p.distanceToSqr(ally) <= 64)
                        ally.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 100, 1));
                }
            }
            case SPEAR -> {
                Vec3 dir = p.getLookAngle();
                launch(p, dir.scale(1.7).add(0, 0.2, 0));
                for (var e : targets)
                    if (e.getBoundingBox().inflate(1.2).clip(p.getEyePosition(), p.getEyePosition().add(dir.scale(7))).isPresent()
                            || e.distanceTo(p) < 1.5) hits.add(new Hit(p, e, 15, 0));
            }
            case MACE -> launch(p, new Vec3(0, 1.15, 0));
            case CATS -> h.rush = 160;
            case FISHER -> {
                for (var e : targets) {
                    Vec3 v = p.position().subtract(e.position()).normalize().scale(1.3);
                    e.setDeltaMovement(v.x, 0.35, v.z);
                    e.needsSync = true;
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 2));
                    hits.add(new Hit(p, e, 7, 0));
                }
            }
        }
        h.cooldown = Math.max(10, (int) Math.round(role.seconds * (20 - Math.min(8, h.level / 3))
                * Math.pow(0.6, count(p, CLOCK.get()))));
        at(p.level(), p.getX(), p.getY(), p.getZ(), "particle minecraft:crit ~ ~1 ~ 0.6 0.4 0.6 0.2 24 force");
        sendState(p);
    }

    private void beginRun(MinecraftServer s) {
        run(s, "team add gz_run_cats");
        run(s, "team modify gz_run_cats collisionRule never");
                run(s, "kill @e[tag=gz_mob]");
                running = true; bossAlive = false; owned.clear(); pending.clear(); ticks = 0; stage = 1;
        stolen.clear(); builds.clear(); herder = null;
        nextHerder = 3600;
        nextGolem = 2000;
        nextRapper = 2400;
        removeRapper();
                clearCaches(s);
                endEvent();
                offers.clear(); due.clear(); grinder.clear(); rockets.clear();
                run(s, "gamerule natural_health_regeneration false");
                nextEvent = 1200;
                nextChest = 300;
                nextBoss = 3000 + s.overworld().getRandom().nextInt(1800);
                say(s, "Начали! Следи за таймерами: с неба падают тайники и приходят боссы.");
                }

    private static void dropAt(ServerPlayer p, ItemStack stack) {
        p.level().addFreshEntity(new ItemEntity(p.level(), p.getX(), p.getY() + 0.5, p.getZ(), stack));
    }

    private static ItemStack gear(Item item, String name, int level) {
        ItemStack stack = new ItemStack(item);
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name + (level > 0 ? " +" + level : "") + MARK));
        stack.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        if (level >= 5) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return stack;
    }

    private static void give(ServerPlayer p, ItemStack stack) {
        if (!p.getInventory().add(stack)) dropAt(p, stack);
    }

    // кирка, которая копает и как лопата
    private static ItemStack multitool(ServerPlayer p, int level) {
        Item[] tiers = {Items.STONE_PICKAXE, Items.COPPER_PICKAXE, Items.IRON_PICKAXE,
                Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE, Items.NETHERITE_PICKAXE};
        ItemStack stack = gear(tiers[level], "Кирко-лопата", level);
        var blocks = p.level().registryAccess().lookupOrThrow(Registries.BLOCK);
        float speed = 5 + 2 * level;
        stack.set(DataComponents.TOOL, new Tool(List.of(
                Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_PICKAXE), speed),
                Tool.Rule.minesAndDrops(blocks.getOrThrow(BlockTags.MINEABLE_WITH_SHOVEL), speed)), 1, 0, true));
        return stack;
    }


    private static void removeKit(ServerPlayer p) {
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            var name = stack.get(DataComponents.CUSTOM_NAME);
            if (name != null && name.getString().endsWith(MARK)) p.getInventory().setItem(i, ItemStack.EMPTY);
        }
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            var name = p.getItemBySlot(slot).get(DataComponents.CUSTOM_NAME);
            if (name != null && name.getString().endsWith(MARK)) p.setItemSlot(slot, ItemStack.EMPTY);
        }
    }



    private final Map<UUID, Integer> swings = new HashMap<>();
    private final Map<Entity, Integer> arrows = new HashMap<>();

    private boolean classWeapon(Hero h, ItemStack stack) {
        if (h.role == null || h.role == Role.CATS || !stack.is(h.role.weapon)) return false;
        Component name = stack.get(DataComponents.CUSTOM_NAME);
        return name != null && name.getString().startsWith(h.role.title + " — ") && name.getString().endsWith(MARK);
    }

    private void upgradeWeapon(ServerPlayer p, Hero h) {
        if (h.role == null || h.role == Role.CATS) return;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (!classWeapon(h, stack)) continue;
            stack.set(DataComponents.CUSTOM_NAME, Component.literal(h.role.title + " — " + h.role.kit + " +" + h.level + MARK));
            if (h.level >= 5) stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
    }

    private double reachBonus(ServerPlayer p) {
        return Math.min(5, count(p, REACH.get())) * 0.75;
    }

    private LivingEntity nearest(ServerPlayer p, double range) {
        return enemies(p, p.getBoundingBox().inflate(range + 1)).stream()
                .filter(e -> !(e instanceof ServerPlayer) && !p.isAlliedTo(e)
                        && e.getBoundingBox().distanceToSqr(p.getEyePosition()) <= range * range
                        && p.hasLineOfSight(e))
                .min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    private void autoFight(ServerPlayer p) {
        int wait = swings.getOrDefault(p.getUUID(), 0);
        if (wait > 0) {
            swings.put(p.getUUID(), wait - 1);
            return;
        }
        if (!p.isAlive() || p.isSpectator() || p.isUsingItem()) return;
        ItemStack held = p.getMainHandItem();
        String key = BuiltInRegistries.ITEM.getKey(held.getItem()).getPath();
        boolean spear = key.endsWith("_spear");
        if (!(spear || key.endsWith("_sword") || key.endsWith("_axe")
                || held.is(Items.MACE) || held.is(Items.TRIDENT) || held.is(Items.BOW))) return;
        if (held.is(Items.BOW)) {
            LivingEntity target = nearest(p, 24);
            if (target == null) return;
            shootArrow(p, target, classWeapon(hero(p), held));
            double speed = Math.max(p.getAttributeValue(Attributes.ATTACK_SPEED), 1);
            if (classWeapon(hero(p), held)) speed *= 1 + 0.04 * hero(p).level;
            swings.put(p.getUUID(), Math.max(4, (int) (16 * 4 / speed / shotSpeed(p))));
        } else {
            LivingEntity target = nearest(p, (spear ? 4.8 : 3.6) + reachBonus(p));
            if (target == null) return;
            if (target instanceof EnderDragon dragon) {
                Entity part = Arrays.stream(dragon.getParts()).min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
                if (part != null) p.attack(part);
            } else p.attack(target);
            var animation = held.get(DataComponents.ATTACK_ANIMATION);
            if (animation != null) p.swing(InteractionHand.MAIN_HAND, animation, true);
            swings.put(p.getUUID(), Math.max(4, (int) Math.ceil(p.getCurrentItemAttackStrengthDelay())));
        }
    }

    private void shootArrow(ServerPlayer p, LivingEntity target) {
        shootArrow(p, target, false);
    }

    private void shootArrow(ServerPlayer p, LivingEntity target, boolean classBow) {
        fireArrow(p, target, classBow);
        int jacket = count(p, ARCHER_JACKET.get());
        if (jacket > 0 && p.getRandom().nextFloat() < 1 - Math.pow(0.7, jacket)) {
            var other = enemies(p, p.getBoundingBox().inflate(24)).stream()
                    .filter(e -> e != target && !p.isAlliedTo(e) && p.hasLineOfSight(e) && p.distanceToSqr(e) <= 576)
                    .min(java.util.Comparator.comparingDouble(p::distanceToSqr)).orElse(target);
            fireArrow(p, other, classBow);
        }
    }

    private void fireArrow(ServerPlayer p, LivingEntity target, boolean classBow) {
        var entity = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("arrow"))
                .create(p.level(), EntitySpawnReason.COMMAND);
        if (!(entity instanceof Projectile arrow)) return;
        arrow.setOwner(p);
        arrow.snapTo(p.getX(), p.getEyeY() - 0.15, p.getZ(), p.getYRot(), p.getXRot());
        arrow.addTag("gz_arrow");
        if (classBow) arrow.addTag("gz_class_bow");
        Vec3 to = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(arrow.position());
        double flight = to.length() / 3;
        arrow.shoot(to.x, to.y + 0.025 * flight * flight, to.z, 3f, 0.5f);
        p.level().addFreshEntity(arrow);
        arrows.put(arrow, 40);
        at(p.level(), p.getX(), p.getY(), p.getZ(), "playsound minecraft:entity.arrow.shoot player @a ~ ~ ~ 0.8 1.2");
    }

    // стрелы не копятся и не подбираются
    private void arrowTick() {
        for (var it = arrows.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            entry.setValue(entry.getValue() - 1);
            if (entry.getValue() > 0 && !entry.getKey().isRemoved()) continue;
            entry.getKey().discard();
            it.remove();
        }
    }



    // во время рывка снаряды летят обратно и бьют в несколько раз сильнее
    private void reflect(ServerPlayer p) {
        for (Projectile shot : p.level().getEntitiesOfClass(Projectile.class, p.getBoundingBox().inflate(3.5),
                e -> e.isAlive() && e.getOwner() != p && !reflected.contains(e.getUUID()))) {
            var owner = shot.getOwner();
            var direction = owner != null
                    ? owner.getEyePosition().subtract(shot.position()).normalize()
                    : shot.getDeltaMovement().scale(-1).normalize();
            shot.setOwner(p);
            shot.setDeltaMovement(direction.scale(2.2));
            shot.needsSync = true;
            reflected.add(shot.getUUID());
            addCombo(p, 2);
            run(p.level().getServer(), "execute at " + p.getScoreboardName()
                    + " run playsound minecraft:item.shield.block player @a ~ ~ ~ 1 1.6");
        }
    }

    private static final String[] AFFIXES = {"Огненный", "Ледяной", "Ядовитый", "Взрывной", "Бронированный", "Быстрый"};

    private Hero hero(ServerPlayer p) {
        return heroes.computeIfAbsent(p.getUUID(), k -> new Hero());
    }



    private void arm(Mob mob, String type, boolean elite) {
        var random = mob.getRandom();
        int minutes = ticks / 1200;
        if (type.equals("husk")) {
            float r = random.nextFloat() + minutes * 0.04f + (elite ? 0.5f : 0);
            Item weapon = r > 1.2f ? Items.IRON_AXE : r > 0.8f ? Items.IRON_SWORD : r > 0.4f ? Items.STONE_SWORD : Items.WOODEN_AXE;
            equip(mob, EquipmentSlot.MAINHAND, weapon);
            if (random.nextFloat() < 0.05f * minutes) equip(mob, EquipmentSlot.CHEST, Items.CHAINMAIL_CHESTPLATE);
        }
        if (type.equals("zombie") || type.equals("skeleton") || type.equals("stray") || type.equals("bogged")) {
            equip(mob, EquipmentSlot.HEAD, Items.LEATHER_HELMET); // чтобы не горели на солнце
        }
        if (type.equals("skeleton") || type.equals("stray") || type.equals("bogged")) {
            equip(mob, EquipmentSlot.MAINHAND, Items.BOW);
        }
        String wild = switch (type) {
            case "pig" -> "Бешеная свинья";
            case "cow" -> "Бешеная корова";
            case "chicken" -> "Боевая курица";
            case "sheep" -> "Злая овца";
            case "goat" -> "Буйный козёл";
            case "rabbit" -> "Кролик-убийца";
            default -> null;
        };
        if (wild != null && !elite) mob.setCustomName(Component.literal(wild));
        if (type.equals("pillager")) equip(mob, EquipmentSlot.MAINHAND, Items.CROSSBOW);
        if (type.equals("vindicator")) equip(mob, EquipmentSlot.MAINHAND, Items.IRON_AXE);
        if (elite) equip(mob, EquipmentSlot.HEAD, Items.GOLDEN_HELMET);
        if (random.nextFloat() < Math.min(0.1f + 0.03f * minutes, 0.5f)) {
            var effect = random.nextBoolean() ? MobEffects.SPEED : MobEffects.STRENGTH;
            mob.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, 0));
        }
        String name = mob.getName().getString();
        if (name.endsWith("Бронированный")) {
            mob.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 1));
        }
        if (name.endsWith("Быстрый")) {
            mob.addEffect(new MobEffectInstance(MobEffects.SPEED, MobEffectInstance.INFINITE_DURATION, 2));
        }
    }

    private static void equip(Mob mob, EquipmentSlot slot, Item item) {
        mob.setItemSlot(slot, new ItemStack(item));
        mob.setDropChance(slot, 0);
    }

    // враги знают, где игроки, даже за стеной
    private void hunt(List<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator()) continue;
            for (Mob mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64, 32, 64),
                    m -> foe(m) && m.isAlive())) {
                ServerPlayer closest = p;
                for (ServerPlayer other : players) {
                    if (other.level() == mob.level() && other.isAlive() && !other.isCreative() && !other.isSpectator()
                            && mob.distanceToSqr(other) < mob.distanceToSqr(closest)) closest = other;
                }
                if (mob == sentinel || mob == squid || mob.entityTags().contains("gz_special")) continue;
                mob.setTarget(closest);
                mob.getNavigation().moveTo(closest, 1.1);
            }
        }
    }

    private void dropXp(LivingEntity dead) {
        if (!(dead.level() instanceof ServerLevel level)) return;
        String name = dead.getName().getString();
        int amount = dead == squid ? 18 : name.equals(BOSS) ? 25 : name.startsWith(ELITE) ? 5 : 1;
        level.addFreshEntity(new ItemEntity(level, dead.getX(), dead.getY() + 0.5, dead.getZ(),
                new ItemStack(SHARD.get(), amount)));
        if (name.endsWith("Взрывной")) {
            at(level, dead.getX(), dead.getY() + 1, dead.getZ(), "particle minecraft:explosion ~ ~ ~ 1 1 1 0 8 force");
            for (ServerPlayer p : level.getEntitiesOfClass(ServerPlayer.class, dead.getBoundingBox().inflate(3.5))) {
                p.hurtServer(level, level.damageSources().generic(), 6);
            }
        }
    }

    // изумруды притягиваются и превращаются в опыт
    private void collect(ServerPlayer p) {
        if (p.tickCount % 2 == 0) {
            for (ItemEntity item : p.level().getEntitiesOfClass(ItemEntity.class, p.getBoundingBox().inflate(6),
                    e -> e.isAlive() && e.getItem().is(SHARD.get()))) {
                item.setDeltaMovement(p.position().subtract(item.position()).normalize().scale(0.5));
                item.needsSync = true;
            }
        }
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            ItemStack stack = p.getInventory().getItem(i);
            if (!stack.is(SHARD.get())) continue;
            Hero h = hero(p);
            h.xp += stack.getCount();
            p.getInventory().setItem(i, ItemStack.EMPTY);
            while (h.xp >= h.need()) {
                h.xp -= h.need();
                h.level++;
                upgradeWeapon(p, h);
                h.points++;
                p.sendSystemMessage(Component.literal("Новый уровень " + h.level + "! Нажми G для прокачки"));
            }
        }
    }

    private void offerUpgrades(ServerPlayer p) {
        Hero h = hero(p);
        if (!running || h.points <= 0) {
            p.sendSystemMessage(Component.literal("Пока нет очков прокачки"));
            return;
        }
        if (h.offer == null) {
            List<Integer> pool = new ArrayList<>();
            for (var g : GEAR) pool.add(index(g.get()));
            java.util.Collections.shuffle(pool);
            h.offer = pool.stream().limit(3).mapToInt(Integer::intValue).toArray();
        }
        List<Integer> data = new ArrayList<>(List.of(-1));
        for (int id : h.offer) {
            data.add(id);
            data.add(count(p, ARTIFACTS.get(id).get()));
        }
        PacketDistributor.sendToPlayer(p, new ChoicePayload(data));
    }

    private void upgrade(ServerPlayer p, int choice) {
        Hero h = hero(p);
        if (!running || h.points <= 0 || h.offer == null || choice < 0 || choice >= h.offer.length) return;
        grant(p, h.offer[choice]);
        h.points--;
        h.offer = null;

        applyStats(p);
        sendState(p);
        if (h.points > 0) offerUpgrades(p);
    }

    private int floorY(ServerLevel level, int x, int z, int near) {
        level.getChunk(x >> 4, z >> 4);
        if (!level.dimensionType().hasCeiling()) {
            return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        }
        for (int d = 0; d <= 24; d++) {
            for (int y : new int[]{near - d, near + d}) {
                BlockPos pos = new BlockPos(x, y, z);
                if (!level.getBlockState(pos.below()).isAir() && level.getBlockState(pos).isAir()
                        && level.getBlockState(pos.above()).isAir()) return y;
            }
        }
        return near;
    }

    // большая круглая арена: ровный пол, без деревьев, холмов и жидкостей над ним
    private void arena(ServerLevel level, BlockPos center, Block floor) {
        int radius = 28;
        for (int x = -radius - 2; x <= radius + 2; x++) {
            for (int z = -radius - 2; z <= radius + 2; z++) {
                double distance = Math.hypot(x, z);
                if (distance > radius + 2) continue;
                level.getChunk((center.getX() + x) >> 4, (center.getZ() + z) >> 4);
                for (int y = -1; y <= 40; y++) {
                    BlockPos pos = center.offset(x, y, z);
                    var state = level.getBlockState(pos);
                    if (distance > radius) { // по краю только убираем жидкости, чтобы не затекали
                        if (!state.getFluidState().isEmpty()) level.setBlock(pos, floor.defaultBlockState(), 18);
                    } else if (y < 0) {
                        level.setBlock(pos, floor.defaultBlockState(), 18);
                    } else if (!state.isAir()) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 18);
                    }
                }
            }
        }
    }

    private void startQuest(ServerPlayer p) {
        ServerLevel level = p.level().getServer().overworld();
        double angle = level.getRandom().nextFloat() * Math.PI * 2;
        int x = (int) (p.getX() + Math.cos(angle) * 350);
        int z = (int) (p.getZ() + Math.sin(angle) * 350);
        level.getChunk(x >> 4, z >> 4);
        questPos = new BlockPos(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z), z);
        resetFinale();
        firstGate = questPos;
        returnGate = null;
        victory = false;
        arena(level, questPos, Blocks.POLISHED_BLACKSTONE);
        frame(level, false);
        quest = 1;
        questProgress = 0;
        charging = false;
        guardAlive = false;
        questGoal = 1200;
        say(level.getServer(), "Задание: доберитесь до портала в ад и удержите круг");
    }

    private void frame(ServerLevel level, boolean lit) {
        for (int x = -2; x <= 1; x++) {
            for (int y = 0; y <= 4; y++) {
                boolean edge = x == -2 || x == 1 || y == 0 || y == 4;
                BlockPos pos = questPos.offset(x, y, 0);
                if (edge) level.setBlockAndUpdate(pos, Blocks.OBSIDIAN.defaultBlockState());
                else if (lit) level.setBlock(pos, Blocks.NETHER_PORTAL.defaultBlockState(), 18);
            }
        }
    }

    private void openReturnGate(MinecraftServer s) {
        ServerLevel nether = s.getLevel(Level.NETHER);
        if (nether == null) return;
        returnGate = questPos;
        for (int x = -2; x <= 1; x++) {
            for (int y = -1; y <= 3; y++) {
                boolean edge = x == -2 || x == 1 || y == -1 || y == 3;
                nether.setBlock(returnGate.offset(x, y, 0),
                        (edge ? Blocks.CRYING_OBSIDIAN : Blocks.AIR).defaultBlockState(), 18);
            }
        }
        say(s, "Портал в обычный мир открыт у алтаря: " + returnGate.toShortString());
    }

    private void returnTick(MinecraftServer s, List<ServerPlayer> players) {
        if (returnGate == null || firstGate == null) return;
        ServerLevel nether = s.getLevel(Level.NETHER);
        if (nether == null) return;
        Vec3 center = Vec3.atCenterOf(returnGate).add(-0.5, 1, 0);
        if (ticks % 3 == 0) at(nether, center.x, center.y, center.z,
                "particle minecraft:reverse_portal ~ ~ ~ 0.55 0.85 0.10 0.03 80 force");
        for (var p : List.copyOf(players)) {
            if (p.level() != nether || !p.isAlive() || p.isSpectator()
                    || !p.getBoundingBox().intersects(new AABB(center.add(-1, -1.5, -0.25), center.add(1, 1.5, 0.25)))) continue;
            BlockPos exit = firstGate.offset(0, 0, 4);
            var world = s.overworld();
            world.getChunk(exit.getX() >> 4, exit.getZ() >> 4);
            if (!world.getBlockState(exit).isAir() || !world.getBlockState(exit.above()).isAir()
                    || world.getBlockState(exit.below()).isAir())
                exit = world.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, exit);
            run(s, "execute in minecraft:overworld run tp " + p.getScoreboardName() + " "
                    + (exit.getX() + 0.5) + " " + exit.getY() + " " + (exit.getZ() + 0.5));
            p.resetFallDistance();
        }
    }

    private static class Orbit {
        final Entity crystal;
        final Vec3 home;
        final boolean temporary;
        Vec3 aim;
        int delay;
        Orbit(Entity crystal, boolean temporary) {
            this.crystal = crystal;
            this.home = crystal.position();
            this.temporary = temporary;
        }
    }

    private final Map<Entity, Orbit> orbits = new java.util.LinkedHashMap<>();
    private boolean orbitStarted;

    private void clearOrbits() {
        for (Orbit o : orbits.values()) {
            if (o.crystal.isRemoved()) continue;
            if (o.temporary || o.aim != null) o.crystal.discard();
            else o.crystal.teleportTo(o.home.x, o.home.y, o.home.z);
        }
        orbits.clear();
        orbitStarted = false;
    }

    private void launchCrystal(Entity crystal, ServerPlayer player) {
        Orbit o = orbits.get(crystal);
        if (o == null || o.aim != null || player.level() != crystal.level() || player.isSpectator()) return;
        o.aim = player.position().add(0, 0.9, 0);
        o.delay = 12;
        at(player.level(), o.aim.x, o.aim.y, o.aim.z,
                "playsound minecraft:block.amethyst_block.chime player @a ~ ~ ~ 1 0.65");
    }

    private void orbitTick(ServerLevel end, EnderDragon dragon) {
        if (!orbitStarted || ticks % 40 == 0) {
            for (Entity e : end.getAllEntities()) {
                if (!e.isRemoved() && kind(e).equals("end_crystal") && Math.hypot(e.getX(), e.getZ()) <= 96)
                    orbits.computeIfAbsent(e, key -> new Orbit(key, false));
            }
            if (!orbitStarted && orbits.isEmpty()) {
                for (int i = 0; i < 6; i++) {
                    Entity crystal = display(end, "end_crystal", dragon.position().add(0, 6, 0));
                    if (crystal != null) orbits.put(crystal, new Orbit(crystal, true));
                }
            }
            orbitStarted = true;
        }
        int count = 0;
        for (var o : orbits.values()) if (o.aim == null) count++;
        int i = 0;
        for (var it = orbits.values().iterator(); it.hasNext();) {
            Orbit o = it.next();
            Entity crystal = o.crystal;
            if (crystal.isRemoved()) { it.remove(); continue; }
            if (o.aim == null) {
                double angle = ticks * 0.036 + (2 * Math.PI * i++ / Math.max(1, count));
                crystal.teleportTo(dragon.getX() + 10 * Math.cos(angle),
                        dragon.getY() + 4 + 2.5 * Math.sin(2 * angle), dragon.getZ() + 10 * Math.sin(angle));
                continue;
            }
            Vec3 pos = crystal.position().add(0, 1, 0);
            Vec3 delta = o.aim.subtract(pos);
            if (o.delay-- > 0) {
                if (o.delay % 3 == 0) at(end, o.aim.x, o.aim.y - 0.6, o.aim.z,
                        "particle minecraft:electric_spark ~ ~ ~ 0.6 0.1 0.6 0.05 20 force");
                continue;
            }
            Vec3 next = pos.add(delta.normalize().scale(Math.min(1.6, delta.length())));
            crystal.teleportTo(next.x, next.y - 1, next.z);
            if (ticks % 2 == 0) at(end, next.x, next.y, next.z,
                    "particle minecraft:dragon_breath ~ ~ ~ 0.25 0.25 0.25 0.01 8 force");
            boolean hit = false;
            for (ServerPlayer p : end.players()) {
                if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
                var box = p.getBoundingBox().inflate(0.7);
                if (box.contains(pos) || box.clip(pos, next).isPresent()) {
                    p.hurtServer(end, end.damageSources().mobAttack(dragon), 8f);
                    hit = true;
                    break;
                }
            }
            if (hit || delta.length() <= 1.6) {
                at(end, next.x, next.y, next.z, "particle minecraft:end_rod ~ ~ ~ 0.35 0.35 0.35 0.12 25 force");
                crystal.discard();
                it.remove();
            }
        }
    }

    private Mob sentinel;
    private EnderDragon finalDragon;
    private boolean dragonDefeated;
    private int dragonWait;
    private final java.util.Set<UUID> crossed = new java.util.HashSet<>();

    private void resetFinale() {
        clearOrbits();
        clearArmorRain();
        clearRaiders();
        if (sentinel != null && sentinel.isAlive()) sentinel.discard();
        sentinel = null;
        finalDragon = null;
        dragonDefeated = false;
        dragonWait = 0;
        crossed.clear();
    }

    private void buildEndGate(ServerPlayer p) {
        ServerLevel world = p.level();
        double angle = world.getRandom().nextDouble() * Math.PI * 2;
        int x = p.getBlockX() + (int) (420 * Math.cos(angle));
        int z = p.getBlockZ() + (int) (420 * Math.sin(angle));
        // Build above the terrain without hollowing out the hill below it.
        int top = Integer.MIN_VALUE;
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
            world.getChunk((x + dx) >> 4, (z + dz) >> 4);
            top = Math.max(top, world.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz));
        }
        questPos = new BlockPos(x, top + 1, z);
        for (int dx = -8; dx <= 8; dx++) for (int dz = -8; dz <= 8; dz++) {
            if (dx * dx + dz * dz > 68) continue;
            Block block = Math.max(Math.abs(dx), Math.abs(dz)) == 3 ? Blocks.PURPUR_BLOCK : Blocks.END_STONE_BRICKS;
            world.setBlock(questPos.offset(dx, -1, dz), block.defaultBlockState(), 18);
        }
        for (int dx = -3; dx <= 3; dx++) for (int dy = 0; dy <= 5; dy++) {
            if (Math.abs(dx) != 3 && dy != 5) continue;
            Block block = Math.abs(dx) == 3 && dy % 2 == 0 ? Blocks.SEA_LANTERN : Blocks.CRYING_OBSIDIAN;
            world.setBlock(questPos.offset(dx, dy, 0), block.defaultBlockState(), 18);
        }
        quest = 6;
        charging = false;
        say(world.getServer(), "Найдите врата Энда на поверхности. Координаты: " + questPos.toShortString());
    }

    private void equipWings(ServerPlayer p) {
        Hero h = hero(p);
        if (h.wings || p.isSpectator() || !p.isAlive() || h.role == null) return;
        h.wings = true;
        ItemStack old = p.getItemBySlot(EquipmentSlot.CHEST);
        ItemStack wings = new ItemStack(Items.ELYTRA);
        wings.set(DataComponents.CUSTOM_NAME, Component.literal("Крылья Хранителя").withColor(0xC69CFF));
        wings.set(DataComponents.UNBREAKABLE, Unit.INSTANCE);
        wings.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        p.setItemSlot(EquipmentSlot.CHEST, wings);
        if (!old.isEmpty()) give(p, old);
        p.sendSystemMessage(Component.literal("Крылья Хранителя надеты. Прочность не расходуется."));
    }

    private void enterEnd(ServerPlayer p, ServerLevel end) {
        BlockPos landing = null;
        for (int x = 42; x >= 12; x -= 3) {
            end.getChunk(x >> 4, 0);
            BlockPos pos = end.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, 0));
            if (pos.getY() > 25 && end.getBlockState(pos.below()).is(Blocks.END_STONE)
                    && end.getBlockState(pos).isAir() && end.getBlockState(pos.above()).isAir()) {
                landing = pos;
                break;
            }
        }
        if (landing == null) {
            landing = new BlockPos(100, 50, 0);
            for (int x = -2; x <= 2; x++) for (int z = -2; z <= 2; z++) {
                BlockPos floor = landing.offset(x, -1, z);
                if (end.getBlockState(floor).isAir()) end.setBlockAndUpdate(floor, Blocks.OBSIDIAN.defaultBlockState());
            }
            landing = end.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, landing);
        }
        run(end.getServer(), "execute in minecraft:the_end run tp " + p.getScoreboardName() + " "
                + (landing.getX() + 0.5) + " " + landing.getY() + " " + (landing.getZ() + 0.5));
        if (p.level() != end) return;
        p.resetFallDistance();
        crossed.add(p.getUUID());
        if (quest == 8) {
            quest = 9;
            clearRaiders();
            pending.clear();
            endEvent();
            say(end.getServer(), "Финал! Разрушьте кристаллы и победите Эндер-дракона.");
        }
    }

    private void finaleTick(MinecraftServer s, List<ServerPlayer> players) {
        ServerLevel world = s.overworld();
        if (quest == 5) {
            for (var p : players) {
                if (p.isSpectator() || !p.isAlive()) continue;
                if (p.level() == s.getLevel(Level.NETHER)) hero(p).returned = true;
                if (p.level() == world && hero(p).returned) {
                    buildEndGate(p);
                    return;
                }
            }
            return;
        }
        var near = players.stream().filter(p -> p.level() == world && p.isAlive() && !p.isSpectator()
                && p.blockPosition().closerThan(questPos, 42)).toList();
        if (quest == 6 && !near.isEmpty()) {
            quest = 7;
            say(s, "Хранитель пробудился! Победите его, чтобы открыть врата.");
        }
        if (quest == 7 && !near.isEmpty()) {
            if (sentinel == null || sentinel.isRemoved()) {
                sentinel = world.getEntitiesOfClass(Mob.class, new AABB(questPos).inflate(48),
                        e -> e.isAlive() && e.entityTags().contains("gz_sentinel")).stream().findFirst().orElse(null);
                if (sentinel == null) {
                    sentinel = create(world, "warden", questPos.getX() + 0.5, questPos.getY(),
                            questPos.getZ() + 4.5, "gz_sentinel");
                    if (sentinel != null) {
                        sentinel.setCustomName(Component.literal("Хранитель врат Энда"));
                        sentinel.addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION, 0));
                    }
                }
            }
            if (sentinel instanceof net.minecraft.world.entity.monster.warden.Warden warden) {
                var brain = warden.getBrain();
                brain.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.IS_EMERGING);
                if (warden.getPose() == Pose.EMERGING || warden.getPose() == Pose.DIGGING)
                    warden.setPose(Pose.STANDING);
                if (ticks % 20 == 0 || !brain.hasMemoryValue(net.minecraft.world.entity.ai.memory.MemoryModuleType.DIG_COOLDOWN))
                    brain.setMemoryWithExpiry(net.minecraft.world.entity.ai.memory.MemoryModuleType.DIG_COOLDOWN, net.minecraft.util.Unit.INSTANCE, 1200L);
                LivingEntity current = brain.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET).orElse(null);
                if (current == null || !current.isAlive() || current.level() != world || current.distanceToSqr(warden) > 48 * 48)
                    near.stream().filter(p -> !p.isCreative() && !inDome(p))
                            .min(java.util.Comparator.comparingDouble(warden::distanceToSqr)).ifPresent(warden::setAttackTarget);
            }
            if (sentinel != null && ticks % 40 == 0) {
                if (!sentinel.blockPosition().closerThan(questPos, 32) || sentinel.getY() < questPos.getY() - 4)
                    sentinel.teleportTo(questPos.getX() + 0.5, questPos.getY(), questPos.getZ() + 4.5);

            }
        }
        if (quest < 8) return;
        ServerLevel end = s.getLevel(Level.END);
        if (end == null) return;
        for (var p : players) equipWings(p);
        if (!near.isEmpty()) {
            Vec3 center = Vec3.atCenterOf(questPos).add(0, 2, 0);
            if (ticks % 3 == 0) at(world, center.x, center.y, center.z,
                    "particle minecraft:portal ~ ~ ~ 1.15 1.25 0.1 0.1 120 force");
            AABB opening = new AABB(center.add(-2.5, -2.5, -0.3), center.add(2.5, 2.5, 0.3));
            for (var p : near) if (p.getBoundingBox().intersects(opening)) enterEnd(p, end);
        }
        if (quest != 9) return;
        if (finalDragon != null && finalDragon.getHealth() <= 0) dragonDefeated = true;
        if (dragonDefeated) {
            if (finalDragon != null && !finalDragon.isRemoved() && finalDragon.getHealth() <= 0) return;
            run(s, "title @a title {text:\"ПОБЕДА!\",color:\"gold\",bold:true}");
            stop(s, "Эндер-дракон повержен! Забег завершён за " + ticks / 1200 + " мин " + ticks / 20 % 60 + " с.");
            return;
        }
        if (finalDragon != null && !finalDragon.isRemoved()) {
            orbitTick(end, finalDragon);
            return;
        }
        if (players.stream().noneMatch(p -> crossed.contains(p.getUUID()) && p.level() == end && p.isAlive()
                && !p.isSpectator() && Math.hypot(p.getX(), p.getZ()) < 128)) return;
        for (Entity entity : end.getAllEntities()) {
            if (entity instanceof EnderDragon dragon && dragon.isAlive()) {
                finalDragon = dragon;
                orbitTick(end, dragon);
                dragonWait = 0;
                return;
            }
        }
        // Give the normal dragon fight time to initialize in a fresh End.
        if (++dragonWait >= 600) {
            dragonWait = 0;
            run(s, "execute in minecraft:the_end run summon minecraft:ender_dragon 0 90 0");
        }
    }

    private void questTick(MinecraftServer s, List<ServerPlayer> players) {
        if (quest == 5) for (var p : players)
            if (p.level() == s.getLevel(Level.NETHER)) hero(p).returned = true;
        returnTick(s, players);
        if (quest >= 5) {
            finaleTick(s, players);
            return;
        }
        ServerLevel nether = s.getLevel(Level.NETHER);
        if (quest == 2) {
            for (ServerPlayer p : players) {
                if (p.level() != nether) continue;
                int y = Math.max(40, Math.min(p.getBlockY(), 95));
                double angle = p.getRandom().nextFloat() * Math.PI * 2;
                questPos = new BlockPos((int) (p.getX() + Math.cos(angle) * 70), y,
                        (int) (p.getZ() + Math.sin(angle) * 70));
                nether.getChunk(questPos.getX() >> 4, questPos.getZ() >> 4);
                arena(nether, questPos, Blocks.BLACKSTONE);
                nether.setBlockAndUpdate(questPos, Blocks.CRYING_OBSIDIAN.defaultBlockState());
                quest = 3;
                questProgress = 0;
                charging = false;
                questGoal = 900;
                stage++;
                say(s, "Задание: доберитесь до алтаря пепла (может понадобиться мост)");
                break;
            }
            return;
        }
        keeperTick(s, players);
        if (quest != 1 && quest != 3) return;
        ServerLevel level = quest == 1 ? s.overworld() : nether;
        boolean inside = players.stream().anyMatch(p -> p.level() == level && p.isAlive()
                && Math.hypot(p.getX() - questPos.getX(), p.getZ() - questPos.getZ()) <= 10
                && Math.abs(p.getY() - questPos.getY()) < 12);
        if (!charging) inside = false;
        if (inside && questProgress < questGoal) questProgress++;
        if (ticks % 5 == 0) {
            for (int i = 0; i < 64; i++) {
                double a = i * Math.PI / 32;
                at(level, questPos.getX() + Math.cos(a) * 10, questPos.getY() + 0.4, questPos.getZ() + Math.sin(a) * 10,
                        "particle minecraft:soul_fire_flame ~ ~ ~ 0 0.3 0 0 2 force");
            }
        }
        // пока идёт зарядка, враги лезут чаще
        if (inside && questProgress % 160 == 0) {
            for (ServerPlayer p : players) if (p.level() == level) wave(s, p);
        }
        if (questProgress < questGoal || (quest == 1 && guardAlive)) return;
        if (quest == 1) {
            frame(level, true);
            quest = 2;
            say(s, "Портал открыт! Войдите в него");
        } else {
            ServerPlayer p = players.stream().filter(o -> o.level() == level).findFirst().orElse(null);
            if (p == null) return;
            quest = 4;
            spawnKeeper(level);
            say(s, "Явился " + FINAL_BOSS + "! Победите его, чтобы открыть обратный портал");
        }
    }

    private static Mob create(ServerLevel level, String type, double x, double y, double z, String tag) {
        var entity = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(type))
                .create(level, EntitySpawnReason.COMMAND);
        if (!(entity instanceof Mob mob)) return null;
        mob.snapTo(x, y, z, 0, 0);
        mob.addTag(tag);
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        return mob;
    }

    private static void base(Mob mob, Holder<Attribute> attribute, double value) {
        var instance = mob.getAttribute(attribute);
        if (instance != null) instance.setBaseValue(value);
    }

    // страж врат у портала или владыка у алтаря: всегда на полу арены
    private void spawnKeeper(ServerLevel level) {
        boolean guard = quest == 1;
        int players = level.getServer().getPlayerList().getPlayers().size();
        Mob mob = create(level, guard ? "ravager" : "wither",
                questPos.getX() + 0.5, questPos.getY() + 0.1, questPos.getZ() + 7.5, "gz_mob");
        if (mob == null) return;
        double health = (guard ? 250 : 300) * (1 + 0.6 * (players - 1));
        mob.setCustomName(Component.literal(guard ? GUARD : FINAL_BOSS));
        mob.setCustomNameVisible(true);
        base(mob, Attributes.MAX_HEALTH, health);
        base(mob, Attributes.FOLLOW_RANGE, 64);
        mob.setHealth((float) health);
        mob.addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION, 0));
        keeper = mob;
    }

    private void keeperTick(MinecraftServer s, List<ServerPlayer> players) {
        boolean needed = quest == 1 && guardAlive || quest == 4;
        if (!needed || ticks % 20 != 0) return;
        if (keeper != null && keeper.isAlive() && ticks % 40 == 0) { // визер не отвлекается на других мобов
            players.stream().filter(p -> p.level() == keeper.level() && p.isAlive() && !p.isCreative() && !p.isSpectator())
                    .min(java.util.Comparator.comparingDouble(keeper::distanceToSqr)).ifPresent(keeper::setTarget);
        }
        ServerLevel level = quest == 1 ? s.overworld() : s.getLevel(Level.NETHER);
        // пока никого нет рядом, участок не загружен и проверять нечего
        if (players.stream().noneMatch(p -> p.level() == level && p.blockPosition().closerThan(questPos, 48))) return;
        if (keeper == null || keeper.isRemoved()) {
            spawnKeeper(level);
        } else if (!keeper.blockPosition().closerThan(questPos, 27) || keeper.getY() < questPos.getY() - 2) {
            keeper.teleportTo(questPos.getX() + 0.5, questPos.getY() + 0.1, questPos.getZ() + 7.5);
        }
    }

    private float radius(ServerPlayer p) {
        return 1 + 0.2f * count(p, LENS.get());
    }

    private float luck(ServerPlayer p) {
        return 1 + (hero(p).role == Role.FISHER ? 0.3f : 0) + 0.2f * count(p, CLOVER.get());
    }

    private float haste(ServerPlayer p) {
        return Math.max(0.4f, 1 - 0.1f * count(p, FLYWHEEL.get()));
    }

    private float crit(ServerPlayer p) {
        float chance = 0.1f * count(p, SIGIL.get()) * luck(p);
        return p.getRandom().nextFloat() < chance ? 2 + 0.25f * count(p, SIGIL.get()) : 1;
    }

    private void clearPets() {
        bees.values().forEach(list -> list.forEach(Mob::discard));
        drones.values().forEach(list -> list.forEach(Mob::discard));
        wolves.values().forEach(Mob::discard);
        cats.values().forEach(list -> list.forEach(Mob::discard));
        cats.clear();
        bees.clear();
        drones.clear();
        wolves.clear();
        wolfDelay.clear();
        anvils.clear();

        safeFall.clear();
    }

    // держит нужное число неподвижных летающих помощников
    private List<Mob> flock(Map<UUID, List<Mob>> all, ServerPlayer p, String type, int amount) {
        List<Mob> list = all.computeIfAbsent(p.getUUID(), k -> new ArrayList<>());
        list.removeIf(m -> {
            boolean lost = m.isRemoved() || m.level() != p.level();
            if (lost) m.discard();
            return lost;
        });
        while (list.size() > amount) list.remove(list.size() - 1).discard();
        while (list.size() < amount) {
            Mob mob = create(p.level(), type, p.getX(), p.getY() + 1, p.getZ(), "gz_pet");
            if (mob == null) break;
            mob.setNoAi(true);
            mob.setSilent(true);
            mob.setNoGravity(true);
            if (all == cats) {
                mob.noPhysics = true;
                run(p.level().getServer(), "team join gz_run_cats " + mob.getStringUUID());
            }
            list.add(mob);
        }
        return list;
    }

    private List<LivingEntity> enemies(ServerPlayer p, AABB box) {
        return p.level().getEntitiesOfClass(LivingEntity.class, box, e -> foe(e) && e.isAlive());
    }

    private void catPack(ServerPlayer p, Hero h) {
        boolean rush = h.rush > 0;
        if (rush) h.rush--;
        var pack = flock(cats, p, "cat", 1 + Math.min(4, h.level / 3) + summonBonus(p) + (rush ? 3 : 0));
        if (ticks % 2 != 0 || pack.isEmpty()) return;
        var prey = enemies(p, p.getBoundingBox().inflate(14)).stream()
                .filter(e -> !(e instanceof ServerPlayer) && !p.isAlliedTo(e)
                        && p.distanceToSqr(e) < 196 && p.hasLineOfSight(e))
                .sorted(java.util.Comparator.comparingDouble(p::distanceToSqr)).limit(pack.size()).toList();
        int period = rush ? 14 : 24;
        for (int i = 0; i < pack.size(); i++) {
            Mob cat = pack.get(i);
            LivingEntity target = prey.isEmpty() ? p : prey.get(i % prey.size());
            double phase = 2 * Math.PI * i / pack.size() + ticks * 0.035;
            double radius = target == p ? 1.6 : 0.85;
            Vec3 goal = target.position().add(Math.cos(phase) * radius, 0.1, Math.sin(phase) * radius);
            Vec3 step = goal.subtract(cat.position());
            Vec3 next = step.length() > 18 ? p.position() : cat.position().add(step.scale(Math.min(1, 1.35 / Math.max(0.01, step.length()))));
            if (!p.level().noCollision(cat, cat.getBoundingBox().move(next.subtract(cat.position()))))
                next = target.position();
            cat.teleportTo(next.x, next.y, next.z);
            if (target != p && cat.distanceToSqr(target) <= 4 && (ticks + 10 * i) % period == 0) {
                hits.add(new Hit(p, target, 5 + Math.min(6, h.level / 3), 0));
                at(p.level(), next.x, next.y + 0.5, next.z, "particle minecraft:crit ~ ~ ~ 0.2 0.2 0.2 0.1 6 force");
            }
        }
    }

    private void companions(ServerPlayer p) {
        if (!p.isAlive()) return;
        if (p.isSpectator()) return;
        Hero h = hero(p);
        int bows = count(p, AUTO_BOW.get());
        if (bows > 0 && --h.bowWait <= 0) {
            var visible = enemies(p, p.getBoundingBox().inflate(24)).stream()
                    .filter(e -> !(e instanceof ServerPlayer) && !p.isAlliedTo(e)
                            && p.distanceToSqr(e) <= 576 && p.hasLineOfSight(e)).toList();
            if (!visible.isEmpty()) {
                shootArrow(p, visible.get(p.getRandom().nextInt(visible.size())));
                h.bowWait = Math.max(8, (int) (40 / bows / shotSpeed(p)));
            } else h.bowWait = 5;
        }
        if (h.role == Role.CATS) catPack(p, h);
        int hive = count(p, HIVE.get());
        List<Mob> swarm = flock(bees, p, "bee", hive == 0 ? 0 : Math.min(2 * hive, 8) + summonBonus(p));
        for (int i = 0; i < swarm.size(); i++) {
            double a = p.tickCount * 0.15 + i * Math.PI * 2 / swarm.size();
            double r = 2.2 * radius(p);
            Mob bee = swarm.get(i);
            bee.teleportTo(p.getX() + Math.cos(a) * r, p.getY() + 1, p.getZ() + Math.sin(a) * r);
            if (p.tickCount % 10 == 0) {
                for (LivingEntity e : enemies(p, bee.getBoundingBox().inflate(1))) {
                    hits.add(new Hit(p, e, 2 + hive, 1));
                }
            }
        }

        int droneCount = count(p, DRONE.get());
        int fleet = droneCount == 0 ? 0 : Math.min(droneCount + hero(p).level / 4, 8) + summonBonus(p);
        List<Mob> flying = flock(drones, p, "allay", fleet);
        for (int i = 0; i < flying.size(); i++) {
            double a = i * Math.PI * 2 / flying.size();
            Mob drone = flying.get(i);
            drone.teleportTo(p.getX() + Math.cos(a) * 2, p.getY() + 4.2, p.getZ() + Math.sin(a) * 2);
            int delay = Math.max(10, (int) (40 * haste(p)));
            if ((p.tickCount + i * 7) % delay == 0) {
                List<LivingEntity> targets = enemies(p, p.getBoundingBox().inflate(18));
                if (targets.isEmpty()) continue;
                Rocket shot = new Rocket(p, targets.get(p.getRandom().nextInt(targets.size())), 4 + 2 * droneCount);
                shot.gem = true;
                shot.x = drone.getX();
                shot.y = drone.getY();
                shot.z = drone.getZ();
                rockets.add(shot);
            }
        }

        int aura = count(p, AURA.get());
        if (aura > 0 && p.tickCount % 10 == 0) {
            double r = 3 * radius(p);
            for (LivingEntity e : enemies(p, p.getBoundingBox().inflate(r))) {
                if (e.distanceToSqr(p) > r * r) continue;
                e.igniteForSeconds(2);
                hits.add(new Hit(p, e, 1 + aura, 2));
            }
            for (int i = 0; i < 20; i++) {
                double a = i * Math.PI / 10;
                at(p.level(), p.getX() + Math.cos(a) * r, p.getY() + 0.2, p.getZ() + Math.sin(a) * r,
                        "particle minecraft:flame ~ ~ ~ 0.1 0.1 0.1 0 1");
            }
        }

        wolf(p);

        int spits = count(p, SPIT.get());
        if (spits > 0 && p.tickCount % Math.max(8, (int) (30 * haste(p))) == 0) {
            enemies(p, p.getBoundingBox().inflate(16)).stream()
                    .min(java.util.Comparator.comparingDouble(p::distanceToSqr)).ifPresent(target -> {
                Rocket shot = new Rocket(p, target, 5 + 3 * spits);
                shot.spit = true;
                shot.y = p.getEyeY();
                rockets.add(shot);
                at(p.level(), p.getX(), p.getY(), p.getZ(), "playsound minecraft:entity.llama.spit player @a ~ ~ ~ 1 1");
            });
        }

        int anvil = count(p, ANVIL.get());
        if (anvil > 0 && p.tickCount % Math.max(20, (int) (80 * haste(p))) == 0
                && p.getRandom().nextFloat() < 0.5f * luck(p)) {
            List<LivingEntity> targets = enemies(p, p.getBoundingBox().inflate(20));
            for (int i = 0; i < Math.min(anvil, targets.size()); i++) {
                LivingEntity target = targets.remove(p.getRandom().nextInt(targets.size()));
                Anvil a = new Anvil(p, target);
                anvils.add(a);
                at(p.level(), target.getX() - 0.5, target.getY() + a.height, target.getZ() - 0.5,
                        "summon minecraft:block_display ~ ~ ~ {Tags:[\"gz_pet\",\"" + a.tag
                        + "\"],teleport_duration:1,block_state:{Name:\"minecraft:anvil\"}}");
            }
        }
    }

    private int summonBonus(ServerPlayer p) {
        return Math.min(3, count(p, WHISTLE.get()));
    }

    private void wolf(ServerPlayer p) {
        int amount = count(p, WOLF.get()) > 0 ? 1 + summonBonus(p) : 0;
        for (int i = 0; i < 4; i++) {
            WolfSlot key = new WolfSlot(p.getUUID(), i);
            if (i < amount) {
                wolfSlot(p, key);
            } else {
                Mob extra = wolves.remove(key);
                if (extra != null) extra.discard();
                wolfDelay.remove(key);
            }
        }
    }

    private void wolfSlot(ServerPlayer p, WolfSlot key) {
        Mob wolf = wolves.get(key);
        if (wolf != null && wolf.isRemoved()) {
            wolves.remove(key);
            wolf = null;
        }
        if (wolf != null && !wolf.isAlive()) {
            wolves.remove(key);
            wolfDelay.put(key, (int) (600 * haste(p)));
            p.sendSystemMessage(Component.literal("Волк пал. Он вернётся позже"));
            return;
        }
        int wait = wolfDelay.getOrDefault(key, 0);
        if (wait > 0) {
            wolfDelay.put(key, wait - 1);
            return;
        }
        int total = 0;
        for (int n : owned.getOrDefault(p.getUUID(), new int[0])) total += n;
        double health = 40 + 8 * total + 15 * hero(p).level;
        if (wolf == null || wolf.level() != p.level()) {
            if (wolf != null) wolf.discard();
            wolf = create(p.level(), "wolf", p.getX() + (key.slot() % 2 == 0 ? 1 : -1), p.getY(), p.getZ() + (key.slot() < 2 ? 1 : -1), "gz_pet");
            if (!(wolf instanceof TamableAnimal pet)) return;
            pet.tame(p);
            wolves.put(key, wolf);
            base(wolf, Attributes.MAX_HEALTH, health);
            wolf.setHealth((float) health);
        }
        if (p.tickCount % 20 != 0) return;
        base(wolf, Attributes.SCALE, Math.min(1.2 + 0.15 * hero(p).level, 4.0));
        base(wolf, Attributes.MAX_HEALTH, health);
        base(wolf, Attributes.ATTACK_DAMAGE, (6 + 1.5 * total + 2.5 * hero(p).level) * count(p, WOLF.get()) * glassPower(p));
        base(wolf, Attributes.MOVEMENT_SPEED, 0.38);
        if (wolf.distanceToSqr(p) > 400) wolf.teleportTo(p.getX(), p.getY(), p.getZ());
        LivingEntity target = wolf.getTarget();
        if (target == null || !target.isAlive()) {
            enemies(p, p.getBoundingBox().inflate(16)).stream().findFirst().ifPresent(wolf::setTarget);
        }
    }

    private void anvilTick() {
        for (Iterator<Anvil> it = anvils.iterator(); it.hasNext(); ) {
            Anvil a = it.next();
            ServerLevel level = (ServerLevel) a.target.level();
            a.height -= 1.0;
            double x = a.target.getX(), y = a.target.getY(), z = a.target.getZ();
            if (a.height > 1 && a.target.isAlive()) {
                at(level, x - 0.5, y + a.height, z - 0.5, "tp @e[tag=" + a.tag + ",limit=1] ~ ~ ~");
                continue;
            }
            it.remove();
            run(level.getServer(), "kill @e[tag=" + a.tag + "]");
            at(level, x, y, z, "playsound minecraft:block.anvil.land player @a ~ ~ ~ 1 1");
            double reach = 4 * radius(a.player);
            float damage = 14 + 6 * count(a.player, ANVIL.get());
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(x, y, z, x, y, z).inflate(reach), t -> foe(t) && t.isAlive())) {
                double dx = e.getX() - x, dz = e.getZ() - z;
                double length = Math.max(Math.hypot(dx, dz), 0.4);
                hits.add(new Hit(a.player, e, e == a.target ? damage : damage * 0.6f, 2));
                e.push(dx / length * 0.8, 0.5, dz / length * 0.8);
            }
            at(level, x, y + 0.2, z, "particle minecraft:explosion ~ ~ ~ 1 0.1 1 0 6 force");
            for (int i = 0; i < 32; i++) {
                double angle = i * Math.PI / 16;
                at(level, x + Math.cos(angle) * reach, y + 0.2, z + Math.sin(angle) * reach,
                        "particle minecraft:cloud ~ ~ ~ 0.1 0.1 0.1 0.02 3 force");
            }
        }
    }

    private void clearBars() {
        bars.values().forEach(bar -> bar.display.discard());
        bars.clear();
    }

    private void healthBars(List<ServerPlayer> players) {
        for (var it = bars.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            if (!running || !entry.getKey().isAlive() || entry.getValue().display.isRemoved()) {
                entry.getValue().display.discard();
                it.remove();
            }
        }
        if (!running) return;
        for (ServerPlayer p : players) {
            for (LivingEntity e : enemies(p, p.getBoundingBox().inflate(32))) {
                if (e instanceof EnderDragon) continue;
                Bar bar = bars.get(e);
                if (bar == null) {
                    var display = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("text_display"))
                            .create(p.level(), EntitySpawnReason.COMMAND);
                    if (display == null) return;
                    display.snapTo(e.getX(), e.getY() + e.getBbHeight(), e.getZ(), 0, 0);
                    display.addTag("gz_pet");
                    p.level().addFreshEntity(display);
                    bar = new Bar();
                    bar.display = display;
                    bars.put(e, bar);
                    run(p.level().getServer(), "ride " + display.getStringUUID() + " mount " + e.getStringUUID());
                    run(p.level().getServer(), "data merge entity " + display.getStringUUID()
                            + " {billboard:\"center\",transformation:{translation:[0f,0.5f,0f],scale:[1f,1f,1f],"
                            + "left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}");
                }
                int filled = (int) Math.ceil(10 * e.getHealth() / e.getMaxHealth());
                if (filled == bar.shown) continue;
                bar.shown = filled;
                String color = filled > 6 ? "green" : filled > 3 ? "yellow" : "red";
                run(p.level().getServer(), "data merge entity " + bar.display.getStringUUID()
                        + " {text:{text:\"" + "█".repeat(Math.max(filled, 0)) + "\",color:\"" + color
                        + "\",extra:[{text:\"" + "█".repeat(Math.max(10 - filled, 0)) + "\",color:\"dark_gray\"}]}}");
            }
        }
    }

    private boolean inDome(ServerPlayer p) {
        return domePos != null && p.level() == domeLevel && p.blockPosition().closerThan(domePos, DOME);
    }

    private void domeSet(BlockPos pos, BlockState state) {
        if (domeLevel.getBlockEntity(pos) != null && !domeBlocks.containsKey(pos)) return; // чужие сундуки не трогаем
        domeBlocks.putIfAbsent(pos.immutable(), domeLevel.getBlockState(pos));
        domeLevel.setBlock(pos, state, 18);
    }

    private void buildDome(ServerPlayer p) {
        String refuse = null;
        boolean arena = ((quest == 1 || quest >= 6) && p.level() == p.level().getServer().overworld()
                || quest >= 3 && quest <= 5 && p.level().dimensionType().hasCeiling())
                && Math.hypot(p.getX() - questPos.getX(), p.getZ() - questPos.getZ()) < 60;
        if (!running) refuse = "Купол доступен только во время забега";
        else if (domePos != null) refuse = "Купол уже стоит";
        else if (domeCooldown > 0) refuse = "Купол восстанавливается: " + domeCooldown / 20 + " с";
        else if (arena) refuse = "Слишком близко к арене";
        else if (!p.onGround()) refuse = "Встаньте на землю";
        if (refuse != null) {
            p.sendSystemMessage(Component.literal(refuse));
            return;
        }
        domeLevel = p.level();
        domePos = p.blockPosition().immutable();
        domeEntered = false;
        BlockState glass = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("light_blue_stained_glass"))
                .defaultBlockState();
        for (int x = -DOME; x <= DOME; x++) {
            for (int z = -DOME; z <= DOME; z++) {
                if (Math.hypot(x, z) <= DOME + 0.5) {
                    BlockPos floor = domePos.offset(x, -1, z);
                    var under = domeLevel.getBlockState(floor);
                    if (under.isAir() || !under.getFluidState().isEmpty()) domeSet(floor, Blocks.OAK_PLANKS.defaultBlockState());
                }
                for (int y = 0; y <= DOME; y++) {
                    double d = Math.sqrt(x * x + y * y + z * z);
                    if (d > DOME + 0.5) continue;
                    boolean door = x == 0 && z < 0 && y < 2;
                    domeSet(domePos.offset(x, y, z), d > DOME - 0.5 && !door ? glass : Blocks.AIR.defaultBlockState());
                }
            }
        }
        if (!domeLevel.dimensionType().hasCeiling()) { // в аду кровати взрываются
            BlockState bed = BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("red_bed"))
                    .defaultBlockState().setValue(BedBlock.FACING, Direction.SOUTH);
            for (int x : new int[]{-2, 2}) {
                domeSet(domePos.offset(x, 0, 1), bed.setValue(BedBlock.PART, BedPart.FOOT));
                domeSet(domePos.offset(x, 0, 2), bed.setValue(BedBlock.PART, BedPart.HEAD));
            }
        }
        domeSet(domePos.offset(0, 0, 3), Blocks.CRAFTING_TABLE.defaultBlockState());
        domeSet(domePos.offset(1, 0, 3), Blocks.CRAFTING_TABLE.defaultBlockState());
        openShop();
        say(p.level().getServer(), p.getScoreboardName() + " поставил купол-убежище");
    }

    private Mob trader;
    private Entity robSign;
    private BlockPos robPlate;
    private int[] goods;
    private final boolean[] sold = new boolean[3];
    private final Map<Mob, Integer> gunners = new HashMap<>();

    private void openShop() {
        BlockPos at = domePos.offset(0, 0, 2);
        trader = create(domeLevel, "wandering_trader", at.getX() + 0.5, at.getY(), at.getZ() + 0.5, "gz_pet");
        if (trader == null) return;
        trader.setNoAi(true);
        trader.setCustomName(Component.literal("Торговец"));
        trader.setCustomNameVisible(true);
        goods = roll(domeLevel);
        Arrays.fill(sold, false);

        robPlate = domePos.offset(3, 0, -1);
        domeSet(robPlate, BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace("stone_pressure_plate"))
                .defaultBlockState());
        var sign = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("text_display"))
                .create(domeLevel, EntitySpawnReason.COMMAND);
        if (sign == null) return;
        sign.snapTo(robPlate.getX() + 0.5, robPlate.getY() + 0.9, robPlate.getZ() + 0.5, 0, 0);
        sign.addTag("gz_pet");
        domeLevel.addFreshEntity(sign);
        robSign = sign;
        run(domeLevel.getServer(), "data merge entity " + sign.getStringUUID()
                + " {billboard:\"center\",text:{text:\"ОГРАБИТЬ\",color:\"red\",bold:true}}");
    }

    private void closeShop() {
        if (trader != null) trader.discard();
        if (robSign != null) robSign.discard();
        trader = null;
        robSign = null;
        robPlate = null;
    }

    private static int price(int id) {
        Item item = ARTIFACTS.get(id).get();
        return legendary().contains(item) ? 240 : uncommon().contains(item) ? 120 : 60;
    }

    private static int loot(ServerPlayer p) {
        int total = 0;
        for (int i = 0; i < 36; i++) total += value(p.getInventory().getItem(i));
        return total;
    }

    // оплата лутом: сначала уходит самое дешёвое
    private static void pay(ServerPlayer p, int price) {
        var inventory = p.getInventory();
        List<Integer> slots = new ArrayList<>();
        for (int i = 0; i < 36; i++) if (value(inventory.getItem(i)) > 0) slots.add(i);
        slots.sort(java.util.Comparator.comparingInt(i -> value(inventory.getItem(i).copyWithCount(1))));
        for (int slot : slots) {
            ItemStack stack = inventory.getItem(slot);
            int take = 1;
            while (take < stack.getCount() && value(stack.copyWithCount(take)) < price) take++;
            price -= value(stack.copyWithCount(take));
            stack.shrink(take);
            if (price <= 0) return;
        }
    }

    private void talk(PlayerInteractEvent.EntityInteract event) {
        if (trader == null || event.getTarget() != trader) return;
        event.setCanceled(true);
        if (event.getEntity() instanceof ServerPlayer p) showShop(p);
    }

    private void showShop(ServerPlayer p) {
        List<Integer> data = new ArrayList<>(List.of(-2, loot(p)));
        for (int i = 0; i < 3; i++) {
            data.add(sold[i] ? -1 : goods[i]);
            data.add(price(goods[i]));
        }
        PacketDistributor.sendToPlayer(p, new ChoicePayload(data));
    }

    private void buy(ServerPlayer p, int slot) {
        if (trader == null || slot < 0 || slot > 2 || sold[slot] || !inDome(p)) return;
        int price = price(goods[slot]);
        if (loot(p) < price) return;
        pay(p, price);
        sold[slot] = true;
        grant(p, goods[slot]);
        at(p.level(), p.getX(), p.getY(), p.getZ(), "playsound minecraft:entity.wandering_trader.yes neutral @a ~ ~ ~ 1 1");
    }

    // наступили на плиту: каждому по предмету, купол рушится, торговец берётся за дробовик
    private void rob(List<ServerPlayer> players) {
        ServerLevel level = domeLevel;
        Vec3 spot = trader.position();
        for (ServerPlayer p : players) {
            if (p.isAlive() && inDome(p)) grant(p, goods[p.getRandom().nextInt(3)]);
        }
        removeDome(true);
        Mob gunner = create(level, "wandering_trader", spot.x, spot.y, spot.z, "gz_mob");
        if (gunner == null) return;
        gunner.addTag("gz_trader");
        gunner.removeAllGoals(goal -> true);
        gunner.setCustomName(Component.literal("Разъярённый торговец"));
        gunner.setCustomNameVisible(true);
        base(gunner, Attributes.MAX_HEALTH, 350 + 150 * stage);
        base(gunner, Attributes.MOVEMENT_SPEED, 0.5);
        gunner.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, MobEffectInstance.INFINITE_DURATION, 1));
        gunner.setHealth(350 + 150 * stage);
        equip(gunner, EquipmentSlot.MAINHAND, SHOTGUN.get());
        gunners.put(gunner, 60);
        say(level.getServer(), "Ограбление! Торговец достаёт дробовик");
        at(level, spot.x, spot.y, spot.z, "playsound minecraft:entity.wandering_trader.hurt hostile @a ~ ~ ~ 2 0.6");
    }

    private void gunnerTick(List<ServerPlayer> players) {
        for (var it = gunners.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Mob gunner = entry.getKey();
            if (!gunner.isAlive() || gunner.isRemoved()) {
                it.remove();
                continue;
            }
            ServerLevel level = (ServerLevel) gunner.level();
            ServerPlayer target = players.stream()
                    .filter(p -> p.level() == level && p.isAlive() && !p.isCreative() && !p.isSpectator() && !inDome(p))
                    .min(java.util.Comparator.comparingDouble(gunner::distanceToSqr)).orElse(null);
            if (target == null) continue;
            gunner.getLookControl().setLookAt(target);
            double distance = gunner.distanceTo(target);
            if (ticks % 10 == 0) {
                if (distance > 5) gunner.getNavigation().moveTo(target, 1.4);
                else gunner.getNavigation().stop();
            }
            int wait = Math.max(entry.getValue() - 1, 0);
            if (wait == 12 && distance < 14) { // щелчок затвора перед выстрелом
                at(level, gunner.getX(), gunner.getY(), gunner.getZ(), "playsound minecraft:item.crossbow.loading_end hostile @a ~ ~ ~ 2 0.7");
            }
            if (wait == 0 && distance < 16 && gunner.hasLineOfSight(target)) {
                shoot(level, gunner, target, distance);
                wait = 30;
            }
            entry.setValue(wait);
        }
    }

    private void shoot(ServerLevel level, Mob gunner, ServerPlayer target, double distance) {
        Vec3 muzzle = gunner.position().add(0, 1.4, 0);
        Vec3 aim = target.position().add(0, 1, 0).subtract(muzzle).normalize();
        for (int pellet = 0; pellet < 7; pellet++) {
            Vec3 way = aim.add((gunner.getRandom().nextFloat() - 0.5) * 0.35, (gunner.getRandom().nextFloat() - 0.5) * 0.2,
                    (gunner.getRandom().nextFloat() - 0.5) * 0.35).normalize();
            for (double d = 1; d < 14; d += 1.5) {
                Vec3 point = muzzle.add(way.scale(d));
                at(level, point.x, point.y, point.z, "particle minecraft:crit ~ ~ ~ 0 0 0 0 1 force");
            }
        }
        Vec3 flash = muzzle.add(aim);
        at(level, flash.x, flash.y, flash.z, "particle minecraft:flame ~ ~ ~ 0.2 0.2 0.2 0.05 25 force");
        at(level, flash.x, flash.y, flash.z, "particle minecraft:smoke ~ ~ ~ 0.3 0.3 0.3 0.05 25 force");
        at(level, muzzle.x, muzzle.y, muzzle.z, "playsound minecraft:entity.generic.explode hostile @a ~ ~ ~ 2 1.9");
        target.hurtServer(level, level.damageSources().mobAttack(gunner), (float) Math.max(6, 20 - distance));
        target.push(aim.x * 1.1, 0.35, aim.z * 1.1);
        target.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(target));
    }

    private void domeTick(List<ServerPlayer> players) {
        if (domeCooldown > 0) domeCooldown--;
        if (domePos == null) return;
        boolean inside = false;
        for (ServerPlayer p : players) {
            if (!p.isAlive() || !inDome(p)) continue;
            inside = true;
            if (p.tickCount % 60 == 0) p.heal(1);
        }
        if (inside) domeEntered = true;
        else if (domeEntered) {
            removeDome(true);
            return;
        }
        if (trader != null && players.stream().anyMatch(p -> p.level() == domeLevel && p.isAlive()
                && !p.isSpectator() && p.blockPosition().equals(robPlate))) {
            rob(players);
            return;
        }
        double keep = DOME + 2;
        for (Mob mob : domeLevel.getEntitiesOfClass(Mob.class, new AABB(domePos).inflate(keep),
                m -> foe(m) && m.isAlive())) {
            double dx = mob.getX() - (domePos.getX() + 0.5), dz = mob.getZ() - (domePos.getZ() + 0.5);
            double length = Math.hypot(dx, dz);
            if (length >= keep) continue;
            if (length < 0.1) {
                dx = 1;
                length = 1;
            }
            mob.getNavigation().stop();
            mob.teleportTo(domePos.getX() + 0.5 + dx / length * keep, mob.getY(), domePos.getZ() + 0.5 + dz / length * keep);
        }
        for (Projectile shot : domeLevel.getEntitiesOfClass(Projectile.class, new AABB(domePos).inflate(DOME),
                e -> !(e.getOwner() instanceof ServerPlayer))) {
            shot.discard();
        }
    }

    private void removeDome(boolean broken) {
        if (domePos == null) return;
        if (broken) {
            at(domeLevel, domePos.getX() + 0.5, domePos.getY() + 2, domePos.getZ() + 0.5,
                    "particle minecraft:block{block_state:\"minecraft:glass\"} ~ ~ ~ 3 2 3 0.1 300 force");
            at(domeLevel, domePos.getX(), domePos.getY(), domePos.getZ(),
                    "playsound minecraft:block.glass.break master @a ~ ~ ~ 3 0.6");
            domeCooldown = 3600;
            say(domeLevel.getServer(), "Купол треснул и рассыпался");
        }
        closeShop();
        domeBlocks.forEach((pos, state) -> domeLevel.setBlock(pos, state, 18));
        domeBlocks.clear();
        domePos = null;
    }

    private void useItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        ItemStack stack = event.getItemStack();
        if (running && (stack.is(Items.BOW) || hero(p).role == Role.CATS && (stack.is(Items.FISHING_ROD) || stack.is(Items.CROSSBOW) || stack.is(Items.TRIDENT)))) { // тетиву тянуть не нужно
            event.setCanceled(true);
            return;
        }
        if (running && stack.is(Items.FISHING_ROD)) {
            event.setCanceled(true);
            if (!p.getCooldowns().isOnCooldown(stack)) {
                p.getCooldowns().addCooldown(stack, Math.max(5, (int) (14 * haste(p))));
                hook(p);
            }
            return;
        }
        if (stack.is(HOME.get())) {
            event.setCanceled(true);
            stack.shrink(1);
            p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
            p.resetFallDistance();
        } else if (stack.is(PEARL.get())) {
            event.setCanceled(true);
            if (p.getCooldowns().isOnCooldown(stack)) return;
            // здоровье тратится при приземлении, поэтому на пороге смерти бросать нельзя
            if (p.getHealth() <= 6) {
                p.sendSystemMessage(Component.literal("Слишком мало здоровья для жемчуга"));
                return;
            }
            var entity = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace("ender_pearl"))
                    .create(p.level(), EntitySpawnReason.COMMAND);
            if (!(entity instanceof Projectile pearl)) return;
            pearl.setOwner(p);
            pearl.snapTo(p.getX(), p.getEyeY(), p.getZ(), p.getYRot(), p.getXRot());
            pearl.setDeltaMovement(p.getLookAngle().scale(1.6));
            p.level().addFreshEntity(pearl);
            p.getCooldowns().addCooldown(stack, 30);
        }
    }

    private void launch(ServerPlayer p, Vec3 velocity) {
        p.setDeltaMovement(velocity);
        p.connection.send(new ClientboundSetEntityMotionPacket(p));
        safeFall.put(p.getUUID(), 80);
    }



    // удочка: врагов рывком тянет к игроку, за блок подтягивает самого игрока
    private void hook(ServerPlayer p) {
        Vec3 from = p.getEyePosition();
        var block = p.pick(36, 0, false);
        boolean solid = block.getType() == HitResult.Type.BLOCK;
        double limit = solid ? from.distanceTo(block.getLocation()) : 36;
        Vec3 to = from.add(p.getLookAngle().scale(limit));
        LivingEntity caught = null;
        double best = limit;
        for (LivingEntity e : enemies(p, new AABB(from, to).inflate(1))) {
            var point = e.getBoundingBox().inflate(0.9).clip(from, to);
            if (point.isPresent() && from.distanceTo(point.get()) < best) {
                best = from.distanceTo(point.get());
                caught = e;
            }
        }
        Vec3 end;
        if (caught != null) {
            end = caught.position().add(0, 1, 0);
            for (LivingEntity e : enemies(p, caught.getBoundingBox().inflate(2.5 * radius(p)))) {
                Vec3 pull = p.position().subtract(e.position());
                double speed = Math.min(3.2, 0.6 + pull.length() * 0.18);
                Vec3 dir = pull.normalize().scale(speed);
                e.setDeltaMovement(dir.x, dir.y + 0.45, dir.z);
                e.needsSync = true;
                hits.add(new Hit(p, e, 5, 0));
            }
        } else if (solid) {
            end = block.getLocation();
            Vec3 pull = end.subtract(p.position());
            Vec3 dir = pull.normalize().scale(Math.min(2.8, 0.7 + pull.length() * 0.12));
            launch(p, dir.add(0, 0.35, 0));
        } else {
            return;
        }
        for (int i = 1; i <= 16; i++) {
            Vec3 point = from.lerp(end, i / 16.0);
            at(p.level(), point.x, point.y - 0.3, point.z, "particle minecraft:crit ~ ~ ~ 0 0 0 0 1 force");
        }
        at(p.level(), p.getX(), p.getY(), p.getZ(), "playsound minecraft:entity.fishing_bobber.throw player @a ~ ~ ~ 1 0.8");
    }



    private static final String[] RAP = {
            "Йо! Я на доске, а ты пешком в тоске!",
            "Уроки не сделал, зато сделал круг!",
            "Мой флоу горячей, чем в аду утюг!",
            "Ты машешь мечом, а я мимо - вжух!",
            "Мама зовёт ужинать, но я ещё тут!",
            "Рифма как крипер: бабах - и капут!",
            "Двойка по алгебре, пятёрка по стилю!",
            "Догони сначала, потом говори мне!",
            "Кручусь вокруг, как спиннер в кармане!",
            "Мой скейт быстрее твоих обещаний!",
            "Золото в рюкзаке звенит: дзынь-дзынь!",
            "Сменку забыл, но не скорость, аминь!"};

    private Mob rapper;
    private Entity board, bubble;
    private Vec3 skateCenter;
    private double skateAngle;
    private int skateTime, nextRapper;

    private void spawnRapper(ServerPlayer p) {
        ServerLevel level = p.level();
        rapper = create(level, "villager", p.getX() + 6, p.getY(), p.getZ(), "gz_mob");
        if (rapper == null) return;
        rapper.addTag("gz_rapper");
        if (rapper instanceof net.minecraft.world.entity.AgeableMob child) child.setBaby(true);
        rapper.setNoAi(true);
        rapper.setCustomName(Component.literal("Школьник"));
        rapper.setCustomNameVisible(true);
        base(rapper, Attributes.MAX_HEALTH, 80 + 40 * stage);
        rapper.setHealth(80 + 40 * stage);
        board = display(level, "item_display", rapper.position());
        bubble = display(level, "text_display", rapper.position());
        if (board == null || bubble == null) return;
        run(level.getServer(), "data merge entity " + board.getStringUUID()
                + " {item:{id:\"gz:skateboard\",count:1},teleport_duration:2}");
        run(level.getServer(), "ride " + bubble.getStringUUID() + " mount " + rapper.getStringUUID());
        run(level.getServer(), "data merge entity " + bubble.getStringUUID()
                + " {billboard:\"center\",line_width:150,background:-1,transformation:{translation:[0f,1.1f,0f],"
                + "scale:[1f,1f,1f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}");
        skateCenter = p.position();
        skateTime = 0;
        say(level.getServer(), "Школьник выкатился читать рэп! Догоните его");
    }

    private Entity display(ServerLevel level, String type, Vec3 at) {
        var entity = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.withDefaultNamespace(type))
                .create(level, EntitySpawnReason.COMMAND);
        if (entity == null) return null;
        entity.snapTo(at.x, at.y, at.z, 0, 0);
        entity.addTag("gz_pet");
        level.addFreshEntity(entity);
        return entity;
    }

    private void removeRapper() {
        if (board != null) board.discard();
        if (bubble != null) bubble.discard();
        board = null;
        bubble = null;
        rapper = null;
    }

    // катается кругами; центр круга догоняет игрока с опозданием, а радиус то растёт, то сжимается
    private void rapperTick(List<ServerPlayer> players) {
        if (rapper == null) {
            if (--nextRapper <= 0) {
                ServerPlayer p = players.get(players.get(0).getRandom().nextInt(players.size()));
                if (runMobs(p.level().getServer()).size() < LIMIT) spawnRapper(p);
                nextRapper = 4800 + p.getRandom().nextInt(2400);
            }
            return;
        }
        if (!rapper.isAlive() || rapper.isRemoved()) {
            removeRapper();
            return;
        }
        ServerLevel level = (ServerLevel) rapper.level();
        ServerPlayer p = players.stream().filter(o -> o.level() == level && o.isAlive() && !o.isSpectator() && !inDome(o))
                .min(java.util.Comparator.comparingDouble(rapper::distanceToSqr)).orElse(null);
        if (p == null) return;
        skateTime++;
        Vec3 lag = p.position().subtract(skateCenter);
        skateCenter = lag.length() > 24 ? p.position() : skateCenter.add(lag.scale(0.04));
        double radius = 4.5 + 2 * Math.sin(skateTime / 50.0);
        skateAngle += 0.28 / radius;
        double x = skateCenter.x + Math.cos(skateAngle) * radius;
        double z = skateCenter.z + Math.sin(skateAngle) * radius;
        int y = floorY(level, (int) Math.floor(x), (int) Math.floor(z), p.getBlockY());
        float yaw = (float) Math.toDegrees(skateAngle);
        rapper.setPos(x, y + 0.2, z);
        rapper.setYRot(yaw);
        rapper.setYBodyRot(yaw);
        rapper.setYHeadRot(yaw);
        if (board != null) {
            board.setPos(x, y + 0.25, z);
            board.setYRot(yaw);
        }
        if (skateTime % 60 == 1 && bubble != null) {
            run(level.getServer(), "data merge entity " + bubble.getStringUUID() + " {text:{text:\""
                    + RAP[rapper.getRandom().nextInt(RAP.length)] + "\",color:\"black\"}}");
            at(level, x, y + 1, z, "particle minecraft:note ~ ~ ~ 0.5 0.4 0.5 1 6 force");
            at(level, x, y, z, "playsound minecraft:entity.villager.ambient neutral @a ~ ~ ~ 1.5 1.6");
        }
    }

    private void spawnHerder(ServerPlayer p) {
        ServerLevel level = p.level();
        int x = (int) p.getX() + 10, z = (int) p.getZ() + 4;
        int y = floorY(level, x, z, p.getBlockY());
        Mob llama = create(level, "llama", x + 0.5, y, z + 0.5, "gz_mob");
        Mob rider = create(level, "vindicator", x + 0.5, y + 1.5, z + 0.5, "gz_mob");
        if (llama == null || rider == null) return;
        int players = level.getServer().getPlayerList().getPlayers().size();
        double health = (150 + 60 * stage) * (1 + 0.6 * (players - 1));
        rider.setCustomName(Component.literal(HERDER));
        rider.setCustomNameVisible(true);
        base(rider, Attributes.MAX_HEALTH, health);
        rider.setHealth((float) health);
        rider.addEffect(new MobEffectInstance(MobEffects.GLOWING, MobEffectInstance.INFINITE_DURATION, 0));
        llama.setCustomName(Component.literal("Лама погонщика"));
        base(llama, Attributes.MAX_HEALTH, 60);
        base(llama, Attributes.MOVEMENT_SPEED, 0.3);
        llama.setHealth(60);
        run(level.getServer(), "ride " + rider.getStringUUID() + " mount " + llama.getStringUUID());
        herder = rider;
        herderTimer = 160;
        say(level.getServer(), "Появился " + HERDER + "! Он крадёт артефакты");
    }

    private void giveBack(MinecraftServer s) {
        for (Stolen item : stolen) {
            owned.computeIfAbsent(item.owner(), k -> new int[ARTIFACTS.size()])[item.item()]++;
        }
        stolen.clear();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) {
            applyStats(p);
            sync(p);
        }
    }

    // погонщик тянет артефакт из игрока и становится сильнее
    private void steal(ServerPlayer p) {
        int[] items = owned.get(p.getUUID());
        if (items == null) return;
        List<Integer> have = new ArrayList<>();
        for (int i = 0; i < items.length; i++) {
            if (items[i] > 0) have.add(i);
        }
        if (have.isEmpty()) return;
        int id = have.get(p.getRandom().nextInt(have.size()));
        items[id]--;
        stolen.add(new Stolen(p.getUUID(), id));
        applyStats(p);
        sync(p);
        herder.heal(30);
        var effect = List.of(MobEffects.SPEED, MobEffects.STRENGTH, MobEffects.RESISTANCE, MobEffects.REGENERATION)
                .get(stolen.size() % 4);
        herder.addEffect(new MobEffectInstance(effect, MobEffectInstance.INFINITE_DURATION, Math.min(stolen.size() / 4, 2)));
        Vec3 from = p.position().add(0, 1, 0), to = herder.position().add(0, 1, 0);
        for (int i = 0; i <= 12; i++) {
            Vec3 point = from.lerp(to, i / 12.0);
            at(p.level(), point.x, point.y, point.z, "particle minecraft:witch ~ ~ ~ 0.1 0.1 0.1 0 3 force");
        }
        say(p.level().getServer(), "Погонщик вытянул у " + p.getScoreboardName() + ": "
                + new ItemStack(ARTIFACTS.get(id).get()).getHoverName().getString());
    }

    private void buildGolem(ServerPlayer p) {
        double angle = p.getRandom().nextFloat() * Math.PI * 2;
        int x = (int) Math.floor(p.getX() + Math.cos(angle) * 9);
        int z = (int) Math.floor(p.getZ() + Math.sin(angle) * 9);
        builds.add(new Build(p.level(), new BlockPos(x, floorY(p.level(), x, z, p.getBlockY()), z)));
        say(p.level().getServer(), "Кто-то собирает голема...");
    }

    // тело голема вырастает из железных блоков по одному
    private void buildTick() {
        int[][] parts = {{0, 0}, {0, 1}, {-1, 1}, {1, 1}, {0, 2}};
        for (Iterator<Build> it = builds.iterator(); it.hasNext(); ) {
            Build b = it.next();
            BlockPos base = b.pos;
            if (b.time % 14 == 0 && b.time / 14 < parts.length) {
                int[] part = parts[b.time / 14];
                BlockPos pos = base.offset(part[0], part[1], 0);
                if (b.level.getBlockState(pos).canBeReplaced()) {
                    b.level.setBlockAndUpdate(pos, Blocks.IRON_BLOCK.defaultBlockState());
                    b.placed.add(pos);
                }
                at(b.level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        "particle minecraft:electric_spark ~ ~ ~ 0.6 0.6 0.6 0.2 30 force");
                at(b.level, pos.getX(), pos.getY(), pos.getZ(), "playsound minecraft:block.anvil.use hostile @a ~ ~ ~ 1 1.4");
            }
            if (++b.time < 14 * parts.length + 20) continue;
            it.remove();
            b.clear();
            Mob golem = create(b.level, "iron_golem", base.getX() + 0.5, base.getY(), base.getZ() + 0.5, "gz_mob");
            if (golem == null) continue;
            golem.addTag("gz_golem");
            golem.setCustomName(Component.literal("Сборный голем"));
            base(golem, Attributes.MAX_HEALTH, 100 + 40 * stage);
            golem.setHealth(100 + 40 * stage);
            golems.put(golem, new Golem());
        }
    }

    private static class Golem {
        int spin = 60, windup, shot = 160;
    }

    private static class Shell {
        final ServerLevel level;
        final Vec3 from, to;
        int time;

        Shell(ServerLevel level, Vec3 from, Vec3 to) {
            this.level = level;
            this.from = from;
            this.to = to;
        }
    }

    private void golemTick(List<ServerPlayer> players) {
        for (var it = golems.entrySet().iterator(); it.hasNext(); ) {
            var entry = it.next();
            Mob golem = entry.getKey();
            Golem g = entry.getValue();
            if (!golem.isAlive() || golem.isRemoved()) {
                it.remove();
                continue;
            }
            ServerLevel level = (ServerLevel) golem.level();
            ServerPlayer target = players.stream()
                    .filter(p -> p.level() == level && p.isAlive() && !p.isCreative() && !p.isSpectator() && !inDome(p))
                    .min(java.util.Comparator.comparingDouble(golem::distanceToSqr)).orElse(null);
            if (target == null) continue;
            if (ticks % 10 == 0) {
                golem.setTarget(target);
                golem.getNavigation().moveTo(target, 1.2);
            }
            double distance = golem.distanceTo(target);

            if (g.windup > 0) { // замах перед круговой атакой: есть секунда, чтобы отбежать
                golem.getNavigation().stop();
                if (g.windup % 4 == 0) ring(level, golem, 6, "particle minecraft:flame");
                if (--g.windup == 0) slam(level, golem);
            } else if (--g.spin <= 0 && distance < 7) {
                g.spin = 110;
                g.windup = 20;
                at(level, golem.getX(), golem.getY(), golem.getZ(), "playsound minecraft:entity.iron_golem.repair hostile @a ~ ~ ~ 2 0.5");
            }

            if (--g.shot <= 0 && distance > 5 && distance < 32) {
                g.shot = 240 + golem.getRandom().nextInt(120);
                shells.add(new Shell(level, golem.position().add(0, 2.8, 0), target.position()));
                at(level, golem.getX(), golem.getY(), golem.getZ(), "playsound minecraft:entity.firework_rocket.launch hostile @a ~ ~ ~ 2 0.8");
            }
        }
    }

    private void ring(ServerLevel level, Mob center, double r, String particle) {
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI / 12;
            at(level, center.getX() + Math.cos(angle) * r, center.getY() + 0.2, center.getZ() + Math.sin(angle) * r,
                    particle + " ~ ~ ~ 0.1 0.1 0.1 0 2 force");
        }
    }

    // круговая атака: всех вокруг раскидывает в разные стороны
    private void slam(ServerLevel level, Mob golem) {
        ring(level, golem, 3, "particle minecraft:explosion");
        ring(level, golem, 6, "particle minecraft:cloud");
        at(level, golem.getX(), golem.getY(), golem.getZ(), "playsound minecraft:entity.generic.explode hostile @a ~ ~ ~ 2 0.7");
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, golem.getBoundingBox().inflate(6, 3, 6),
                e -> e != golem && e.isAlive() && !e.entityTags().contains("gz_pet"))) {
            if (e instanceof ServerPlayer p && (p.isCreative() || p.isSpectator() || inDome(p))) continue;
            double dx = e.getX() - golem.getX(), dz = e.getZ() - golem.getZ();
            double length = Math.max(Math.hypot(dx, dz), 0.1);
            if (e instanceof ServerPlayer p) p.hurtServer(level, level.damageSources().mobAttack(golem), 7);
            e.push(dx / length * 1.9, 0.9, dz / length * 1.9);
            if (e instanceof ServerPlayer p) { // иначе клиент игрока не почувствует отбрасывание
                p.connection.send(new net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket(p));
            }
        }
    }

    // фейерверк голема летит дугой в место, где стоял игрок
    private void shellTick() {
        for (Iterator<Shell> it = shells.iterator(); it.hasNext(); ) {
            Shell shell = it.next();
            double part = ++shell.time / 30.0;
            Vec3 point = shell.from.lerp(shell.to, part).add(0, Math.sin(part * Math.PI) * 4, 0);
            at(shell.level, point.x, point.y, point.z, "particle minecraft:firework ~ ~ ~ 0.05 0.05 0.05 0.02 6 force");
            if (shell.time % 5 == 0) {
                at(shell.level, shell.to.x, shell.to.y + 0.2, shell.to.z, "particle minecraft:flame ~ ~ ~ 1.2 0 1.2 0 14 force");
            }
            if (shell.time < 30) continue;
            it.remove();
            at(shell.level, shell.to.x, shell.to.y + 0.5, shell.to.z, "particle minecraft:firework ~ ~ ~ 0.2 0.2 0.2 0.35 120 force");
            at(shell.level, shell.to.x, shell.to.y + 0.5, shell.to.z, "particle minecraft:explosion ~ ~ ~ 1 0.5 1 0 6 force");
            at(shell.level, shell.to.x, shell.to.y, shell.to.z, "playsound minecraft:entity.firework_rocket.large_blast hostile @a ~ ~ ~ 2 1");
            at(shell.level, shell.to.x, shell.to.y, shell.to.z, "playsound minecraft:entity.firework_rocket.twinkle hostile @a ~ ~ ~ 2 1");
            for (ServerPlayer p : shell.level.getServer().getPlayerList().getPlayers()) {
                if (p.level() == shell.level && p.isAlive() && !inDome(p) && p.position().distanceTo(shell.to) < 3.5) {
                    p.hurtServer(shell.level, shell.level.damageSources().explosion(null, null), 8);
                }
            }
        }
    }

    // погонщик, големы и одичавшие мирные мобы
    private Mob squid;
    private Entity ink;
    private Vec3 inkPos, inkGoal;
    private int squidDelay = 3000, flight, inkTime, lonely;

    private void clearSquid() {
        if (ink != null) ink.discard();
        if (squid != null && squid.isAlive()) squid.discard();
        ink = null;
        squid = null;
        inkGoal = null;
        flight = lonely = 0;
        squidDelay = 4200;
    }

    private void clearRaiders() {
        clearSquid();
        squidDelay = 3000;
        raiders.keySet().forEach(m -> { if (m.isAlive()) m.discard(); });
        raiders.clear();
    }

    private boolean spawnSquid(ServerPlayer p) {
        ServerLevel level = p.level();
        squid = create(level, "glow_squid", p.getX() + 10, p.getY() + 9, p.getZ(), "gz_mob");
        if (squid == null) return false;
        squid.addTag("gz_special");
        squid.setCustomName(Component.literal("Чернильный левиафан").withColor(0x64F3FF));
        squid.setCustomNameVisible(true);
        squid.setNoGravity(true);
        squid.setNoAi(true);
        squid.noPhysics = true;
        squid.setGlowingTag(true);
        base(squid, Attributes.SCALE, 4.5);
        double hp = Math.min(1000, (200 + 50 * stage) * (1 + 0.4 * (level.players().size() - 1)));
        base(squid, Attributes.MAX_HEALTH, hp);
        squid.setHealth((float) hp);
        flight = lonely = 0;
        at(level, squid.getX(), squid.getY(), squid.getZ(),
                "playsound minecraft:entity.elder_guardian.curse hostile @a ~ ~ ~ 1 0.6");
        return true;
    }

    private void squidTick(List<ServerPlayer> players) {
        if (squid == null) {
            if (--squidDelay > 0) return;
            var options = players.stream().filter(p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
                    && !inDome(p) && !p.level().dimensionType().hasCeiling()).toList();
            if (options.isEmpty() || runMobs(players.get(0).level().getServer()).size() >= LIMIT
                    || !spawnSquid(options.get(players.get(0).getRandom().nextInt(options.size())))) squidDelay = 100;
            return;
        }
        if (squid.isRemoved() || !squid.isAlive()) { clearSquid(); return; }
        squid.setAirSupply(300);
        ServerLevel level = (ServerLevel) squid.level();
        if (ink != null) flyInk(level);
        ServerPlayer target = raidTarget(squid, players);
        if (target == null) {
            if (++lonely > 400) clearSquid();
            return;
        }
        lonely = 0;
        int phase = flight++ % 140;
        double angle = flight * 0.027;
        double dive = Math.clamp(Math.min((phase - 66) / 22.0, (138 - phase) / 18.0), 0.0, 1.0);
        double r = 10 - 7 * dive;
        Vec3 goal = target.position().add(r * Math.cos(angle), 9 + Math.sin(angle * 2) - 8 * dive, r * Math.sin(angle));
        if (phase < 35 || phase >= 65) {
            Vec3 step = goal.subtract(squid.position());
            Vec3 next = squid.position().add(step.scale(Math.min(1, 0.72 / Math.max(0.01, step.length()))));
            squid.teleportTo(next.x, next.y, next.z);
        }
        squid.setDeltaMovement(Vec3.ZERO);
        Vec3 origin = squid.position().add(0, -0.5, 0);
        if (phase == 35 && ink == null && squid.hasLineOfSight(target)) {
            inkPos = origin;
            inkGoal = target.position().add(0, 0.9, 0);
            inkTime = -25;
            ink = display(level, "item_display", inkPos);
            if (ink != null) {
                at(level, inkPos.x, inkPos.y, inkPos.z, "data merge entity " + ink.getStringUUID()
                        + " {item:{id:\"minecraft:ink_sac\",count:1},billboard:\"center\",teleport_duration:1,"
                        + "transformation:{translation:[0f,0f,0f],scale:[2f,2f,2f],left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f]}}");
                at(level, inkPos.x, inkPos.y, inkPos.z,
                        "playsound minecraft:entity.squid.squirt hostile @a ~ ~ ~ 1 0.6");
            }
        }
    }

    private void flyInk(ServerLevel level) {
        if (ink.isRemoved()) { ink = null; return; }
        if (++inkTime < 0) {
            if (inkTime % 3 == 0) {
                at(level, inkPos.x, inkPos.y, inkPos.z, "particle minecraft:squid_ink ~ ~ ~ 0.45 0.45 0.45 0.02 10 force");
                at(level, inkGoal.x, inkGoal.y - 0.75, inkGoal.z, "particle minecraft:glow ~ ~ ~ 0.8 0.1 0.8 0.02 10 force");
            }
            return;
        }
        Vec3 delta = inkGoal.subtract(inkPos);
        Vec3 next = inkPos.add(delta.normalize().scale(Math.min(0.24, delta.length())));
        var clip = level.clip(new net.minecraft.world.level.ClipContext(inkPos, next,
                net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, squid));
        boolean impact = clip.getType() == HitResult.Type.BLOCK || delta.length() <= 0.24;
        inkPos = clip.getType() == HitResult.Type.BLOCK ? clip.getLocation() : next;
        ink.teleportTo(inkPos.x, inkPos.y, inkPos.z);
        if (ticks % 2 == 0) at(level, inkPos.x, inkPos.y, inkPos.z,
                "particle minecraft:squid_ink ~ ~ ~ 0.23 0.23 0.23 0.02 5 force");
        for (ServerPlayer p : level.players()) if (!p.isSpectator() && !p.isCreative() && p.isAlive()
                && p.getBoundingBox().inflate(0.65).contains(inkPos)) impact = true;
        if (!impact) return;
        at(level, inkPos.x, inkPos.y, inkPos.z, "particle minecraft:squid_ink ~ ~ ~ 1.1 0.6 1.1 0.15 90 force");
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator() || p.isCreative() || inDome(p)
                    || p.getBoundingBox().distanceToSqr(inkPos) > 9) continue;
            if (level.clip(new net.minecraft.world.level.ClipContext(inkPos, p.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER,
                    net.minecraft.world.level.ClipContext.Fluid.NONE, squid)).getType() == HitResult.Type.BLOCK) continue;
            if (p.hurtServer(level, level.damageSources().mobAttack(squid), 8 + stage))
                p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 45, 0));
        }
        ink.discard();
        ink = null;
    }

    private static final class Raider {
        final String type;
        int timer;
        Vec3 aim, start;
        Raider(String type, int timer) { this.type = type; this.timer = timer; }
    }

    private final Map<Mob, Raider> raiders = new HashMap<>();

    private boolean spawnSpecial(ServerLevel level, String type, double x, int y, double z, int health, String elite) {
        String title = switch (type) {
            case "fox" -> "Рыжая стрела";
            case "polar_bear" -> "Ледолом";
            case "mooshroom" -> "Споровик";
            case "skeleton_horse" -> "Грозовой скакун";
            default -> null;
        };
        if (title == null) return false;
        Mob mob = create(level, type, x, y, z, "gz_mob");
        if (mob == null) return false;
        mob.addTag("gz_special");
        mob.setCustomName(Component.literal(elite == null ? title : title + " • " + elite));
        mob.setGlowingTag(elite != null);
        base(mob, Attributes.MAX_HEALTH, health);
        mob.setHealth(health);
        base(mob, Attributes.FOLLOW_RANGE, 48);
        arm(mob, type, elite != null);
        raiders.put(mob, new Raider(type, 20 + level.getRandom().nextInt(30)));
        return true;
    }

    private ServerPlayer raidTarget(Mob mob, List<ServerPlayer> players) {
        return players.stream().filter(p -> p.isAlive() && !p.isSpectator() && !p.isCreative()
                && p.level() == mob.level() && !inDome(p) && p.distanceToSqr(mob) < 64 * 64)
                .min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
    }

    private void raiderTick(List<ServerPlayer> players) {
        squidTick(players);
        for (var it = raiders.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            Mob mob = entry.getKey();
            Raider a = entry.getValue();
            if (!mob.isAlive() || mob.isRemoved()) { it.remove(); continue; }
            ServerPlayer target = raidTarget(mob, players);
            if (target == null) { a.aim = null; continue; }
            ServerLevel level = target.level();
            boolean bear = a.type.equals("polar_bear"), fox = a.type.equals("fox");
            boolean spores = a.type.equals("mooshroom");
            double reach = bear ? 5 : fox ? 10 : 16;
            if (a.aim == null) {
                if (ticks % 10 == 0) mob.getNavigation().moveTo(target, 1.35);
                if (--a.timer > 0 || mob.distanceTo(target) > reach || !mob.hasLineOfSight(target)) continue;
                a.start = mob.position();
                a.aim = bear ? a.start : target.position();
                a.timer = fox ? 14 : 26;
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(target, 60, 60);
                at(level, a.start.x, a.start.y, a.start.z,
                        "playsound minecraft:block.note_block.pling hostile @a ~ ~ ~ 0.6 0.7");
            }
            Vec3 path = a.aim.subtract(a.start);
            if (--a.timer > 0) {
                if (a.timer % 5 == 0) for (int i = 0; i < 10; i++) {
                    double angle = Math.PI * i / 5;
                    double radius = bear ? 5 : 3;
                    Vec3 v = bear || spores ? a.aim.add(radius * Math.cos(angle), 0, radius * Math.sin(angle))
                            : a.start.lerp(a.aim, (i + 1) / 10.0);
                    String particle = bear ? "snowflake" : spores ? "happy_villager" : fox ? "flame" : "electric_spark";
                    at(level, v.x, v.y + 0.25, v.z, "particle minecraft:" + particle + " ~ ~ ~ 0 0.1 0 0 2 force");
                }
                continue;
            }
            if (fox) {
                Vec3 velocity = path.normalize().scale(1.7);
                mob.push(velocity.x, 0.35, velocity.z);
                mob.needsSync = true;
            }
            for (ServerPlayer p : players) {
                if (p.level() != level || !p.isAlive() || p.isSpectator() || p.isCreative() || inDome(p)
                        || !mob.hasLineOfSight(p)) continue;
                if (bear || spores) {
                    if (p.position().distanceTo(a.aim) > (bear ? 5 : 3)) continue;
                } else {
                    var box = p.getBoundingBox().inflate(0.7);
                    if (!box.contains(a.aim) && box.clip(a.start.add(0, 0.6, 0), a.aim.add(0, 0.6, 0)).isEmpty()) continue;
                }
                if (!p.hurtServer(level, level.damageSources().mobAttack(mob), (bear ? 6 : spores ? 3 : 5) + stage)) continue;
                if (bear) {
                    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                    p.push(0, 0.55, 0);
                    p.needsSync = true;
                } else if (spores) p.addEffect(new MobEffectInstance(MobEffects.POISON, 65, 0));
                else if (!fox) p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
            }
            at(level, a.aim.x, a.aim.y + 0.6, a.aim.z, "particle minecraft:"
                    + (bear ? "snowflake" : spores ? "sneeze" : fox ? "crit" : "electric_spark")
                    + " ~ ~ ~ 1 0.4 1 0.1 32 force");
            a.aim = null;
            a.timer = fox ? 44 : 75;
        }
    }

    private void invaders(List<ServerPlayer> players) {
        ServerPlayer random = players.get(players.get(0).getRandom().nextInt(players.size()));
        if (herder == null && --nextHerder <= 0 && runMobs(random.level().getServer()).size() < LIMIT) {
            spawnHerder(random);
            nextHerder = 4800 + random.getRandom().nextInt(2400);
        }
        if (--nextGolem <= 0 && runMobs(random.level().getServer()).size() < LIMIT) {
            buildGolem(random);
            nextGolem = 2400 + random.getRandom().nextInt(1600);
        }
        if (herder != null) {
            if (herder.isRemoved() && herder.isAlive()) { // пропал, не умерев: вернуть украденное
                giveBack(random.level().getServer());
                herder = null;
            } else if (--herderTimer <= 0) {
                herderTimer = 160;
                players.stream().filter(p -> p.level() == herder.level() && p.distanceTo(herder) < 28 && !inDome(p))
                        .findAny().ifPresent(this::steal);
            }
        }
        if (ticks % 10 != 0) return;
        java.util.Set<Mob> done = new java.util.HashSet<>();
        for (ServerPlayer p : players) {
            if (!p.isAlive() || p.isCreative() || p.isSpectator() || inDome(p)) continue;
            ServerLevel level = p.level();
            for (Mob mob : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(40),
                    m -> !(m instanceof Enemy) && m.isAlive() && m.entityTags().contains("gz_mob")
                            && !m.entityTags().contains("gz_special") && !m.entityTags().contains("gz_golem") && !m.entityTags().contains("gz_trader") && !m.entityTags().contains("gz_rapper"))) {
                if (!done.add(mob)) continue;
                mob.getNavigation().moveTo(p, 1.4);
                double distance = mob.distanceTo(p);
                if (distance < mob.getBbWidth() + 1.4 && ticks % 20 == 0) {
                    p.hurtServer(level, level.damageSources().mobAttack(mob), 3);
                }
                if (kind(mob).equals("pig") && distance < 3.5 && !fuses.containsKey(mob)) {
                    fuses.put(mob, 20);
                    at(level, mob.getX(), mob.getY(), mob.getZ(), "playsound minecraft:entity.creeper.primed hostile @a ~ ~ ~ 2 1.4");
                }
                // курица держит расстояние и стреляет издалека
                if (kind(mob).equals("chicken") && distance < 10) mob.getNavigation().stop();
                // особые приёмы раз в 4 секунды
                if ((ticks / 10 + mob.getId()) % 8 != 0) continue;
                String name = mob.getName().getString();
                Vec3 way = p.position().subtract(mob.position()).normalize();
                if (kind(mob).equals("chicken") && distance < 20) {
                    lob(level, mob, p);
                } else if (kind(mob).equals("pig")) {
                    // свинья взрывается отдельно, когда подбежит
                } else if (name.endsWith("овца") && distance < 10) { // сонная шерсть
                    p.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
                    at(level, p.getX(), p.getY() + 1, p.getZ(), "particle minecraft:cloud ~ ~ ~ 0.4 0.6 0.4 0 20 force");
                } else if (distance < 14) { // рывок-таран
                    mob.push(way.x * 1.2 * (1 - slow()), 0.45, way.z * 1.2 * (1 - slow()));
                }
            }
        }
    }

    private void spawnBoss(MinecraftServer s, ServerPlayer p) {
        bossAlive = true;
        int players = s.getPlayerList().getPlayers().size();
        spawn(s, p, "vindicator", BOSS, 8, 0, 10 + 10 * stage * players);
        say(s, "Появился " + BOSS + "!");
    }

    private void stop(MinecraftServer s, String text) {
        choosing = false; running = false; bossAlive = false;
        resetFinale();
        for (var player : s.getPlayerList().getPlayers())
            PacketDistributor.sendToPlayer(player, new ChoicePayload(List.of(-4)));
        pending.clear();
        rockets.clear();

        for (ServerPlayer p : s.getPlayerList().getPlayers()) removeKit(p);
        heroes.clear();
        styles.clear();
        hits.clear();
        bleeding.clear();
        clearPets();
        clearBars();
        builds.forEach(Build::clear);
        builds.clear();
        chases.clear();
        removeRapper();
        arrows.keySet().forEach(Entity::discard);
        arrows.clear();
        swings.clear();
        lobs.forEach(lob -> lob.egg.discard());
        lobs.clear();
        fuses.clear();
        gunners.clear();
        golems.clear();
        shells.clear();
        stolen.clear();
        herder = null;
        removeDome(false);
        domeCooldown = 0;
        run(s, "kill @e[tag=gz_pet]");
        quest = 0;
        victory = false;
        returnGate = null;
        endEvent();
        clearCaches(s);
        run(s, "gamerule natural_health_regeneration true");
        run(s, "kill @e[tag=gz_mob]");
        say(s, text);
    }

    private void spawn(MinecraftServer s, ServerPlayer p, String type, String name,
                       int dx, int dz, int hpLevel) {
        summon(s, p, type, name, p.getX() + dx, p.getZ() + dz, hpLevel);
    }

    private void summon(MinecraftServer s, ServerPlayer p, String type, String name, double x, double z, int hpLevel) {
        int health = 20 + 4 * Math.min(hpLevel, 250);
        String nbt = "{Tags:[\"gz_mob\",\"gz_new\"],PersistenceRequired:1b"
                + ",attributes:[{id:\"minecraft:max_health\",base:" + health + "},"
                + "{id:\"minecraft:follow_range\",base:64}],Health:" + health + "f"
                + (name == null ? "" : ",CustomName:\"" + name + "\"") + "}";
        int y = floorY(p.level(), (int) Math.floor(x), (int) Math.floor(z), p.getBlockY());
        if (spawnSpecial(p.level(), type, x, y, z, health, name)) return;
        at(p.level(), x, y, z, "summon minecraft:" + type + " ~ ~ ~ " + nbt);
        if (name != null) {
            run(s, "effect give @e[tag=gz_new] minecraft:glowing infinite 0 true");
            run(s, "effect give @e[tag=gz_new] minecraft:strength infinite 0 true");
        }
        for (Mob mob : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64),
                m -> m.entityTags().contains("gz_new"))) {
            arm(mob, type, name != null);
        }
        run(s, "tag @e[tag=gz_new] remove gz_new");
    }

    private static final int LIMIT = 30; // больше врагов забега одновременно не бывает
    private final Map<Mob, Chase> chases = new HashMap<>();

    private static class Chase {
        double best = 1000;
        int stuck;
    }

    private List<Mob> runMobs(MinecraftServer s) {
        List<Mob> mobs = new ArrayList<>();
        for (ServerLevel level : s.getAllLevels()) {
            for (Entity e : level.getAllEntities()) {
                if (e instanceof Mob mob && mob.isAlive() && mob.entityTags().contains("gz_mob")) mobs.add(mob);
            }
        }
        return mobs;
    }

    // в начале забега враги на 80% медленнее, за 15 минут это проходит
    private double slow() {
        return 0.8 * Math.max(0, 1 - ticks / 18000.0);
    }

    private static boolean portalBlock(BlockState state) {
        return state.is(Blocks.OBSIDIAN) || state.is(Blocks.CRYING_OBSIDIAN) || state.is(Blocks.NETHER_PORTAL);
    }

    // мобов отгоняет от портала задания и выталкивает из любых порталов
    private void guardPortals(MinecraftServer s) {
        for (Mob mob : runMobs(s)) {
            boolean atQuest = (quest == 1 || quest == 2) && mob.level() == s.overworld()
                    && mob.blockPosition().closerThan(questPos, 5);
            if (!atQuest && !mob.level().getBlockState(mob.blockPosition()).is(Blocks.NETHER_PORTAL)) continue;
            Vec3 center = atQuest ? Vec3.atCenterOf(questPos) : Vec3.atCenterOf(mob.blockPosition());
            double dx = mob.getX() - center.x, dz = mob.getZ() - center.z;
            double length = Math.hypot(dx, dz);
            if (length < 0.1) {
                dx = 0;
                dz = 1;
                length = 1;
            }
            mob.getNavigation().stop();
            mob.teleportTo(center.x + dx / length * 6, mob.getY(), center.z + dz / length * 6);
        }
    }

    // раз в секунду: замедление и уборка тех, кто 20 секунд не может добраться
    private void mobTick(MinecraftServer s, List<ServerPlayer> players) {
        chases.keySet().removeIf(m -> !m.isAlive() || m.isRemoved());
        for (Mob mob : runMobs(s)) {
            String name = mob.getName().getString();
            if (mob == squid || name.equals(RUNNER)) continue;
            var speed = mob.getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null && !mob.entityTags().contains("gz_trader")) {
                speed.addOrUpdateTransientModifier(new AttributeModifier(Identifier.fromNamespaceAndPath("gz", "slow"),
                        -slow(), AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            // боссы и особые враги не исчезают
            if (mob == keeper || mob == herder || mob.isVehicle() || mob.entityTags().contains("gz_trader") || mob == rapper || name.equals(BOSS) || name.equals(GUARD)) continue;
            ServerPlayer near = players.stream().filter(p -> p.level() == mob.level() && p.isAlive())
                    .min(java.util.Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
            Chase chase = chases.computeIfAbsent(mob, k -> new Chase());
            double distance = near == null ? 1000 : mob.distanceTo(near);
            if (near != null && (distance < 5 || distance < 18 && mob.hasLineOfSight(near)) || distance < chase.best - 2) {
                chase.best = distance;
                chase.stuck = 0;
            } else if (++chase.stuck >= (distance > 48 ? 5 : 20)) {
                ServerLevel level = (ServerLevel) mob.level();
                at(level, mob.getX(), mob.getY() + 1, mob.getZ(), "particle minecraft:poof ~ ~ ~ 0.3 0.6 0.3 0 12");
                chases.remove(mob);
                mob.discard();
            }
        }
    }

    // столб света над каждым тайником, видно издалека
    private void beacons() {
        for (ServerLevel level : beaconLevels) {
            for (BlockPos pos : caches.keySet()) {
                if (!level.isLoaded(pos) || !level.getBlockState(pos).is(CACHE.get())) continue;
                for (int i = 0; i < 14; i++) {
                    at(level, pos.getX() + 0.5, pos.getY() + 1.2 + i, pos.getZ() + 0.5,
                            "particle minecraft:end_rod ~ ~ ~ 0.05 0.3 0.05 0 2 force");
                }
                at(level, pos.getX() + 0.5, pos.getY() + 0.7, pos.getZ() + 0.5,
                        "particle minecraft:wax_on ~ ~ ~ 0.5 0.4 0.5 0 12 force");
            }
        }
    }

    // волна: сначала метки на земле, через 1,5 секунды выходят враги
    private void wave(MinecraftServer s, ServerPlayer p) {
        if (inDome(p)) return;
        int minutes = ticks / 1200;
        int free = LIMIT - runMobs(s).size() - pending.size();
        int amount = Math.min(Math.min(3 + 2 * stage + ticks / 3000 * 2 + minutes / 2, 16), free);
        if (amount <= 0) return;

        List<String> types = new ArrayList<>(List.of("husk", "husk", "spider", "zombie", "silverfish",
                "pig", "cow", "chicken", "sheep"));
        types.addAll(List.of("fox", "polar_bear"));
        if (minutes >= 1 || stage >= 2) types.addAll(List.of("mooshroom", "skeleton_horse"));
        if (minutes >= 2 || stage >= 2) types.addAll(List.of("skeleton", "slime", "rabbit", "goat"));
        if (minutes >= 4 || stage >= 2) types.addAll(List.of("stray", "bogged"));
        if (minutes >= 1 || stage >= 2) types.add("pillager");
        if (minutes >= 3 || stage >= 2) types.add("cave_spider");
        if (minutes >= 5 || stage >= 3) { types.add("vindicator"); types.add("witch"); }

        double base = p.getRandom().nextFloat() * Math.PI * 2;
        for (int i = 0; i < amount; i++) {
            // две группы с разных сторон
            double angle = base + (i % 2) * Math.PI + (p.getRandom().nextFloat() - 0.5) * 1.2;
            double distance = 10 + p.getRandom().nextFloat() * 8;
            double x = p.getX() + Math.cos(angle) * distance;
            double z = p.getZ() + Math.sin(angle) * distance;
            boolean elite = p.getRandom().nextFloat() < Math.min(0.05f + 0.01f * minutes, 0.3f);
            int hp = (stage - 1) * 2 + ticks / 3000 * 2 + (elite ? 5 : 0);
            pending.add(new Pending(ticks + 30, p.getUUID(), types.get(p.getRandom().nextInt(types.size())),
                    elite, x, z, hp));
            at(p.level(), x, floorY(p.level(), (int) Math.floor(x), (int) Math.floor(z), p.getBlockY()) + 0.5, z,
                    "particle minecraft:soul_fire_flame ~ ~ ~ 0.3 0.8 0.3 0.02 30");
        }
        run(s, "execute at " + p.getScoreboardName()
                + " run playsound minecraft:block.bell.use master " + p.getScoreboardName() + " ~ ~ ~ 1 0.6");
    }

    private void tick(ServerTickEvent.Post event) {
        MinecraftServer s = event.getServer();
        List<ServerPlayer> players = s.getPlayerList().getPlayers();

        if (choosing) lobby(s, players);
        for (ServerPlayer p : players) {
            if (running && !p.isSpectator()) {
                Hero h = hero(p);
                if (h.role == null && !h.prompted) showClasses(p);
                if (h.role != null && !h.equipped) equip(p);
                if (h.cooldown > 0) h.cooldown--;
                if (p.isAlive()) relicTick(p, h);
            }
            absorb(p);
            if (s.getTickCount() % 20 == 0) {
                applyStats(p);
                sync(p);
            }
            styleTick(s, p);
            survivalTick(p);
            collect(p);
            if (running) companions(p);
            if (running && hero(p).role != Role.CATS) autoFight(p);
            if (s.getTickCount() % 5 == 0) sendState(p);
        }
        meteorTick();
        effectsTick();
        anvilTick();

        if (running && quest != 9 && !players.isEmpty()) {
            invaders(players);
            raiderTick(players);
        }
        buildTick();
        arrowTick();
        lobTick();
        fuseTick();
        if (running && !players.isEmpty()) gunnerTick(players);
        if (running && quest != 9 && !players.isEmpty()) rapperTick(players);
        if (running && !players.isEmpty()) golemTick(players);
        shellTick();
        domeTick(players);
        if (s.getTickCount() % 5 == 0) healthBars(players);

        if (running && victory) {
            victory = false;
            openReturnGate(s);
            quest = 5;
            charging = false;
            keeper = null;
            stage++;
            for (ServerPlayer p : players) grant(p, index(AEGIS.get()));
            say(s, "Визер пепла повержен! Заберите эгиду и вернитесь к первой арене через портал.");
        }
        if (running) questTick(s, players);
        rocketTick();

        if (!running || players.isEmpty()) return;
        ticks++;
        armorTick(players);
        if (quest == 9) return;

        for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
            Pending m = it.next();
            if (m.time() > ticks) continue;
            it.remove();
            ServerPlayer p = s.getPlayerList().getPlayer(m.player());
            if (p == null) continue;
            summon(s, p, m.type(), m.elite() ? ELITE + ": " + AFFIXES[p.getRandom().nextInt(AFFIXES.length)] : null,
                    m.x(), m.z(), m.hp());
        }

        if (ticks % 20 == 0) mobTick(s, players);
        if (ticks % 5 == 0) guardPortals(s);
        if (ticks % 10 == 0) beacons();

        if (--nextChest <= 0) {
            ServerPlayer target = players.get(s.overworld().getRandom().nextInt(players.size()));
            dropNear(target);
            int base = 900 + target.getRandom().nextInt(900);
            nextChest = (int) (base * (1 - 0.08 * Math.min(count(target, COIN.get()), 8)));
        }
        if (!bossAlive && --nextBoss <= 0) {
            ServerPlayer target = players.get(s.overworld().getRandom().nextInt(players.size()));
            spawnBoss(s, target);
            nextBoss = 2400 + target.getRandom().nextInt(2400);
        }

        eventTick(s, players);
        if (ticks % 40 == 0) hunt(players);

        // первая волна через 5 секунд, дальше каждые 15
        if (ticks % 300 == 100) {
            for (ServerPlayer p : players) wave(s, p);
        }
    }

    // подобранный артефакт сразу переходит на персонажа
    private void absorb(ServerPlayer p) {
        boolean changed = false;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            var stack = p.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            int id = index(stack.getItem());
            if (id < 0) continue;
            owned.computeIfAbsent(p.getUUID(), k -> new int[ARTIFACTS.size()])[id] += stack.getCount();
            p.sendSystemMessage(Component.literal("+ ").append(artifactName(stack.getItem())));
            p.getInventory().setItem(i, ItemStack.EMPTY);
            changed = true;
        }
        if (changed) {
            applyStats(p);
            sync(p);
        }
    }

    private void sync(ServerPlayer p) {
        int[] items = owned.getOrDefault(p.getUUID(), new int[ARTIFACTS.size()]);
        PacketDistributor.sendToPlayer(p, new ItemsPayload(Arrays.stream(items).boxed().toList()));
    }

    enum Tier {
        COMMON(0xFFE6E6E6), RARE(0xFF61C6FF), EPIC(0xFFD59AFF),
        LEGENDARY(0xFFFFBD46), CURSED(0xFFFF596E);
        final int color;
        Tier(int color) { this.color = color; }
        Component label() {
            return Component.translatable("gz.tier." + name().toLowerCase(Locale.ROOT)).withColor(color & 0xFFFFFF);
        }
    }

    static Tier tier(Item item) {
        if (item == GLASS.get() || item == CLOCK.get()) return Tier.CURSED;
        if (item == AEGIS.get() || item == SPIT.get() || legendary().contains(item)) return Tier.LEGENDARY;
        if (GEAR.stream().anyMatch(g -> g.get() == item)) return Tier.EPIC;
        return uncommon().contains(item) ? Tier.RARE : Tier.COMMON;
    }

    static Component artifactName(Item item) {
        return Component.translatable(item.getDescriptionId()).withColor(tier(item).color & 0xFFFFFF);
    }

    private float glassPower(ServerPlayer p) {
        return 1f + 0.6f * count(p, GLASS.get());
    }

    private float shotSpeed(ServerPlayer p) {
        return hero(p).moving > 0 ? 1 + 0.35f * count(p, ARCHER_BOOTS.get()) : 1;
    }

    private void relicTick(ServerPlayer p, Hero h) {
        if (h.waveWait > 0) h.waveWait--;
        if (h.sprintTime > 0 && --h.sprintTime == 0) sprintBonus(p, 0);
        if (Math.hypot(p.getX() - h.lastX, p.getZ() - h.lastZ) > 0.055) h.moving = 3;
        else if (h.moving > 0) h.moving--;
        h.lastX = p.getX();
        h.lastZ = p.getZ();
        int waders = count(p, ANGLER_WADERS.get());
        if (waders > 0 && h.moving > 0 && p.tickCount % 10 == 0) {
            double r = (2 + 0.5 * waders) * radius(p);
            for (var e : enemies(p, p.getBoundingBox().inflate(r)))
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 30 + 10 * waders, 1));
            at(p.level(), p.getX(), p.getY(), p.getZ(), "particle minecraft:splash ~ ~ ~ 1 0 1 0 10 force");
        }
        if (h.dashTime > 0) {
            h.dashTime--;
            int legs = count(p, SPEAR_LEGS.get());
            if (legs > 0) for (var e : enemies(p, p.getBoundingBox().inflate(1.3))) {
                if (h.pierced.add(e.getUUID())) hits.add(new Hit(p, e, 8f * legs, 0));
            }
        }
        if (!p.onGround() && !p.isInWater()) {
            double drop = style(p).peak - p.getY();
            if (drop > 1.5 && count(p, MACE_HELM.get()) > 0)
                h.impact = Math.max(h.impact, (float) Math.min(drop, 12));
        }
    }

    private void sprintBonus(ServerPlayer p, int copies) {
        stat(p, Attributes.MOVEMENT_SPEED, "kill_sprint", 0.35 * copies,
                AttributeModifier.Operation.ADD_MULTIPLIED_BASE);
    }

    private void applyStats(ServerPlayer p) {
        comboStats(p);
        var flat = AttributeModifier.Operation.ADD_VALUE;
        stat(p, Attributes.MAX_HEALTH, "guard_health", running && hero(p).role == Role.GUARD ? 8 : 0, flat);
        stat(p, Attributes.ENTITY_INTERACTION_RANGE, "long_grip", running ? reachBonus(p) : 0, flat);
        stat(p, Attributes.ARMOR, "gear_armor", 5 * count(p, GUARD_PLATE.get()), flat);
        stat(p, Attributes.MAX_HEALTH, "gear_health", 4 * count(p, GUARD_HELM.get()), flat);
        sprintBonus(p, hero(p).sprintTime > 0 ? count(p, CHOP_BOOTS.get()) : 0);
        stat(p, Attributes.MOVEMENT_SPEED, "lead_clock", Math.pow(0.8, count(p, CLOCK.get())) - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        var percent = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        stat(p, Attributes.ATTACK_SPEED, "bee", 0.15 * count(p, BEE.get()), percent);

        stat(p, Attributes.JUMP_STRENGTH, "boots", 0.20 * Math.min(count(p, BOOTS.get()), 5), percent);
        stat(p, Attributes.MOVEMENT_SPEED, "sandals", 0.10 * Math.min(count(p, SANDALS.get()), 10), percent);
        stat(p, Attributes.MAX_ABSORPTION, "ward", 4 * count(p, WARD.get()), AttributeModifier.Operation.ADD_VALUE);

        stat(p, Attributes.MAX_HEALTH, "heart", 4 * count(p, HEART.get()), AttributeModifier.Operation.ADD_VALUE);
    }

    // артефакты, которые растут вместе с комбо
    private void comboStats(ServerPlayer p) {
        var percent = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        int combo = Math.min(style(p).combo, 100);
        stat(p, Attributes.ATTACK_SPEED, "metronome", 0.01 * combo * count(p, METRONOME.get()), percent);
        stat(p, Attributes.MOVEMENT_SPEED, "sneakers", Math.min(0.005 * combo * count(p, SNEAKERS.get()), 1.5), percent);
    }

    private static void stat(ServerPlayer p, Holder<Attribute> attribute, String name, double value,
                             AttributeModifier.Operation operation) {
        var instance = p.getAttribute(attribute);
        if (instance == null) return;
        instance.addOrUpdateTransientModifier(
                new AttributeModifier(Identifier.fromNamespaceAndPath("gz", name), value, operation));
    }

    private int count(ServerPlayer p, Item item) {
        int[] items = owned.get(p.getUUID());
        return items == null ? 0 : items[index(item)];
    }

    // уклонение: во время рывка урон не проходит
    private void dodge(LivingIncomingDamageEvent event) {
        // свои артефакты, питомцы и товарищи не ранят игроков и питомцев
        var victim = event.getEntity();
        if (running && credit == null && event.getSource().getEntity() instanceof ServerPlayer owner && hero(owner).role == Role.CATS
                && !(event.getSource().getDirectEntity() instanceof Projectile shot && shot.entityTags().contains("gz_arrow"))) {
            event.setCanceled(true);
            return;
        }
        if (running && (victim instanceof ServerPlayer
                || victim instanceof TamableAnimal && victim.entityTags().contains("gz_pet"))) {
            var by = event.getSource().getEntity();
            if (by instanceof ServerPlayer || by != null && by.entityTags().contains("gz_pet")
                    || event.getSource().is(net.minecraft.world.damagesource.DamageTypes.LIGHTNING_BOLT)) {
                event.setCanceled(true);
                return;
            }
        }
        // школьника могут задеть только игроки и их помощники
        if (event.getEntity().entityTags().contains("gz_rapper")) {
            var source = event.getSource().getEntity();
            if (source != null && !(source instanceof ServerPlayer) && !(source instanceof TamableAnimal)
                    || event.getSource().is(net.minecraft.world.damagesource.DamageTypes.IN_WALL)) {
                event.setCanceled(true);
                return;
            }
        }

        var attacker = event.getSource().getEntity();
        if (event.getEntity() instanceof ServerPlayer guest && attacker != null && inDome(guest)) {
            event.setCanceled(true);
            return;
        }
        if (attacker instanceof ServerPlayer shooter && foe(event.getEntity()) && inDome(shooter)) {
            event.setCanceled(true);
            return;
        }
        // пчёл и дронов убить нельзя, волка можно
        if (event.getEntity().entityTags().contains("gz_pet") && !(event.getEntity() instanceof TamableAnimal)) {
            event.setCanceled(true);
            return;
        }
        if (event.getEntity() instanceof ServerPlayer p && style(p).dodge > 0) {
            event.setCanceled(true);
            return;
        }
        // эгида целиком гасит одну атаку и уходит в перезарядку
        if (event.getEntity() instanceof ServerPlayer p && count(p, AEGIS.get()) > 0
                && aegis.getOrDefault(p.getUUID(), 0) <= 0
                && (attacker != null && attacker != p
                        || event.getSource().is(net.minecraft.tags.DamageTypeTags.IS_EXPLOSION))) {
            event.setCanceled(true);
            aegis.put(p.getUUID(), Math.max(200, 600 - 100 * (count(p, AEGIS.get()) - 1)));
            style(p).dodge = 10;
            at(p.level(), p.getX(), p.getY() + 1, p.getZ(), "particle minecraft:totem_of_undying ~ ~ ~ 0.5 0.8 0.5 0.2 40 force");
            at(p.level(), p.getX(), p.getY(), p.getZ(), "playsound minecraft:item.shield.block player @a ~ ~ ~ 1.5 0.7");
        }
    }

    private void damage(LivingDamageEvent.Post event) {
        if (credit != null && event.getEntity() instanceof EnderDragon) return;
        if (event.getEntity() instanceof ServerPlayer hurt && event.getSource().getEntity() != null) {
            String foe = event.getSource().getEntity().getName().getString();
            if (foe.endsWith("Огненный")) hurt.igniteForSeconds(4);
            if (foe.endsWith("Ледяной")) hurt.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1));
            if (foe.endsWith("Ядовитый")) hurt.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 0));
        }
        if (event.getEntity() instanceof ServerPlayer victim
                && event.getSource().getEntity() instanceof LivingEntity attacker && foe(attacker)) {
            int robe = count(victim, STORM_ROBE.get());
            if (robe > 0 && hero(victim).waveWait == 0) {
                hero(victim).waveWait = 40;
                for (var enemy : enemies(victim, victim.getBoundingBox().inflate(5 * radius(victim)))) {
                    hits.add(new Hit(victim, enemy, 6f * robe, 1));
                    at(victim.level(), enemy.getX(), enemy.getY(), enemy.getZ(),
                            "particle minecraft:electric_spark ~ ~1 ~ 0.3 0.4 0.3 0.1 16 force");
                }
            }
            int thorns = count(victim, THORNS.get());
            if (thorns > 0) hits.add(new Hit(victim, attacker, 4f * thorns * (1 + 0.5f * count(victim, GUARD_PLATE.get())), 1));
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (!(foe(event.getEntity()))) return;

        addCombo(p, 1);
        procs(p, event.getEntity(), 0);

    }

    private void procs(ServerPlayer p, LivingEntity target, int depth) {
        int leech = count(p, LEECH.get());
        if (leech > 0) p.heal(0.5f * leech);

        ServerLevel level = p.level();
        int edges = count(p, BLEED.get());
        if (edges > 0 && target.isAlive() && p.getRandom().nextFloat() < 0.15f * edges * luck(p)) {
            Bleed b = bleeding.computeIfAbsent(target, k -> new Bleed());
            b.player = p;
            b.stacks = Math.min(b.stacks + 1, 10);
            b.time = 80;
        }

        int battery = (hero(p).role == Role.STORM ? 2 : 0) + count(p, BATTERY.get()) + Math.min(1, count(p, STORM_CROWN.get()));
        if (depth < 3 && battery > 0 && p.getRandom().nextFloat() < Math.min(0.1f * battery * luck(p), 0.8f)) {
            int crown = count(p, STORM_CROWN.get());
            var chain = enemies(p, target.getBoundingBox().inflate(5 * radius(p))).stream()
                    .filter(e -> e != target).sorted(java.util.Comparator.comparingDouble(target::distanceToSqr))
                    .limit(3 + Math.min(3, crown)).toList();
            int bounce = 0;
            for (var e : chain) {
                hits.add(new Hit(p, e, 5 + (++bounce) * 2f * crown, depth + 1));
                at(level, e.getX(), e.getY() + 1, e.getZ(), "particle minecraft:electric_spark ~ ~ ~ 0.3 0.6 0.3 0.1 30 force");
            }
        }
    }

    private static final ResourceKey<DamageType> PROC =
            ResourceKey.create(Registries.DAMAGE_TYPE, Identifier.fromNamespaceAndPath("gz", "proc"));

    private boolean wound(ServerPlayer p, LivingEntity target, float damage, int depth) {
        credit = p;
        creditDepth = depth;
        boolean dealt;
        if (target instanceof EnderDragon dragon) {
            dealt = dragon.getParts()[0].hurtServer((ServerLevel) target.level(),
                    target.level().damageSources().playerAttack(p), damage);
        } else dealt = target.hurtServer((ServerLevel) target.level(), target.level().damageSources().source(PROC), damage);
        credit = null;
        creditDepth = 0;
        return dealt;
    }

    private void effectsTick() {
        List<Hit> batch = new ArrayList<>(hits);
        hits.clear();
        for (Hit h : batch) {
            if (!h.target().isAlive() || h.player().isRemoved() || inDome(h.player())) continue;
            float damage = h.damage() * (1 + 0.12f * count(h.player(), FLINT.get()));
            damage *= crit(h.player());
            if (h.depth() == 0) damage *= glassPower(h.player());
            if (wound(h.player(), h.target(), damage, h.depth()) && h.depth() == 0) addCombo(h.player(), 1);
            procs(h.player(), h.target(), h.depth());
        }
        if (ticks % 10 != 0) return;
        for (var it = new ArrayList<>(bleeding.entrySet()).iterator(); it.hasNext(); ) {
            var entry = it.next();
            LivingEntity target = entry.getKey();
            Bleed b = entry.getValue();
            b.time -= 10;
            if (!target.isAlive() || b.time < 0) {
                bleeding.remove(target);
                continue;
            }
            at((ServerLevel) target.level(), target.getX(), target.getY() + 1, target.getZ(),
                    "particle minecraft:damage_indicator ~ ~ ~ 0.2 0.3 0.2 0 " + b.stacks + " force");
            wound(b.player, target, b.stacks, 2);
        }
    }

    private void death(LivingDeathEvent event) {
        if (running && quest == 7 && event.getEntity() == sentinel) {
            quest = 8;
            sentinel = null;
            stage++;
            say(event.getEntity().level().getServer(), "Хранитель пал! Войдите в сияющую арку Энда.");
        }
        if (running && quest == 9 && event.getEntity() instanceof EnderDragon dragon
                && dragon.level().dimension().equals(Level.END) && (finalDragon == null || dragon == finalDragon)) {
            finalDragon = dragon;
            dragonDefeated = true;
        }
        if (event.getEntity() instanceof ServerPlayer p) {
            MinecraftServer s = p.level().getServer();
            if (count(p, CANDLE.get()) > 0) {
                owned.get(p.getUUID())[index(CANDLE.get())]--;
                sync(p);
                event.setCanceled(true);
                p.setHealth(p.getMaxHealth() / 2);
                style(p).dodge = 40;
                say(s, "Вторая свеча спасла " + p.getScoreboardName());
                return;
            }
            boolean someoneAlive = s.getPlayerList().getPlayers().stream()
                    .anyMatch(o -> o != p && o.isAlive() && !o.isSpectator());
            if (running && !someoneAlive) stop(s, "Забег проигран на этапе " + stage);
            return;
        }

        if (event.getEntity() instanceof Mob pig && kind(pig).equals("pig") && pig.entityTags().contains("gz_mob")) {
            fuses.put(pig, 1); // лопнет на следующем тике
        }
        ServerPlayer by = event.getSource().getEntity() instanceof ServerPlayer direct ? direct : credit;
        if (by == null && event.getSource().getEntity() instanceof TamableAnimal pet
                && pet.entityTags().contains("gz_pet") && pet.getOwner() instanceof ServerPlayer owner) by = owner;
        if (foe(event.getEntity()) && by != null) {
            ServerPlayer killer = by;
            addCombo(killer, 2);
            int boots = count(killer, CHOP_BOOTS.get());
            if (running && boots > 0) {
                hero(killer).sprintTime = 60;
                sprintBonus(killer, boots);
            }
            // добивание вплотную лечит
            feed(killer, killer.distanceToSqr(event.getEntity()) < 16);
            if (this.event == 4 && running && ++eventProgress >= eventGoal) win(killer);
            if (this.event == 3 && event.getEntity().getName().getString().equals(RUNNER)) win(killer);
            int powder = count(killer, POWDER.get());
            if (powder > 0) {
                LivingEntity dead = event.getEntity();
                ServerLevel level = killer.level();
                for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(3 * radius(killer)),
                        t -> t != dead && foe(t) && t.isAlive())) {
                    hits.add(new Hit(killer, near, 5f + 3f * powder, creditDepth + 1));
                }
                run(level.getServer(), "execute at " + killer.getScoreboardName() + String.format(Locale.ROOT,
                        " run particle minecraft:explosion %.1f %.1f %.1f 0.5 0.5 0.5 0 4",
                        dead.getX(), dead.getY() + 1, dead.getZ()));
            }
        }
        if (!running || !(foe(event.getEntity()))) return;
        dropXp(event.getEntity());
        if (event.getEntity() == squid) {
            ServerLevel sea = (ServerLevel) squid.level();
            for (ServerPlayer p : sea.players()) {
                if (!p.isSpectator() && p.isAlive() && p.distanceToSqr(squid) <= 64 * 64) {
                    due.merge(p.getUUID(), 1, Integer::sum);
                    offerReward(p);
                }
            }
            clearSquid();
        }
        if (rapper != null && event.getEntity() == rapper && rapper.level() instanceof ServerLevel where) {
            int left = 4 + where.getRandom().nextInt(13);
            say(where.getServer(), "Школьник повержен и рассыпал золото: " + left);
            while (left > 0) {
                int part = Math.min(left, 1 + where.getRandom().nextInt(3));
                ItemEntity gold = new ItemEntity(where, rapper.getX(), rapper.getY() + 0.5, rapper.getZ(),
                        new ItemStack(Items.GOLD_INGOT, part));
                gold.setGlowingTag(true);
                where.addFreshEntity(gold);
                left -= part;
            }
            removeRapper();
        }
        if (event.getEntity() == herder) {
            ServerLevel where = (ServerLevel) herder.level();
            giveBack(where.getServer());
            for (ServerPlayer p : where.getServer().getPlayerList().getPlayers()) grant(p, index(SPIT.get()));
            say(where.getServer(), "Погонщик повержен! Всё украденное вернулось");
            herder = null;
        }
        if (guardAlive && event.getEntity().getName().getString().equals(GUARD)
                && event.getEntity().level() instanceof ServerLevel level) {
            guardAlive = false;
            List<Item> legendary = List.of(CANDLE.get(), POWDER.get(), SEAL.get(), ANCHOR.get(), WARD.get());
            for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
                grant(p, index(legendary.get(level.getRandom().nextInt(legendary.size()))));
                give(p, new ItemStack(PEARL.get()));
                give(p, new ItemStack(HOME.get()));
            }
            say(level.getServer(), GUARD + " повержен! Артефакт, жемчуг и зелье уже у вас");
        }
        if (running && quest == 4 && event.getEntity().getName().getString().equals(FINAL_BOSS)) {
            victory = true;
            return;
        }
        MinecraftServer s = event.getEntity().level().getServer();
        String name = event.getEntity().getName().getString();
        if (bossAlive && name.equals(BOSS)) {
            bossAlive = false;
            stage++;
            say(s, "Босс побеждён! Этап " + stage + ". Выберите награду");
            for (ServerPlayer p : s.getPlayerList().getPlayers()) {
                due.merge(p.getUUID(), 1, Integer::sum);
                offerReward(p);
            }
        }
    }

    private Style style(ServerPlayer p) {
        return styles.computeIfAbsent(p.getUUID(), k -> new Style());
    }

    private void addCombo(ServerPlayer p, int points) {
        Style st = style(p);
        if (!running || st.comboDelay > 0) return;
        st.comboDelay = 10;
        st.combo += points;
        st.timer = comboWindow(p);
        comboStats(p);
        sendState(p);
    }

    private int comboWindow(ServerPlayer p) {
        return 70 + 20 * count(p, GUARD_HELM.get());
    }

    private void sendState(ServerPlayer p) {
        Style st = style(p);
        PacketDistributor.sendToPlayer(p, new StatePayload(List.of(running ? 1 : 0, ticks / 20, stage,
                Math.max(nextChest, 0) / 20, bossAlive ? -1 : Math.max(nextBoss, 0) / 20, st.combo, (st.timer * 70 + comboWindow(p) - 1) / comboWindow(p),
                event, eventTime / 20, eventProgress, eventGoal, eventPos.getX(), eventPos.getZ(),
                grind(p)[0], grind(p)[1], due.getOrDefault(p.getUUID(), 0),
                hero(p).role == null ? -1 : hero(p).role.ordinal(), (hero(p).cooldown + 19) / 20,
                hero(p).level, hero(p).xp, hero(p).need(), hero(p).points,
                quest, charging ? questProgress / 20 : -1, questGoal / 20, questPos.getX(), questPos.getZ(),
                (domeCooldown + 19) / 20,
                count(p, AEGIS.get()) > 0 ? (aegis.getOrDefault(p.getUUID(), 0) + 19) / 20 : -1)));
    }

    // урон растёт от комбо и в прыжке
    private void boost(LivingDamageEvent.Pre event) {
        if (credit != null) return;
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (!(foe(event.getEntity()))) return;
        float multiplier = 1 + Math.min(style(p).combo, 100) * 0.03f + 0.12f * count(p, FLINT.get());
        LivingEntity target = event.getEntity();
        if (target.getHealth() < target.getMaxHealth() * 0.3f) multiplier += 0.25f * count(p, SEAL.get());
        multiplier *= crit(p);
        int frenzy = count(p, FRENZY.get());
        if (frenzy > 0 && p.getRandom().nextFloat()
                < Math.min(0.003f * Math.min(style(p).combo, 100) * frenzy * luck(p), 0.5f)) {
            multiplier *= 4 + frenzy;
            at(p.level(), target.getX(), target.getY() + 1, target.getZ(),
                    "particle minecraft:enchanted_hit ~ ~ ~ 0.5 0.8 0.5 0.4 50 force");
            at(p.level(), target.getX(), target.getY(), target.getZ(),
                    "playsound minecraft:entity.player.attack.crit player @a ~ ~ ~ 1 0.6");
        }
        if (!p.onGround()) multiplier += 0.25f;

        var direct = event.getSource().getDirectEntity();
        Hero h = hero(p);
        if (running && direct == p) {
            if (h.role == Role.AXE && ++h.strikes % 3 == 0) p.heal(2);
            if (h.role == Role.SPEAR && p.distanceTo(target) >= 3) multiplier += 0.45f;
            if (h.role == Role.MACE && !p.onGround()) multiplier += 0.5f;
        }
        if (running && h.role == Role.BOW && direct instanceof Projectile
                && kind(direct).equals("arrow") && p.distanceTo(target) >= 8) multiplier += 0.35f;
        if (p.getMainHandItem().is(Items.MACE) && direct == p) {
            multiplier += 0.05f * totalArtifacts(p);
            double fall = style(p).peak - p.getY();
            if (style(p).move != 2 && !p.onGround() && fall > 1.5) {
                multiplier += 0.15f * (float) Math.min(fall, 80);
                smash(p, fall, target);
                style(p).peak = p.getY();
            }
        }

        if (direct != null && reflected.contains(direct.getUUID())) multiplier *= 4;
        if (direct == p && p.getHealth() < p.getMaxHealth() / 2)
            multiplier += 0.5f * count(p, CHOP_CHEST.get());
        if (p.distanceToSqr(target) >= 9 && p.distanceToSqr(target) <= 36)
            multiplier += 0.4f * count(p, SPEAR_CUIRASS.get());
        if (h.impact > 0) {
            event.setNewDamage(event.getNewDamage() + h.impact * count(p, MACE_HELM.get()));
            h.impact = 0;
        }
        if (running && ((direct == p && classWeapon(h, p.getMainHandItem()))
                || (direct instanceof Projectile && direct.entityTags().contains("gz_class_bow"))))
            multiplier *= 1 + 0.1f * h.level;
        multiplier *= glassPower(p);

        event.setNewDamage(event.getNewDamage() * multiplier);

        int arcs = count(p, ARC.get());
        if (running && direct == p && arcs > 0) {
            double r = (2 + 0.5 * (arcs - 1)) * radius(p);
            for (var other : enemies(p, target.getBoundingBox().inflate(r))) {
                if (other != target && other.distanceToSqr(target) <= r * r && !p.isAlliedTo(other)
                        && p.hasLineOfSight(other))
                    hits.add(new Hit(p, other, event.getNewDamage() * 0.5f, 1));
            }
        }

        // эхо удара: шанс второго удара растёт с комбо
        int echo = count(p, ECHO.get());
        if (echo > 0 && p.getRandom().nextFloat()
                < Math.min(0.006f * Math.min(style(p).combo, 100) * echo * luck(p), 0.8f)) {
            hits.add(new Hit(p, target, event.getNewDamage(), 1));
            at(p.level(), target.getX(), target.getY() + 1, target.getZ(),
                    "particle minecraft:sweep_attack ~ ~ ~ 0.4 0.4 0.4 0 3 force");
        }
    }

    private void shield(LivingDamageEvent.Pre event) {
        if (event.getEntity() instanceof ServerPlayer p) {
            if (running && hero(p).role == Role.GUARD) event.setNewDamage(event.getNewDamage() * 0.85f);
            int count = count(p, SHIELD.get());
            if (count > 0) event.setNewDamage(event.getNewDamage() * (float) Math.pow(0.92, count));
            if (event.getSource().getDirectEntity() instanceof Projectile
                    && event.getSource().getEntity() instanceof LivingEntity shooter && foe(shooter)) {
                int shield = count(p, GUARD_SHIELD.get());
                if (shield > 0) {
                    float reflectedDamage = event.getNewDamage() * (float) (1 - Math.pow(0.5, shield));
                    event.setNewDamage(event.getNewDamage() - reflectedDamage);
                    hits.add(new Hit(p, shooter, reflectedDamage, 1));
                }
            }
            if (p.onGround() && p.isCrouching())
                event.setNewDamage(event.getNewDamage() * (float) Math.pow(0.75, count(p, GUARD_LEGS.get())));
            event.setNewDamage(event.getNewDamage() * (1 + 0.35f * count(p, GLASS.get())));

        }
    }

    private void move(MovePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer p)) return;
        Style st = style(p);
        if (payload.state() >= 1000) {
            grindSlot(p, payload.state() - 1000);
            return;
        }
        if (payload.state() == 43) {
            buildDome(p);
            return;
        }
        if (payload.state() == 42) { // прыжок в воздухе не копит урон от падения
            if (count(p, FEATHER.get()) > 0) p.resetFallDistance();
            return;
        }
        if (payload.state() >= 200) {
            buy(p, payload.state() - 200);
            return;
        }
        if (payload.state() >= 50) {
            upgrade(p, payload.state() - 50);
            return;
        }
        if (payload.state() == 41) {
            if ((choosing || running) && hero(p).role == null) showClasses(p);
            else offerUpgrades(p);
            return;
        }
        if (payload.state() == 40) { ability(p); return; }
        if (payload.state() >= 30) { chooseRole(p, payload.state() - 30); return; }
        if (payload.state() == 20) {
            grindCarried(p);
            return;
        }
        if (payload.state() >= 10) {
            pick(p, payload.state() - 10);
            return;
        }
        if (payload.state() == 3) {
            if (st.dodgeCooldown == 0) {
                st.dodge = 10;
                st.dodgeCooldown = 20;
                if (running) {
                    hero(p).dashTime = 10;
                    hero(p).pierced.clear();
                }
            }
            return;
        }
        if (st.move == 2 && payload.state() != 2) {
            if (p.onGround() && !p.isInWater()) land(p);
            else if (payload.state() == 0 && !p.isInWater() && !p.isPassenger()
                    && p.isAlive() && !p.getAbilities().flying && p.getDeltaMovement().y <= 0) {
                // The client's landing notification can arrive before the position update.
                st.landingGrace = 4;
                return;
            }
        }
        if (payload.state() == 2 && st.move != 2) {
            st.divePeak = Math.max(p.getY(), st.peak);
            st.landingGrace = 0;
            p.resetFallDistance();
        }
        st.move = Math.max(0, Math.min(payload.state(), 2));
        st.slideTicks = 0;
        p.setForcedPose(st.move == 1 ? Pose.SWIMMING : null);
        stat(p, Attributes.STEP_HEIGHT, "slide", st.move == 1 ? 0.65 : 0, AttributeModifier.Operation.ADD_VALUE);
    }

    private void styleTick(MinecraftServer s, ServerPlayer p) {
        Style st = style(p);
        if (st.comboDelay > 0) st.comboDelay--;
        if (st.timer > 0 && --st.timer == 0) {
            st.combo = 0;
            comboStats(p);
        }
        if (st.dodge > 0) {
            st.dodge--;
            reflect(p);
        }
        if (safeFall.getOrDefault(p.getUUID(), 0) > 0) {
            safeFall.merge(p.getUUID(), -1, Integer::sum);
            p.resetFallDistance();
        }

        aegis.computeIfPresent(p.getUUID(), (k, v) -> v > 0 ? v - 1 : 0);

        if (st.dodgeCooldown > 0) st.dodgeCooldown--;

        if (st.move == 1) {
            // тараны: раз в полсекунды бьют тех, в кого врезался
            int horns = count(p, HORNS.get());
            if (st.slideTicks++ % 10 == 0) {
                List<LivingEntity> front = horns > 0
                        ? enemies(p, p.getBoundingBox().inflate(2 * radius(p))) : List.of();
                for (LivingEntity e : front) {
                    double dx = e.getX() - p.getX(), dz = e.getZ() - p.getZ();
                    double length = Math.max(Math.hypot(dx, dz), 0.3);
                    e.push(dx / length * (1 + 0.4 * horns), 0.7, dz / length * (1 + 0.4 * horns));
                    hits.add(new Hit(p, e, 3f * horns, 1));
                }
                if (!front.isEmpty()) {
                    run(s, "execute at " + p.getScoreboardName()
                            + " run playsound minecraft:entity.goat.screaming.ambient player @a ~ ~ ~ 1.5 1");
                }
            }
        } else if (st.move == 2) {
            st.divePeak = Math.max(st.divePeak, p.getY());
            if (p.isInWater() || !p.isAlive() || p.isPassenger() || p.getAbilities().flying) st.move = 0;
            else {
                p.resetFallDistance();
                if (p.onGround()) land(p);
                else if (st.landingGrace > 0 && --st.landingGrace == 0) st.move = 0;
            }
        }
        int boots = count(p, MACE_BOOTS.get());
        if (running && boots > 0 && p.onGround() && st.peak - p.getY() >= 2) {
            for (var e : enemies(p, p.getBoundingBox().inflate(3 * radius(p)))) {
                e.push(0, 0.55 + 0.15 * boots, 0);
                e.needsSync = true;
            }
        }
        st.peak = p.onGround() || p.isInWater() || p.getAbilities().flying ? p.getY() : Math.max(st.peak, p.getY());
    }

    private void land(ServerPlayer p) {
        Style st = style(p);
        double height = Math.clamp(st.divePeak - p.getY(), 0.0, 80.0);
        p.resetFallDistance();
        if (p.getMainHandItem().is(Items.MACE)) {
            smash(p, height, null);
        } else {
            int anchors = count(p, ANCHOR.get());
            hitAround(p, (3.5 + anchors + height * 0.06) * radius(p), 6f + 4f * anchors + (float) height * 0.5f);
        }
        at(p.level(), p.getX(), p.getY() + 0.2, p.getZ(), "particle minecraft:explosion ~ ~ ~ 1.5 0 1.5 0 12 force");
        st.move = 0;
        st.peak = p.getY();
    }

    private int totalArtifacts(ServerPlayer p) {
        return Arrays.stream(owned.getOrDefault(p.getUUID(), new int[0])).sum();
    }

    // ударная волна булавы: чем выше падение и больше артефактов, тем сильнее
    private void smash(ServerPlayer p, double fall, LivingEntity skip) {
        ServerLevel level = p.level();
        int anchors = count(p, ANCHOR.get());
        double height = Math.max(0, Math.min(fall, 80));
        float damage = (float) (8 + 4 * stage + 2.5 * height)
                * (1 + 0.05f * totalArtifacts(p) + 0.25f * anchors);
        double r = (3.5 + anchors + height * 0.15) * radius(p);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(r),
                t -> t != skip && foe(t) && t.isAlive())) {
            hits.add(new Hit(p, e, damage, 0));
            e.push(0, 0.5 + height * 0.03, 0);
        }
        for (int i = 0; i < 24; i++) {
            double angle = i * Math.PI / 12;
            at(level, p.getX() + Math.cos(angle) * r, p.getY() + 0.2, p.getZ() + Math.sin(angle) * r,
                    "particle minecraft:cloud ~ ~ ~ 0.1 0.1 0.1 0.02 3 force");
        }
        at(level, p.getX(), p.getY(), p.getZ(), "playsound minecraft:item.mace.smash_ground_heavy player @a ~ ~ ~ 1.5 1");
    }

    private void hitAround(ServerPlayer p, double radius, float damage) {
        ServerLevel level = p.level();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                t -> foe(t) && t.isAlive())) {
            hits.add(new Hit(p, e, damage, 0));
            e.push(0, 0.45, 0);
        }
    }

    private void dropNear(ServerPlayer p) {
        double angle = p.getRandom().nextFloat() * Math.PI * 2;
        double distance = 6 + p.getRandom().nextFloat() * 10;
        drop(p.level(), (int) Math.floor(p.getX() + Math.cos(angle) * distance),
                (int) Math.floor(p.getZ() + Math.sin(angle) * distance));
        say(p.level().getServer(), "С неба падает тайник!");
    }

    private void drop(ServerLevel level, int x, int z) {
        int nearY = level.players().isEmpty() ? 64 : level.players().get(0).getBlockY();
        int y = floorY(level, x, z, nearY);
        Meteor m = new Meteor(level, new BlockPos(x, y, z));
        meteors.add(m);
        at(level, x + 0.0, y + m.height, z + 0.0, "summon minecraft:block_display ~ ~ ~ {Tags:[\"" + m.tag
                + "\"],teleport_duration:1,block_state:{Name:\"gz:meteor_cache\"}}");
    }

    private void at(ServerLevel level, double x, double y, double z, String command) {
        run(level.getServer(), String.format(Locale.ROOT, "execute in %s positioned %.2f %.2f %.2f run ",
                level.dimension().identifier(), x, y, z) + command);
    }

    private static final EquipmentSlot[] DROP_SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.LEGS, EquipmentSlot.FEET};
    private static final Item[][] ARMOR_LOOT = {
        {Items.LEATHER_HELMET, Items.COPPER_HELMET, Items.CHAINMAIL_HELMET, Items.GOLDEN_HELMET,
                Items.IRON_HELMET, Items.DIAMOND_HELMET, Items.NETHERITE_HELMET, Items.TURTLE_HELMET},
        {Items.LEATHER_LEGGINGS, Items.COPPER_LEGGINGS, Items.CHAINMAIL_LEGGINGS, Items.GOLDEN_LEGGINGS,
                Items.IRON_LEGGINGS, Items.DIAMOND_LEGGINGS, Items.NETHERITE_LEGGINGS},
        {Items.LEATHER_BOOTS, Items.COPPER_BOOTS, Items.CHAINMAIL_BOOTS, Items.GOLDEN_BOOTS,
                Items.IRON_BOOTS, Items.DIAMOND_BOOTS, Items.NETHERITE_BOOTS}
    };

    private static final class ArmorRain {
        final ServerLevel level;
        final LivingEntity stand;
        final Vec3 center;
        final Map<UUID, Integer> progress = new HashMap<>();
        final java.util.Set<UUID> received = new java.util.HashSet<>();
        int life = 1800;
        double height;

        ArmorRain(ServerLevel level, LivingEntity stand, Vec3 center, double height) {
            this.level = level;
            this.stand = stand;
            this.center = center;
            this.height = height;
        }
    }

    private ArmorRain rain;
    private int armorDelay = 1200;

    private void clearArmorRain() {
        if (rain != null) rain.stand.discard();
        rain = null;
        armorDelay = 1200;
    }

    private void dropArmor(ServerPlayer player) {
        ServerLevel level = player.level();
        var random = level.getRandom();
        for (int attempt = 0; attempt < 12; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            int x = player.getBlockX() + (int) (Math.cos(angle) * 11);
            int z = player.getBlockZ() + (int) (Math.sin(angle) * 11);
            int y = floorY(level, x, z, player.getBlockY());
            BlockPos floor = new BlockPos(x, y - 1, z);
            if (Math.abs(y - player.getY()) > 16 || !level.getBlockState(floor).isSolid()
                    || !level.getBlockState(floor.above()).isAir() || !level.getBlockState(floor.above(2)).isAir()) continue;
            Vec3 center = new Vec3(x + 0.5, y, z + 0.5);
            int height = 0;
            while (height < 38 && level.getBlockState(floor.above(height + 3)).isAir()) height++;
            if (height < 3) continue;
            Entity entity = display(level, "armor_stand", center.add(0, height, 0));
            if (!(entity instanceof LivingEntity stand)) return;
            run(level.getServer(), "data merge entity " + stand.getStringUUID()
                    + " {Marker:1b,Invulnerable:1b,NoGravity:1b,DisabledSlots:4144959}");
            stand.setNoGravity(true);
            stand.setCustomNameVisible(true);
            stand.setCustomName(Component.literal("Снаряжение ↓").withColor(0xFFCE55));
            for (int i = 0; i < DROP_SLOTS.length; i++) {
                Item[] pool = ARMOR_LOOT[i];
                ItemStack piece = new ItemStack(pool[random.nextInt(pool.length)]);
                if (random.nextBoolean()) {
                    var choices = List.of(net.minecraft.world.item.enchantment.Enchantments.PROTECTION,
                            net.minecraft.world.item.enchantment.Enchantments.UNBREAKING,
                            net.minecraft.world.item.enchantment.Enchantments.FIRE_PROTECTION,
                            net.minecraft.world.item.enchantment.Enchantments.PROJECTILE_PROTECTION,
                            net.minecraft.world.item.enchantment.Enchantments.THORNS);
                    var enchantment = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                            .getOrThrow(choices.get(random.nextInt(choices.size())));
                    piece.enchant(enchantment, 1 + random.nextInt(enchantment.value().getMaxLevel()));
                }
                stand.setItemSlot(DROP_SLOTS[i], piece);
            }
            rain = new ArmorRain(level, stand, center, height);
            stand.setGlowingTag(true);
            return;
        }
    }

    private void armorTick(List<ServerPlayer> players) {
        if (quest == 9) {
            if (rain != null) clearArmorRain();
            return;
        }
        if (rain == null) {
            if (--armorDelay > 0) return;
            var active = players.stream().filter(p -> p.isAlive() && !p.isSpectator()).toList();
            if (active.isEmpty()) return;
            var random = active.get(0).getRandom();
            dropArmor(active.get(random.nextInt(active.size())));
            armorDelay = rain == null ? 200 : 1800 + random.nextInt(1201);
            return;
        }
        ArmorRain a = rain;
        if (a.stand.isRemoved() || --a.life <= 0) {
            a.stand.discard();
            rain = null;
            return;
        }
        Vec3 c = a.center;
        if (a.height > 0) {
            a.height = Math.max(0, a.height - 0.65);
            a.stand.teleportTo(c.x, c.y + a.height, c.z);
            at(a.level, c.x, c.y + a.height + 1, c.z, "particle minecraft:end_rod ~ ~ ~ 0.3 0.5 0.3 0.02 5 force");
            if (a.height == 0) a.stand.setCustomName(Component.literal("Броня • 10 с в кругу").withColor(0xFFCE55));
            return;
        }
        if (ticks % 6 == 0) for (int i = 0; i < 36; i++) {
            double angle = Math.PI * i / 18;
            at(a.level, c.x + 4 * Math.cos(angle), c.y + 0.2, c.z + 4 * Math.sin(angle),
                    "particle minecraft:happy_villager ~ ~ ~ 0 0 0 0 1 force");
        }
        var inside = new java.util.HashSet<UUID>();
        for (ServerPlayer p : players) {
            UUID id = p.getUUID();
            if (p.level() != a.level || !p.isAlive() || p.isSpectator() || a.received.contains(id)
                    || Math.abs(p.getY() - c.y) > 2 || Math.hypot(p.getX() - c.x, p.getZ() - c.z) > 4) continue;
            inside.add(id);
            int progress = a.progress.merge(id, 1, Integer::sum);
            if (progress >= 200) {
                a.received.add(id);
                for (var slot : DROP_SLOTS) give(p, a.stand.getItemBySlot(slot).copy());
                p.sendSystemMessage(Component.literal("Получены шлем, поножи и ботинки!").withColor(0xFFCE55));
            } else if (progress % 10 == 1) {
                p.sendSystemMessage(Component.literal("Стойка • осталось " + ((219 - progress) / 20) + " с"), true);
            }
        }
        a.progress.keySet().retainAll(inside);
        if (!a.received.isEmpty() && players.stream().filter(p -> !p.isSpectator()).allMatch(p -> a.received.contains(p.getUUID()))) {
            a.stand.discard();
            rain = null;
        }
    }

    private void meteorTick() {
        for (Iterator<Meteor> it = meteors.iterator(); it.hasNext(); ) {
            Meteor m = it.next();
            m.height -= 1.1;
            BlockPos t = m.target;
            if (m.height > 0) {
                at(m.level, t.getX(), t.getY() + m.height, t.getZ(), "tp @e[tag=" + m.tag + ",limit=1] ~ ~ ~");
                at(m.level, t.getX() + 0.5, t.getY() + m.height + 1, t.getZ() + 0.5,
                        "particle minecraft:flame ~ ~ ~ 0.3 0.5 0.3 0.02 25 force");
                continue;
            }
            it.remove();
            run(m.level.getServer(), "kill @e[tag=" + m.tag + "]");
            impact(m.level, t);
        }
    }

    private void impact(ServerLevel level, BlockPos t) {
        at(level, t.getX() + 0.5, t.getY() + 0.5, t.getZ() + 0.5,
                "particle minecraft:explosion ~ ~ ~ 2 0.3 2 0 20 force");
        at(level, t.getX() + 0.5, t.getY(), t.getZ() + 0.5,
                "playsound minecraft:entity.generic.explode master @a ~ ~ ~ 2 0.8");
        AABB area = new AABB(t).inflate(7);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, area,
                x -> foe(x) && x.isAlive())) {
            double dx = e.getX() - (t.getX() + 0.5);
            double dz = e.getZ() - (t.getZ() + 0.5);
            double length = Math.max(Math.hypot(dx, dz), 0.5);
            e.hurtServer(level, level.damageSources().generic(), 8);
            e.push(dx / length * 1.6, 0.8, dz / length * 1.6);
        }
        level.setBlockAndUpdate(t, CACHE.get().defaultBlockState());
            int[] cards = roll(level);
            if (level.getRandom().nextFloat() < 0.18f)
                cards[level.getRandom().nextInt(3)] = index(level.getRandom().nextBoolean() ? GLASS.get() : CLOCK.get());
            caches.put(t, cards);
        beaconLevels.add(level);
    }

    private static List<Item> common() {
        return List.of(LENS.get(), CLOVER.get(), BLEED.get(), FANG.get(), MAGNET.get(), SHIELD.get(), BEE.get(), BOOTS.get(), FLINT.get(), HEART.get(), SANDALS.get(), COIN.get());
    }

    private static List<Item> uncommon() {
        return List.of(REACH.get(), WHISTLE.get(), AUTO_BOW.get(), FEATHER.get(), HIVE.get(), DRONE.get(), HORNS.get(), AURA.get(), SIGIL.get(), FLYWHEEL.get(), ROCKETS.get(), BATTERY.get(), LEECH.get(), THORNS.get(), HEEL.get(), SCARF.get(), METRONOME.get(), SNEAKERS.get(), ECHO.get(), FRENZY.get());
    }

    private static List<Item> legendary() {
        return List.of(ARC.get(), ANVIL.get(), WOLF.get(), WARD.get(), CANDLE.get(), POWDER.get(), SEAL.get(), ANCHOR.get());
    }

    // три разных артефакта: чаще обычные, реже редкие и легендарные
    private int[] roll(ServerLevel level) {
        List<Item> common = common(), uncommon = uncommon(), legendary = legendary();
        List<Integer> chosen = new ArrayList<>();
        while (chosen.size() < 3) {
            float r = level.getRandom().nextFloat();
            List<Item> pool = r < 0.6f ? common : r < 0.9f ? uncommon : legendary;
            int id = index(pool.get(level.getRandom().nextInt(pool.size())));
            if (!chosen.contains(id)) chosen.add(id);
        }
        return new int[]{chosen.get(0), chosen.get(1), chosen.get(2)};
    }

    private void openCache(PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (this.event == 1 && event.getPos().equals(eventPos)) {
            event.setCanceled(true);
            if (p.getHealth() <= 7) {
                p.sendSystemMessage(Component.literal("Слишком мало здоровья"));
                return;
            }
            p.setHealth(p.getHealth() - 6);
            endEvent();
            due.merge(p.getUUID(), 1, Integer::sum);
            offerReward(p);
            return;
        }
        if (running && !charging && (quest == 1 || quest == 3)) {
            boolean portal = quest == 1 && p.level() == p.level().getServer().overworld()
                    && event.getPos().closerThan(questPos, 6)
                    && p.level().getBlockState(event.getPos()).is(Blocks.OBSIDIAN);
            if (portal || quest == 3 && event.getPos().equals(questPos)) {
                event.setCanceled(true);
                charging = true;
                say(p.level().getServer(), "Зарядка началась! Держитесь в круге");
                if (portal) {
                    guardAlive = true;
                    spawnKeeper(p.level());
                    say(p.level().getServer(), "Пробудился " + GUARD + "!");
                }
                return;
            }
        }
        int[] offer = caches.get(event.getPos());
        if (offer == null || !p.level().getBlockState(event.getPos()).is(CACHE.get())) return;
        event.setCanceled(true);
        opened.put(p.getUUID(), event.getPos().immutable());
        PacketDistributor.sendToPlayer(p, new ChoicePayload(List.of(offer[0], offer[1], offer[2])));
    }

    private void pick(ServerPlayer p, int choice) {
        if (choice < 0 || choice > 2) return;
        BlockPos pos = opened.remove(p.getUUID());
        if (pos == null) { // награда без тайника: гриндер или алтарь
            int[] offer = offers.remove(p.getUUID());
            if (offer == null) return;
            due.merge(p.getUUID(), -1, Integer::sum);
            grant(p, offer[choice]);
            if (due.getOrDefault(p.getUUID(), 0) > 0) offerReward(p);
            return;
        }
        if (!p.blockPosition().closerThan(pos, 8)) return;
        int[] offer = caches.remove(pos);
        if (offer == null) return; // тайник уже забрал друг
        int hats = count(p, ANGLER_HAT.get());
        grant(p, offer[choice]);
        if (hats > 0 && p.getRandom().nextFloat() < 1 - Math.pow(0.8, hats)) {
            due.merge(p.getUUID(), 1, Integer::sum);
            p.sendSystemMessage(Component.literal("Панама рыбака — дополнительный выбор!"));
            offerReward(p);
        }
        p.level().removeBlock(pos, false);
        at(p.level(), pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                "particle minecraft:totem_of_undying ~ ~ ~ 0.3 0.3 0.3 0.4 40");
    }

    private void grant(ServerPlayer p, int id) {
        owned.computeIfAbsent(p.getUUID(), k -> new int[ARTIFACTS.size()])[id]++;
        applyStats(p);
        sync(p);
        p.sendSystemMessage(Component.literal("+ ").append(artifactName(ARTIFACTS.get(id).get())));
    }

    private void offerReward(ServerPlayer p) {
        opened.remove(p.getUUID());
        int[] offer = offers.computeIfAbsent(p.getUUID(), k -> roll(p.level()));
        PacketDistributor.sendToPlayer(p, new ChoicePayload(List.of(offer[0], offer[1], offer[2])));
    }

    private int[] grind(ServerPlayer p) {
        return grinder.computeIfAbsent(p.getUUID(), k -> new int[]{0, 30});
    }

    // цена предмета для гриндера; 0 - не принимается
    static int value(ItemStack stack) {
        if (stack.isEmpty() || stack.getHoverName().getString().endsWith(MARK)) return 0;
        var key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        if (key.getNamespace().equals("gz")) return 0;
        String id = key.getPath();
        int count = stack.getCount();
        if (id.matches("dirt|grass_block|cobblestone|cobbled_deepslate|stone|deepslate|gravel|sand|netherrack|andesite|diorite|granite|tuff|end_stone|.*_seeds|.*_sapling|stick")) {
            return Math.max(1, count / 4); // мусор
        }
        int one = switch (id) {
            case "rotten_flesh", "bone", "string", "feather", "coal", "charcoal", "flint" -> 2;
            case "arrow", "spider_eye", "leather", "copper_ingot", "raw_copper", "redstone", "glowstone_dust" -> 3;
            case "gunpowder", "slime_ball", "lapis_lazuli", "quartz" -> 5;
            case "iron_ingot", "raw_iron", "ender_pearl" -> 10;
            case "gold_ingot", "raw_gold", "blaze_rod" -> 14;
            case "emerald" -> 20;
            case "ghast_tear", "golden_apple", "golden_carrot" -> 30;
            case "diamond" -> 45;
            case "saddle", "trident", "shulker_shell" -> 60;
            case "iron_block" -> 90;
            case "gold_block" -> 126;
            case "enchanted_golden_apple", "totem_of_undying" -> 120;
            case "netherite_scrap" -> 80;
            case "netherite_ingot" -> 180;
            case "diamond_block" -> 405;
            case "nether_star", "elytra" -> 300;
            default -> 0;
        };
        if (one == 0 && id.matches(".*_(sword|pickaxe|axe|shovel|hoe|helmet|chestplate|leggings|boots|spear)")) {
            one = id.startsWith("netherite") ? 220 : id.startsWith("diamond") ? 100 : id.startsWith("iron") ? 24
                    : id.startsWith("golden") || id.startsWith("chainmail") || id.startsWith("copper") ? 16 : 6;
        }
        if (one == 0) {
            one = switch (stack.getRarity()) {
                case UNCOMMON -> 12;
                case RARE -> 40;
                case EPIC -> 120;
                default -> 2;
            };
        }
        return one * count * (stack.isEnchanted() ? 3 : 1);
    }

    // предмет на курсоре в инвентаре превращается в очки
    private void grindCarried(ServerPlayer p) {
        if (feed(p, p.containerMenu.getCarried())) p.containerMenu.setCarried(ItemStack.EMPTY);
        p.containerMenu.broadcastChanges();
        sendState(p);
        if (due.getOrDefault(p.getUUID(), 0) > 0) offerReward(p);
    }

    // клавиша R над предметом в своём инвентаре
    private void grindSlot(ServerPlayer p, int index) {
        var menu = p.inventoryMenu;
        // слот 0 - результат крафта, его перемалывать нельзя
        if (p.containerMenu != menu || index <= 0 || index >= menu.slots.size()) return;
        var slot = menu.getSlot(index);
        if (feed(p, slot.getItem())) slot.set(ItemStack.EMPTY);
        menu.broadcastChanges();
        sendState(p);
        if (due.getOrDefault(p.getUUID(), 0) > 0) offerReward(p);
    }

    private boolean feed(ServerPlayer p, ItemStack stack) {
        int value = value(stack);
        if (value <= 0) return false;
        int[] points = grind(p);
        points[0] += value;
        while (points[0] >= points[1]) {
            points[0] -= points[1];
            points[1] += 30;
            due.merge(p.getUUID(), 1, Integer::sum);
        }
        at(p.level(), p.getX(), p.getY(), p.getZ(), "playsound minecraft:block.grindstone.use player @a ~ ~ ~ 0.6 1.4");
        return true;
    }

    // голод, магнит и ракеты
    private void survivalTick(ServerPlayer p) {
        if (running) p.getFoodData().setFoodLevel(20);

        int magnets = count(p, MAGNET.get());
        if (magnets > 0 && p.tickCount % 2 == 0) {
            for (ItemEntity item : p.level().getEntitiesOfClass(ItemEntity.class,
                    p.getBoundingBox().inflate((3 + 2 * magnets) * radius(p)), e -> e.isAlive() && !e.hasPickUpDelay())) {
                item.setDeltaMovement(p.position().subtract(item.position()).normalize().scale(0.45));
                item.needsSync = true;
            }
        }

        int pods = count(p, ROCKETS.get());
        if (pods > 0) {
            int delay = Math.max(20, (int) (Math.max(30, 120 - 15 * pods) * haste(p)));
            if (p.tickCount % delay == 0) {
                List<LivingEntity> targets = p.level().getEntitiesOfClass(LivingEntity.class,
                        p.getBoundingBox().inflate(24), e -> foe(e) && e.isAlive());
                if (!targets.isEmpty()) {
                    rockets.add(new Rocket(p, targets.get(p.getRandom().nextInt(targets.size())), 8 + 4 * pods));
                    at(p.level(), p.getX(), p.getY(), p.getZ(),
                            "playsound minecraft:entity.firework_rocket.launch player @a ~ ~ ~ 1 1");
                }
            }
        }
    }

    private void rocketTick() {
        for (Iterator<Rocket> it = rockets.iterator(); it.hasNext(); ) {
            Rocket r = it.next();
            double dx = r.target.getX() - r.x;
            double dy = r.target.getY() + 1 - r.y;
            double dz = r.target.getZ() - r.z;
            double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (length > 1.3 && ++r.age < 60 && r.target.isAlive()) {
                r.x += dx / length * 1.1;
                r.y += dy / length * 1.1 + (r.age < 6 ? 0.5 : 0);
                r.z += dz / length * 1.1;
                at(r.level, r.x, r.y, r.z, r.spit ? "particle minecraft:spit ~ ~ ~ 0.05 0.05 0.05 0 6 force" : r.gem
                        ? "particle minecraft:happy_villager ~ ~ ~ 0.05 0.05 0.05 0 5 force"
                        : "particle minecraft:firework ~ ~ ~ 0.05 0.05 0.05 0.01 4 force");
                continue;
            }
            it.remove();
            at(r.level, r.x, r.y, r.z, "particle minecraft:firework ~ ~ ~ 0.2 0.2 0.2 0.25 60 force");
            at(r.level, r.x, r.y, r.z, "playsound minecraft:entity.firework_rocket.blast player @a ~ ~ ~ 1.5 1");
            for (LivingEntity e : r.level.getEntitiesOfClass(LivingEntity.class,
                    new AABB(r.x, r.y, r.z, r.x, r.y, r.z).inflate(2.5 * radius(r.owner)),
                    e -> foe(e) && e.isAlive())) {
                if (r.spit) e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 0));
                float amount = r.gem ? r.damage * (1 + Math.min(style(r.owner).combo, 100) * 0.02f) : r.damage;
                hits.add(new Hit(r.owner, e, amount, 0));
            }
        }
    }

    // здоровье восстанавливается только за убийства
    private void feed(ServerPlayer p, boolean close) {
        float heal = 1 + (close ? 1 : 0) + count(p, FANG.get());
        float over = heal - (p.getMaxHealth() - p.getHealth());
        p.heal(heal);
        int wards = count(p, WARD.get());
        if (wards > 0 && over > 0) p.setAbsorptionAmount(Math.min(p.getAbsorptionAmount() + over, 4 * wards));
    }

    private void startEvent(ServerPlayer p) {
        MinecraftServer s = p.level().getServer();
        event = 1 + p.getRandom().nextInt(4);
        eventLevel = p.level();
        eventProgress = 0;
        double angle = p.getRandom().nextFloat() * Math.PI * 2;
        int x = (int) Math.floor(p.getX() + Math.cos(angle) * 22);
        int z = (int) Math.floor(p.getZ() + Math.sin(angle) * 22);
        eventPos = new BlockPos(x, floorY(eventLevel, x, z, p.getBlockY()), z);
        if (event == 1) {
            eventTime = 1800;
            eventGoal = 1;
            eventLevel.setBlockAndUpdate(eventPos, SHRINE.get().defaultBlockState());
            say(s, "Появился алтарь крови: отдай часть здоровья за артефакт");
        } else if (event == 2) {
            eventTime = 1200;
            eventGoal = 200;
            say(s, "Удержи круг 10 секунд!");
        } else if (event == 3) {
            eventTime = 700;
            eventGoal = 1;
            spawn(s, p, "spider", RUNNER, 12, 0, 8 * stage);
            run(s, "effect give @e[type=minecraft:spider,name=\"" + RUNNER + "\"] minecraft:speed infinite 1 true");
            say(s, "Золотой беглец! Убей его, пока он не ушёл");
        } else {
            eventTime = 800;
            eventGoal = 12;
            say(s, "Охота: убей 12 врагов");
        }
    }

    private void eventTick(MinecraftServer s, List<ServerPlayer> players) {
        if (event == 0) {
            if (--nextEvent <= 0) startEvent(players.get(s.overworld().getRandom().nextInt(players.size())));
            return;
        }
        if (event == 2) {
            boolean inside = players.stream().anyMatch(p -> p.level() == eventLevel && p.isAlive()
                    && p.blockPosition().closerThan(eventPos, 5));
            if (inside) eventProgress++;
            if (ticks % 5 == 0) {
                for (int i = 0; i < 24; i++) {
                    double a = i * Math.PI / 12;
                    at(eventLevel, eventPos.getX() + 0.5 + Math.cos(a) * 4.5, eventPos.getY() + 0.3,
                            eventPos.getZ() + 0.5 + Math.sin(a) * 4.5,
                            "particle minecraft:happy_villager ~ ~ ~ 0 0.2 0 0 2 force");
                }
            }
            if (eventProgress >= eventGoal) {
                drop(eventLevel, eventPos.getX(), eventPos.getZ());
                say(s, "Круг удержан! Летит тайник");
                endEvent();
                return;
            }
        }
        if (--eventTime <= 0) {
            say(s, "Событие упущено");
            endEvent();
        }
    }

    private void win(ServerPlayer p) {
        say(p.level().getServer(), "Событие выполнено! Летит тайник");
        endEvent();
        dropNear(p);
    }

    private void endEvent() {
        if (event == 1 && eventLevel.getBlockState(eventPos).is(SHRINE.get())) eventLevel.removeBlock(eventPos, false);
        if (event == 3) run(eventLevel.getServer(), "kill @e[type=minecraft:spider,name=\"" + RUNNER + "\"]");
        event = 0;
        eventTime = 0;
        nextEvent = 1500 + (eventLevel == null ? 0 : eventLevel.getRandom().nextInt(900));
    }

    private void clearCaches(MinecraftServer s) {
        for (ServerLevel level : s.getAllLevels()) {
            for (BlockPos pos : caches.keySet()) {
                if (level.getBlockState(pos).is(CACHE.get())) level.removeBlock(pos, false);
            }
        }
        for (Meteor m : meteors) run(s, "kill @e[tag=" + m.tag + "]");
        caches.clear();
        beaconLevels.clear();
        meteors.clear();
        opened.clear();
    }
}
