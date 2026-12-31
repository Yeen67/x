package com.example.gz;

import net.minecraft.commands.Commands;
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

    static final DeferredItem<Item> SOLES = ITEMS.registerSimpleItem("grease_soles");
    static final DeferredItem<Item> HEEL = ITEMS.registerSimpleItem("rocket_heel");
    static final DeferredItem<Item> RAM = ITEMS.registerSimpleItem("ram_pads");
    static final DeferredItem<Item> ANCHOR = ITEMS.registerSimpleItem("meteor_anchor");
    static final DeferredItem<Item> SCARF = ITEMS.registerSimpleItem("comet_scarf");

    static final DeferredItem<Item> FLINT = ITEMS.registerSimpleItem("sharp_flint");
    static final DeferredItem<Item> EYE = ITEMS.registerSimpleItem("hawk_eye");
    static final DeferredItem<Item> POWDER = ITEMS.registerSimpleItem("blast_powder");
    static final DeferredItem<Item> THORNS = ITEMS.registerSimpleItem("thorn_vine");
    static final DeferredItem<Item> HEART = ITEMS.registerSimpleItem("iron_heart");
    static final DeferredItem<Item> SANDALS = ITEMS.registerSimpleItem("swift_sandals");
    static final DeferredItem<Item> COIN = ITEMS.registerSimpleItem("lucky_coin");
    static final DeferredItem<Item> SEAL = ITEMS.registerSimpleItem("hunter_seal");

    static final List<DeferredItem<Item>> ARTIFACTS = List.of(BEE, BATTERY, LEECH, BOOTS, CANDLE,
            SOLES, HEEL, RAM, ANCHOR, SCARF, FLINT, EYE, POWDER, THORNS, HEART, SANDALS, COIN, SEAL);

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

    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "gz");

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gz"))
                .icon(() -> new ItemStack(BATTERY.get()))
                .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
                .build());
    }

    private static class Style {
        int combo, timer, slideTicks, dodge, dodgeCooldown;
        int move; // 0 ничего, 1 подкат, 2 удар вниз
    }

    private final Map<UUID, Style> styles = new HashMap<>();

    static final String BOSS = "Хранитель грозы";
    static final String ELITE = "Элита";

    private boolean running, bossAlive;
    private int ticks, stage, gold;

    public Gz(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> {
            var registrar = e.registrar("2");
            registrar.playToServer(MovePayload.TYPE, MovePayload.CODEC, this::move);
            registrar.playToClient(ItemsPayload.TYPE, ItemsPayload.CODEC);
        });
        NeoForge.EVENT_BUS.addListener(this::dodge);
        NeoForge.EVENT_BUS.addListener(this::boost);
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::death);
        NeoForge.EVENT_BUS.addListener(this::damage);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { running = false; bossAlive = false; styles.clear(); owned.clear(); pending.clear(); });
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
                MinecraftServer s = c.getSource().getServer();
                run(s, "kill @e[tag=gz_mob]");
                running = true; bossAlive = false; owned.clear(); pending.clear(); ticks = 0; stage = 1; gold = 0;
                say(s, "Начали! Этап 1. /zabeg chest - сундук, /zabeg boss - босс");
                return 1;
            }))
            .then(Commands.literal("stop").executes(c -> {
                stop(c.getSource().getServer(), "Забег остановлен");
                return 1;
            }))
            .then(Commands.literal("chest").executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                MinecraftServer s = c.getSource().getServer();
                int price = 25 * stage;
                if (!running || gold < price) {
                    say(s, "Нужен активный забег и " + price + " золота. Сейчас: " + gold);
                    return 0;
                }
                gold -= price;
                String[] common = {"wind_bee", "spring_boots", "sharp_flint", "iron_heart",
                        "swift_sandals", "grease_soles", "lucky_coin"};
                String[] uncommon = {"storm_battery", "leech_charm", "hawk_eye", "thorn_vine",
                        "rocket_heel", "ram_pads", "comet_scarf"};
                String[] legendary = {"second_candle", "blast_powder", "hunter_seal", "meteor_anchor"};
                float r = p.getRandom().nextFloat();
                String[] pool = r < 0.6f ? common : r < 0.9f ? uncommon : legendary;
                String id = pool[p.getRandom().nextInt(pool.length)];
                run(s, "give " + p.getScoreboardName() + " gz:" + id);
                say(s, p.getScoreboardName() + " открыл сундук. Общее золото: " + gold);
                return 1;
            }))
            .then(Commands.literal("boss").executes(c -> {
                ServerPlayer p = c.getSource().getPlayerOrException();
                MinecraftServer s = c.getSource().getServer();
                if (!running || bossAlive) return 0;
                bossAlive = true;
                int players = s.getPlayerList().getPlayers().size();
                spawn(s, p, "vindicator", BOSS, 8, 0, 10 + 10 * stage * players);
                say(s, "Появился " + BOSS + "!");
                return 1;
            })));
    }

    private void stop(MinecraftServer s, String text) {
        running = false; bossAlive = false;
        pending.clear();
        run(s, "kill @e[tag=gz_mob]");
        say(s, text);
    }

    private void spawn(MinecraftServer s, ServerPlayer p, String type, String name,
                       int dx, int dz, int hpLevel) {
        summon(s, p, type, name, String.format(Locale.ROOT, "positioned ~%d ~ ~%d", dx, dz), hpLevel);
    }

    private void summon(MinecraftServer s, ServerPlayer p, String type, String name, String where, int hpLevel) {
        int health = 20 + 4 * Math.min(hpLevel, 250);
        String nbt = "{Tags:[\"gz_mob\",\"gz_new\"],PersistenceRequired:1b"
                + ",attributes:[{id:\"minecraft:max_health\",base:" + health + "},"
                + "{id:\"minecraft:follow_range\",base:64}],Health:" + health + "f"
                + (name == null ? "" : ",CustomName:\"" + name + "\"") + "}";
        run(s, "execute as " + p.getScoreboardName() + " at @s " + where
                + " positioned over motion_blocking_no_leaves run summon minecraft:" + type + " ~ ~ ~ " + nbt);
        if (name != null) {
            run(s, "effect give @e[tag=gz_new] minecraft:glowing infinite 0 true");
            run(s, "effect give @e[tag=gz_new] minecraft:strength infinite 0 true");
        }
        run(s, "tag @e[tag=gz_new] remove gz_new");
    }

    // волна: сначала метки на земле, через 1,5 секунды выходят враги
    private void wave(MinecraftServer s, ServerPlayer p) {
        int minutes = ticks / 1200;
        int alive = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(48),
                e -> e instanceof Enemy && e.isAlive()).size();
        int amount = Math.min(Math.min(3 + 2 * stage + minutes, 14), 32 - alive);
        if (amount <= 0) return;

        List<String> types = new ArrayList<>(List.of("husk", "husk", "spider"));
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
            int hp = (stage - 1) * 2 + minutes / 2 + (elite ? 5 : 0);
            pending.add(new Pending(ticks + 30, p.getUUID(), types.get(p.getRandom().nextInt(types.size())),
                    elite, x, z, hp));
            run(s, String.format(Locale.ROOT,
                    "execute at %s positioned %.1f ~ %.1f positioned over motion_blocking_no_leaves run particle minecraft:soul_fire_flame ~ ~0.5 ~ 0.3 0.8 0.3 0.02 30",
                    p.getScoreboardName(), x, z));
        }
        run(s, "execute at " + p.getScoreboardName()
                + " run playsound minecraft:block.bell.use master " + p.getScoreboardName() + " ~ ~ ~ 1 0.6");
    }

    private void tick(ServerTickEvent.Post event) {
        MinecraftServer s = event.getServer();
        List<ServerPlayer> players = s.getPlayerList().getPlayers();

        for (ServerPlayer p : players) {
            absorb(p);
            if (s.getTickCount() % 20 == 0) {
                applyStats(p);
                sync(p);
            }
            styleTick(s, p);
        }

        if (!running || players.isEmpty()) return;
        ticks++;

        for (Iterator<Pending> it = pending.iterator(); it.hasNext(); ) {
            Pending m = it.next();
            if (m.time() > ticks) continue;
            it.remove();
            ServerPlayer p = s.getPlayerList().getPlayer(m.player());
            if (p == null) continue;
            summon(s, p, m.type(), m.elite() ? ELITE : null,
                    String.format(Locale.ROOT, "positioned %.1f ~ %.1f", m.x(), m.z()), m.hp());
        }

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
            p.sendSystemMessage(Component.literal("+ ").append(stack.getHoverName()));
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

    private void applyStats(ServerPlayer p) {
        var percent = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        stat(p, Attributes.ATTACK_SPEED, "bee", 0.15 * count(p, BEE.get()), percent);
        stat(p, Attributes.JUMP_STRENGTH, "boots", 0.20 * Math.min(count(p, BOOTS.get()), 5), percent);
        stat(p, Attributes.MOVEMENT_SPEED, "sandals", 0.10 * Math.min(count(p, SANDALS.get()), 10), percent);
        stat(p, Attributes.MAX_HEALTH, "heart", 4 * count(p, HEART.get()), AttributeModifier.Operation.ADD_VALUE);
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
        if (event.getEntity() instanceof ServerPlayer p && style(p).dodge > 0) event.setCanceled(true);
    }

    private void damage(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer victim
                && event.getSource().getEntity() instanceof LivingEntity attacker && attacker instanceof Enemy) {
            int thorns = count(victim, THORNS.get());
            if (thorns > 0) attacker.hurtServer(victim.level(), victim.level().damageSources().generic(), 4f * thorns);
            return;
        }
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (!(event.getEntity() instanceof Enemy)) return;

        addCombo(p, 1);
        int leech = count(p, LEECH.get());
        if (leech > 0) p.heal(0.5f * leech);

        int battery = count(p, BATTERY.get());
        if (battery > 0 && p.getRandom().nextFloat() < Math.min(0.1f * battery, 0.6f)) {
            MinecraftServer s = p.level().getServer();
            String at = "execute at " + event.getEntity().getStringUUID() + " ";
            // урон без атакующего, поэтому молния не вызывает саму себя
            for (int i = 1; i <= 3; i++) {
                run(s, at + "run damage @e[type=!player,tag=gz_mob,distance=..5,limit=1,sort=random] 5 minecraft:lightning_bolt");
            }
            run(s, at + "run particle minecraft:electric_spark ~ ~1 ~ 2 1 2 0.1 60");
        }
    }

    private void death(LivingDeathEvent event) {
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

        if (event.getEntity() instanceof Enemy && event.getSource().getEntity() instanceof ServerPlayer killer) {
            addCombo(killer, 3);
            // добивание вплотную лечит
            if (killer.distanceToSqr(event.getEntity()) < 16) killer.heal(2);
            int powder = count(killer, POWDER.get());
            if (powder > 0) {
                LivingEntity dead = event.getEntity();
                ServerLevel level = killer.level();
                for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, dead.getBoundingBox().inflate(3),
                        t -> t != dead && t instanceof Enemy && t.isAlive())) {
                    near.hurtServer(level, level.damageSources().generic(), 5f + 3f * powder);
                }
                run(level.getServer(), "execute at " + killer.getScoreboardName() + String.format(Locale.ROOT,
                        " run particle minecraft:explosion %.1f %.1f %.1f 0.5 0.5 0.5 0 4",
                        dead.getX(), dead.getY() + 1, dead.getZ()));
            }
        }
        if (!running || !(event.getEntity() instanceof Enemy)) return;
        MinecraftServer s = event.getEntity().level().getServer();
        String name = event.getEntity().getName().getString();
        if (bossAlive && name.equals(BOSS)) {
            bossAlive = false;
            stage++;
            gold += 50;
            say(s, "Босс побеждён! Этап " + stage + ". Золото: " + gold);
        } else {
            int reward = name.equals(ELITE) ? 15 : 5;
            if (event.getSource().getEntity() instanceof ServerPlayer killer) {
                reward = (int) Math.round(reward * (1 + 0.2 * count(killer, COIN.get())));
            }
            gold += reward;
        }
    }

    private Style style(ServerPlayer p) {
        return styles.computeIfAbsent(p.getUUID(), k -> new Style());
    }

    private void addCombo(ServerPlayer p, int points) {
        Style st = style(p);
        st.combo += points;
        st.timer = 100; // 5 секунд
        show(p.level().getServer(), p, st);
    }

    private static String rank(int combo) {
        if (combo >= 50) return "БУРЯ";
        if (combo >= 30) return "Гроза";
        if (combo >= 18) return "Шквал";
        if (combo >= 8) return "Задор";
        return "Разогрев";
    }

    private static void show(MinecraftServer s, ServerPlayer p, Style st) {
        int bonus = Math.min(st.combo, 50);
        run(s, "title " + p.getScoreboardName() + " actionbar {text:\"КОМБО x" + st.combo + "  "
                + rank(st.combo) + "  +" + bonus + "% урона\",color:\"gold\",bold:true}");
    }

    // урон растёт от комбо и в прыжке
    private void boost(LivingDamageEvent.Pre event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (!(event.getEntity() instanceof Enemy)) return;
        float multiplier = 1 + Math.min(style(p).combo, 50) * 0.01f + 0.12f * count(p, FLINT.get());
        LivingEntity target = event.getEntity();
        if (target.getHealth() < target.getMaxHealth() * 0.3f) multiplier += 0.25f * count(p, SEAL.get());
        if (p.getRandom().nextFloat() < 0.1f * count(p, EYE.get())) multiplier *= 2;
        if (!p.onGround()) multiplier += 0.25f;
        event.setNewDamage(event.getNewDamage() * multiplier);
    }

    private void move(MovePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer p)) return;
        Style st = style(p);
        if (payload.state() == 3) {
            if (st.dodgeCooldown == 0) {
                st.dodge = 10;
                st.dodgeCooldown = 20;
            }
            return;
        }
        st.move = Math.max(0, Math.min(payload.state(), 2));
        st.slideTicks = 0;
        p.setForcedPose(st.move == 1 ? Pose.SWIMMING : null);
    }

    private void styleTick(MinecraftServer s, ServerPlayer p) {
        Style st = style(p);
        if (st.timer > 0 && --st.timer == 0) st.combo = 0;
        if (st.dodge > 0) st.dodge--;
        if (st.dodgeCooldown > 0) st.dodgeCooldown--;

        if (st.move == 1) {
            // тараны: раз в полсекунды бьют тех, в кого врезался
            int pads = count(p, RAM.get());
            if (pads > 0 && st.slideTicks++ % 10 == 0) hitAround(p, 1.5, 3f * pads);
        } else if (st.move == 2) {
            p.resetFallDistance();
            if (p.onGround()) {
                int anchors = count(p, ANCHOR.get());
                hitAround(p, 3.5 + anchors, 6f + 4f * anchors);
                run(s, "execute at " + p.getScoreboardName() + " run particle minecraft:explosion ~ ~0.2 ~ 1.5 0 1.5 0 12");
                st.move = 0;
            }
        }
    }

    private void hitAround(ServerPlayer p, double radius, float damage) {
        ServerLevel level = p.level();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(radius),
                t -> t instanceof Enemy && t.isAlive())) {
            if (e.hurtServer(level, level.damageSources().generic(), damage)) {
                e.push(0, 0.45, 0);
                addCombo(p, e.isAlive() ? 1 : 3);
            }
        }
    }
}
