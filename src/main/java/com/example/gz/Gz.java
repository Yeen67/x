package com.example.gz;

import net.minecraft.commands.Commands;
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

import java.util.List;
import java.util.Locale;

@Mod("gz")
public class Gz {
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("gz");
    static final DeferredItem<Item> BEE = ITEMS.registerSimpleItem("wind_bee");
    static final DeferredItem<Item> BATTERY = ITEMS.registerSimpleItem("storm_battery");
    static final DeferredItem<Item> LEECH = ITEMS.registerSimpleItem("leech_charm");
    static final DeferredItem<Item> BOOTS = ITEMS.registerSimpleItem("spring_boots");
    static final DeferredItem<Item> CANDLE = ITEMS.registerSimpleItem("second_candle");

    static final String BOSS = "Хранитель грозы";
    static final String ELITE = "Элита";

    private boolean running, bossAlive;
    private int ticks, stage, gold;

    public Gz(IEventBus modBus) {
        ITEMS.register(modBus);
        NeoForge.EVENT_BUS.addListener(this::commands);
        NeoForge.EVENT_BUS.addListener(this::tick);
        NeoForge.EVENT_BUS.addListener(this::death);
        NeoForge.EVENT_BUS.addListener(this::damage);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> { running = false; bossAlive = false; });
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
}
