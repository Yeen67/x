package com.example.gz;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.minecraft.client.gui.components.Button;
import com.mojang.blaze3d.platform.InputConstants;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

final class GzHud {
    // идёт забег, секунды, этап, до тайника, до босса, комбо, остаток комбо
    static final List<Integer> IDLE = List.of(0, 0, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 100, 0, -1, 0, 0, 0, 10, 0, 0, 0, 0, 0, 0, 0, -1);
    static List<Integer> state = IDLE;

    static void register(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAboveAll(
                Identifier.fromNamespaceAndPath("gz", "hud"), (graphics, delta) -> draw(graphics)));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.RenderGuiLayerEvent.Pre event) -> {
            if (state.get(0) == 1 && event.getName().equals(net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR))
                event.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(GzHud::inventory);
        NeoForge.EVENT_BUS.addListener(GzHud::click);
        NeoForge.EVENT_BUS.addListener(GzHud::key);
        NeoForge.EVENT_BUS.addListener(GzHud::musicButtons);
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            int value = Gz.value(e.getItemStack());
            if (value > 0) e.getToolTip().add(Component.literal("Гриндер: " + value + "  [R]"));
        });
        NeoForge.EVENT_BUS.addListener((ItemTooltipEvent e) -> {
            Item item = e.getItemStack().getItem();
            if (Gz.index(item) >= 0) {
                var tip = e.getToolTip();
                if (!tip.isEmpty()) tip.set(0, tip.get(0).copy().withColor(Gz.tier(item).color & 0xFFFFFF));
                tip.add(Gz.tier(item).label());
            }
            if (Gz.index(item) >= 0 || item == Gz.HOME.get() || item == Gz.PEARL.get()) e.getToolTip().add(description(item));
        });
    }

    static Component description(Item item) {
        return Component.translatable(item.getDescriptionId() + ".desc");
    }

    static List<String> wrap(Font font, String text, int width) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            String next = line.isEmpty() ? word : line + " " + word;
            if (font.width(next) > width && !line.isEmpty()) {
                lines.add(line);
                line = word;
            } else {
                line = next;
            }
        }
        lines.add(line);
        return lines;
    }

    private static void big(GuiGraphicsExtractor g, String text, int x, int y, float scale, int color) {
        g.pose().pushMatrix();
        g.pose().translate(x, y);
        g.pose().scale(scale, scale);
        g.text(Minecraft.getInstance().font, text, 0, 0, color);
        g.pose().popMatrix();
    }

    private static String clock(int seconds) {
        return String.format("%d:%02d", seconds / 60, seconds % 60);
    }

    // значки артефактов; возвращает номер того, что под курсором
    private static int icons(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        List<Integer> items = GzClient.items;
        int shown = 0;
        for (int count : items) if (count > 0) shown++;
        int slot = 0;
        int hovered = -1;
        for (int i = 0; i < items.size(); i++) {
            if (items.get(i) <= 0) continue;
            int row = slot / 10;
            int x = g.guiWidth() / 2 - Math.min(10, shown - row * 10) * 11 + (slot % 10) * 22;
            int y = 4 + row * 20;
            g.item(new ItemStack(Gz.ARTIFACTS.get(i).get()), x + 3, y);
            if (items.get(i) > 1) g.text(Minecraft.getInstance().font, "x" + items.get(i), x + 11, y + 10, 0xFFFFFFFF);
            if (mouseX >= x && mouseX < x + 22 && mouseY >= y && mouseY < y + 18) hovered = i;
            slot++;
        }
        return hovered;
    }

    private static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        icons(g, -1, -1);
        dashes(g);
        experience(g);
        quest(g);
        aegisLine(g);

        if (state.get(0) == 0) {
            combo(g);
            return;
        }

        // шкала сложности и таймеры
        String[] names = {"Легко", "Нормально", "Тяжело", "Кошмар", "Безумие", "ПРЕДЕЛ"};
        int[] colors = {0xFF55DD55, 0xFFDDDD44, 0xFFFF9933, 0xFFFF4444, 0xFFCC44CC, 0xFF8844FF};
        int seconds = state.get(1);
        int level = Math.min(seconds / 150, names.length - 1);
        int x = 6;
        int y = 6;
        g.fill(x - 3, y - 3, x + 113, y + 58, 0x90000000);
        g.text(mc.font, names[level] + "  " + clock(seconds), x, y, colors[level]);
        for (int i = 0; i < names.length; i++) {
            int left = x + i * 18;
            g.fill(left, y + 11, left + 17, y + 16, 0xFF333333);
            int filled = Math.max(0, Math.min(17, (seconds - i * 150) * 17 / 150));
            if (filled > 0) g.fill(left, y + 11, left + filled, y + 16, colors[i]);
        }
        g.text(mc.font, "Этап " + state.get(2), x, y + 20, 0xFFFFFFFF);
        g.text(mc.font, "Тайник: " + clock(state.get(3)), x, y + 31, 0xFFCC99FF);
        g.text(mc.font, state.get(4) < 0 ? "БОСС ЗДЕСЬ!" : "Босс: " + clock(state.get(4)), x, y + 42, 0xFFFF6666);
        events(g);
        combo(g);
    }

    private static void dashes(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        int x = g.guiWidth() / 2 + 98;
        int y = g.guiHeight() - 20;
        g.text(mc.font, "Рывки", x, y - 2, 0xFFFFFFFF);
        if (state.get(0) == 1) {
            g.text(mc.font, state.get(27) > 0 ? "H: купол " + state.get(27) + " с" : "H: купол готов",
                    x, y - 26, state.get(27) > 0 ? 0xFFAAAAAA : 0xFF88DDFF);
        }
        for (int i = 0; i < GzClient.maxCharges; i++) {
            g.fill(x + i * 12, y + 9, x + i * 12 + 10, y + 15, i < GzClient.charges ? 0xFF33DDFF : 0xFF333333);
        }

    }

    private static void experience(GuiGraphicsExtractor g) {
        if (state.get(0) == 0) return;
        Minecraft mc = Minecraft.getInstance();
        int right = g.guiWidth() - 6, y = g.guiHeight() - 99;
        int left = right - 112;
        g.fill(left - 4, y - 4, right + 3, y + 44, 0xA0101524);
        if (state.get(16) >= 0) {
            var role = Gz.Role.values()[state.get(16)];
            int cd = state.get(17);
            String weapon = role == Gz.Role.CATS || state.get(18) == 0 ? "" : " +" + state.get(18);
            g.text(mc.font, role.title + weapon, left, y, 0xFFFFDC86);
            String skill = "[R] " + role.skill + (cd > 0 ? " " + cd + "с" : " ✓");
            g.text(mc.font, skill, right - mc.font.width(skill), y + 11, cd > 0 ? 0xFFBBBBBB : 0xFF66FFCC);
        }
        String text = "Ур. " + state.get(18) + (state.get(21) > 0 ? " [G] +" + state.get(21) : "");
        String xp = state.get(19) + "/" + state.get(20);
        g.text(mc.font, text, left, y + 23, state.get(21) > 0 ? 0xFF55FF55 : 0xFFFFFFFF);
        g.text(mc.font, xp, right - mc.font.width(xp), y + 23, 0xFFB4EACB);
        g.fill(left, y + 35, right, y + 40, 0xFF283343);
        g.fill(left, y + 35, left + Math.min(112, state.get(19) * 112 / Math.max(state.get(20), 1)), y + 40, 0xFF22DD66);
    }

    private static void aegisLine(GuiGraphicsExtractor g) {
        int left = state.get(28);
        if (left < 0) return;
        String text = left == 0 ? "Эгида готова" : "Эгида: " + left + " с";
        g.text(Minecraft.getInstance().font, text, g.guiWidth() / 2 + 96, g.guiHeight() - 34,
                left == 0 ? 0xFFFFDD55 : 0xFF999999);
    }

    private static void quest(GuiGraphicsExtractor g) {
        int quest = state.get(22);
        if (state.get(0) == 0 || quest == 0) return;
        Minecraft mc = Minecraft.getInstance();
        boolean nether = mc.player.level().dimensionType().hasCeiling();
        boolean inEnd = mc.player.level().dimension().equals(net.minecraft.world.level.Level.END);
        if (quest == 9 && !inEnd) quest = 8;
        String[] names = {"", "Зарядить портал в ад", "Войти в портал", "Зарядить алтарь пепла", "Убить Визера пепла",
                "Вернуться через портал", "Найти врата Энда", "Победить Хранителя", "Войти во врата Энда", "Победить Эндер-дракона"};
        String text = "Задание: " + names[quest];
        if (quest == 1 || quest == 3) {
            text += state.get(23) < 0 ? (quest == 1 ? "  (нажми на раму портала)" : "  (нажми на алтарь)")
                    : "  " + state.get(23) + "/" + state.get(24) + " с";
        }
        boolean rightWorld = !inEnd && (quest >= 3 && quest <= 5) == nether;
        if (quest < 9 && rightWorld) {
            double dx = state.get(25) - mc.player.getX();
            double dz = state.get(26) - mc.player.getZ();
            double turn = Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot();
            turn = ((turn % 360) + 540) % 360 - 180;
            String way = Math.abs(turn) < 30 ? "впереди" : Math.abs(turn) > 150 ? "сзади"
                    : turn > 0 ? "справа" : "слева";
            text += "  -  " + (int) Math.hypot(dx, dz) + " м, " + way;
        }
        g.fill(3, 84, 9 + mc.font.width(text), 98, 0x90000000);
        g.text(mc.font, text, 6, 87, 0xFFFF9944);
    }

    private static void events(GuiGraphicsExtractor g) {
        int type = state.get(7);
        if (type == 0) return;
        Minecraft mc = Minecraft.getInstance();
        String[] names = {"", "Алтарь крови", "Удержи круг", "Золотой беглец", "Охота"};
        String text = names[type] + "  " + clock(state.get(8));
        if (type == 2) text += "  " + state.get(9) * 100 / Math.max(state.get(10), 1) + "%";
        if (type == 4) text += "  " + state.get(9) + "/" + state.get(10);
        if (type <= 2) {
            double dx = state.get(11) + 0.5 - mc.player.getX();
            double dz = state.get(12) + 0.5 - mc.player.getZ();
            double turn = Math.toDegrees(Math.atan2(-dx, dz)) - mc.player.getYRot();
            turn = ((turn % 360) + 540) % 360 - 180;
            String way = Math.abs(turn) < 30 ? "впереди" : Math.abs(turn) > 150 ? "сзади"
                    : turn > 0 ? "справа" : "слева";
            text += "  -  " + (int) Math.hypot(dx, dz) + " м, " + way;
        }
        g.fill(3, 67, 9 + mc.font.width(text), 81, 0x90000000);
        g.text(mc.font, text, 6, 70, 0xFF66FFCC);
    }

    private static boolean overGrinder(double x, double y) {
        Minecraft mc = Minecraft.getInstance();
        int left = mc.getWindow().getGuiScaledWidth() / 2 + 94;
        int top = mc.getWindow().getGuiScaledHeight() / 2 - 30;
        return x >= left && x < left + 78 && y >= top && y < top + 54;
    }

    private static void grinder(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        int x = g.guiWidth() / 2 + 94;
        int y = g.guiHeight() / 2 - 30;
        g.fill(x, y, x + 78, y + 54, 0xE0301808);
        g.text(mc.font, "ГРИНДЕР", x + 6, y + 5, 0xFFFFAA33);
        g.text(mc.font, state.get(13) + " / " + state.get(14), x + 6, y + 18, 0xFFFFFFFF);
        g.fill(x + 6, y + 30, x + 72, y + 34, 0xFF333333);
        g.fill(x + 6, y + 30, x + 6 + Math.min(66, state.get(13) * 66 / Math.max(state.get(14), 1)), y + 34, 0xFFFFAA33);
        g.text(mc.font, state.get(15) > 0 ? "Забрать: " + state.get(15) : "R или сюда", x + 6, y + 40,
                state.get(15) > 0 ? 0xFF55FF55 : 0xFFAAAAAA);
    }

    private static void musicButtons(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen screen) || state.get(0) != 1) return;
        int x = screen.width / 2 - 88, y = screen.height / 2 + 86;
        event.addListener(Button.builder(Component.literal("Трек: " + Music.NAMES[Music.track]), button -> {
            Music.next(Minecraft.getInstance());
            button.setMessage(Component.literal("Трек: " + Music.NAMES[Music.track]));
        }).bounds(x, y, 112, 20).build());
        event.addListener(Button.builder(Component.literal(Music.paused ? "Играть" : "Пауза"), button -> {
            Music.paused = !Music.paused;
            button.setMessage(Component.literal(Music.paused ? "Играть" : "Пауза"));
        }).bounds(x + 114, y, 62, 20).build());
    }

    // R над предметом в инвентаре отправляет его в гриндер
    private static void key(ScreenEvent.KeyPressed.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen screen) || event.getKey() != InputConstants.KEY_R) return;
        var slot = screen.getHoveredSlot();
        if (slot == null || !slot.hasItem()) return;
        ClientPacketDistributor.sendToServer(new MovePayload(1000 + slot.index));
        event.setCanceled(true);
    }

    private static void click(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen)) return;
        Minecraft mc = Minecraft.getInstance();
        if (!overGrinder(mc.mouseHandler.getScaledXPos(mc.getWindow()), mc.mouseHandler.getScaledYPos(mc.getWindow()))) return;
        ClientPacketDistributor.sendToServer(new MovePayload(20));
        event.setCanceled(true);
    }

    private static void combo(GuiGraphicsExtractor g) {
        int combo = state.get(5);
        if (combo <= 0) return;
        Minecraft mc = Minecraft.getInstance();
        int[] from = {0, 8, 18, 30, 50, 80};
        String[] letters = {"D", "C", "B", "A", "S", "SS"};
        String[] words = {"Разогрев", "Задор", "Шквал", "Гроза", "БУРЯ", "АПОКАЛИПСИС"};
        int[] colors = {0xFFAAAAAA, 0xFF55AAFF, 0xFF55DD55, 0xFFFFCC33, 0xFFFF7722, 0xFFFF2244};
        int rank = 0;
        while (rank + 1 < from.length && combo >= from[rank + 1]) rank++;

        int x = g.guiWidth() - 96;
        int y = Math.max(4, Math.min(g.guiHeight() / 3, g.guiHeight() - 170));
        g.fill(x - 6, y - 6, x + 92, y + 64, 0x70000000);
        big(g, letters[rank], x, y, 4f, colors[rank]);
        g.text(mc.font, words[rank], x, y + 36, colors[rank]);
        g.text(mc.font, combo + " комбо  +" + Math.min(combo, 100) * 3 + "%", x, y + 46, 0xFFFFFFFF);
        g.fill(x, y + 57, x + 84, y + 60, 0xFF333333);
        g.fill(x, y + 57, x + Math.min(84, state.get(6) * 84 / 70), y + 60, colors[rank]);
    }

    // описания артефактов при открытом инвентаре
    private static void inventory(ScreenEvent.Render.Post event) {
        if (!(event.getScreen() instanceof AbstractContainerScreen<?>)) return;
        GuiGraphicsExtractor g = event.getGuiGraphics();
        Minecraft mc = Minecraft.getInstance();
        int mouseX = (int) mc.mouseHandler.getScaledXPos(mc.getWindow());
        int mouseY = (int) mc.mouseHandler.getScaledYPos(mc.getWindow());
        if (event.getScreen() instanceof InventoryScreen) grinder(g);
        int hovered = icons(g, mouseX, mouseY);
        if (hovered < 0) return;
        Font font = Minecraft.getInstance().font;
        Item item = Gz.ARTIFACTS.get(hovered).get();
        String name = new ItemStack(item).getHoverName().getString() + " • " + Gz.tier(item).label().getString();
        List<String> lines = wrap(font, description(item).getString(), 150);
        int width = font.width(name);
        for (String line : lines) width = Math.max(width, font.width(line));
        int x = Math.min(mouseX + 10, g.guiWidth() - width - 8);
        int y = mouseY + 10;
        g.nextStratum();
        g.fill(x - 4, y - 4, x + width + 4, y + 14 + lines.size() * 10, 0xF0100018);
        g.text(font, name, x, y, Gz.tier(item).color);
        for (int i = 0; i < lines.size(); i++) g.text(font, lines.get(i), x, y + 12 + i * 10, 0xFFFFFFFF);
    }
}
