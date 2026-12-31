package com.example.gz;

import net.minecraft.commands.Commands;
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

import java.util.HashMap;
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

    static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, "gz");

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.gz"))
                .icon(() -> new ItemStack(BATTERY.get()))
                .displayItems((params, out) -> ITEMS.getEntries().forEach(i -> out.accept(i.get())))
                .build());
    }

    private static class Style {
        int combo, timer, slideTicks;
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
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(MovePayload.TYPE, MovePayload.CODEC, this::move));
        NeoForge.EVENT_BUS.addListener(this::boost);
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::death);
        NeoForge.EVENT_BUS.addListener(this::damage);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { running = false; bossAlive = false; styles.clear(); });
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
                running = true; bossAlive = false; ticks = 0; stage = 1; gold = 0;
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
                // обычные 60%, редкие 30%, легендарный 10%
                float r = p.getRandom().nextFloat();
                String id = r < 0.3f ? "wind_bee" : r < 0.6f ? "spring_boots"
                        : r < 0.75f ? "storm_battery" : r < 0.9f ? "leech_charm" : "second_candle";
                if (p.getRandom().nextFloat() < 0.4f) {
                    String[] moves = {"grease_soles", "rocket_heel", "ram_pads", "meteor_anchor", "comet_scarf"};
                    id = moves[p.getRandom().nextInt(moves.length)];
                }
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
        run(s, "kill @e[tag=gz_mob]");
        say(s, text);
    }

    private void spawn(MinecraftServer s, ServerPlayer p, String type, String name,
                       int dx, int dz, int hpLevel) {
        int health = 20 + 4 * Math.min(hpLevel, 250);
        String nbt = "{Tags:[\"gz_mob\",\"gz_new\"],PersistenceRequired:1b"
                + ",attributes:[{id:\"minecraft:max_health\",base:" + health + "}],Health:" + health + "f"
                + (name == null ? "" : ",CustomName:\"" + name + "\"") + "}";
        run(s, String.format(Locale.ROOT,
                "execute as %s at @s positioned ~%d ~ ~%d positioned over motion_blocking_no_leaves run summon minecraft:%s ~ ~ ~ %s",
                p.getScoreboardName(), dx, dz, type, nbt));
        if (name != null) {
            run(s, "effect give @e[tag=gz_new] minecraft:glowing infinite 0 true");
            run(s, "effect give @e[tag=gz_new] minecraft:strength infinite 0 true");
        }
        run(s, "tag @e[tag=gz_new] remove gz_new");
    }

    private void tick(ServerTickEvent.Post event) {
        MinecraftServer s = event.getServer();
        List<ServerPlayer> players = s.getPlayerList().getPlayers();

        // бонусы предметов, раз в секунду
        if (s.getTickCount() % 20 == 0) {
            for (ServerPlayer p : players) {
                String n = p.getScoreboardName();
                bonus(s, n, "minecraft:attack_speed", "gz:bee", 0.15 * count(p, BEE.get()));
                bonus(s, n, "minecraft:jump_strength", "gz:boots", 0.20 * Math.min(count(p, BOOTS.get()), 5));
            }
        }

        for (ServerPlayer p : players) styleTick(s, p);

        if (!running || players.isEmpty()) return;
        ticks++;
        if (ticks % 600 != 0) return; // волна каждые 30 секунд

        int minutes = ticks / 1200;
        int amount = Math.min(2 + stage + minutes / 2, 8);
        String[] types = {"husk", "spider", "husk", "pillager"};
        for (ServerPlayer p : players) {
            for (int i = 0; i < amount; i++) {
                double angle = p.getRandom().nextFloat() * Math.PI * 2;
                boolean elite = p.getRandom().nextFloat() < Math.min(0.05f + 0.01f * minutes, 0.3f);
                int hp = (stage - 1) * 2 + minutes / 2 + (elite ? 5 : 0);
                spawn(s, p, types[p.getRandom().nextInt(types.length)], elite ? ELITE : null,
                        (int) (Math.cos(angle) * 14), (int) (Math.sin(angle) * 14), hp);
            }
        }
    }

    private static void bonus(MinecraftServer s, String player, String attribute, String id, double value) {
        run(s, "attribute " + player + " " + attribute + " modifier remove " + id);
        if (value > 0) {
            run(s, String.format(Locale.ROOT, "attribute %s %s modifier add %s %.2f add_multiplied_base",
                    player, attribute, id, value));
        }
    }

    private static int count(ServerPlayer p, Item item) {
        int total = 0;
        for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
            var stack = p.getInventory().getItem(i);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private void damage(LivingDamageEvent.Post event) {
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
            for (int i = 0; i < p.getInventory().getContainerSize(); i++) {
                var stack = p.getInventory().getItem(i);
                if (stack.is(CANDLE.get())) {
                    stack.shrink(1);
                    event.setCanceled(true);
                    p.setHealth(p.getMaxHealth() / 2);
                    say(s, "Вторая свеча спасла " + p.getScoreboardName());
                    return;
                }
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
            gold += name.equals(ELITE) ? 15 : 5;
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
        float multiplier = 1 + Math.min(style(p).combo, 50) * 0.01f;
        if (!p.onGround()) multiplier += 0.25f;
        event.setNewDamage(event.getNewDamage() * multiplier);
    }

    private void move(MovePayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer p)) return;
        Style st = style(p);
        st.move = Math.max(0, Math.min(payload.state(), 2));
        st.slideTicks = 0;
        p.setForcedPose(st.move == 1 ? Pose.SWIMMING : null);
    }

    private void styleTick(MinecraftServer s, ServerPlayer p) {
        Style st = style(p);
        if (st.timer > 0 && --st.timer == 0) st.combo = 0;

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
