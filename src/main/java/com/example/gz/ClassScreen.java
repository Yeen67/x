package com.example.gz;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

class ClassScreen extends Screen {
    private int selected;
    private Button confirm;
    private int remaining;

    ClassScreen(int timeout) {
        super(Component.literal("Выбор класса"));
        remaining = timeout;
    }

    @Override
    public void tick() {
        if (remaining > 0) remaining--;
    }

    @Override
    protected void init() {
        int x = width / 2 - 150, y = height / 2 - 75;
        for (int i = 0; i < Gz.Role.values().length; i++) {
            int id = i;
            addRenderableWidget(Button.builder(Component.literal(Gz.Role.values()[i].title), b -> {
                selected = id;
                confirm.setMessage(label());
            }).bounds(x, y + i * 22, 107, 20).build());
        }
        confirm = addRenderableWidget(Button.builder(label(), b -> {
            ClientPacketDistributor.sendToServer(new MovePayload(30 + selected));
            onClose();
        }).bounds(x + 115, y + 132, 185, 20).build());
    }

    private Component label() {
        return Component.literal("Выбрать • " + Gz.Role.values()[selected].title);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        int x = width / 2 + 57, y = height / 2 - 75;
        var role = Gz.Role.values()[selected];
        g.centeredText(font, title, width / 2, y - 16, 0xFFFFDD55);
        g.fill(x - 92, y, x + 93, y + 129, 0xDE171C30);
        g.item(new ItemStack(role.weapon), x - 8, y + 4);
        g.centeredText(font, role.kit, x, y + 24, 0xFFFFDD55);
        int line = y + 39;
        for (String s : GzHud.wrap(font, role.passive, 177)) {
            g.centeredText(font, s, x, line, 0xFFFFFFFF);
            line += 10;
        }
        g.centeredText(font, "[R] " + role.skill + " • " + role.seconds + " с", x, y + 77, 0xFF66EEDD);
        line = y + 91;
        for (String s : GzHud.wrap(font, role.info, 177)) {
            g.centeredText(font, s, x, line, 0xFFFFFFFF);
            line += 10;
        }
        g.centeredText(font, remaining > 0 ? "Автовыбор Рубаки через " + ((remaining + 19) / 20) + " с"
                : "Каждые 3 уровня умение заряжается быстрее", width / 2, y + 158, 0xFFCCCCCC);
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }
}
