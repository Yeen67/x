package com.example.gz;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

class ClassScreen extends Screen {
    private static final String[] NAMES = {"Рубака", "Стрелок", "Грозовед", "Страж"};
    private static final String[] INFO = {
            "Топор и кольчуга. +3 сердца, +30% урона вблизи. R: вихрь, лечит за каждого врага.",
            "Лук и стрелы. +60% урона снарядами, +1 рывок. R: залп из 5 ракет.",
            "Жезл и венец. Удары бьют цепной молнией. R: молнии по 6 врагам.",
            "Щит и латы. +5 сердец, -25% урона. R: толчок, защита и долгое отражение."};

    ClassScreen() {
        super(Component.literal("Выбери персонажа"));
    }

    private int cardX(int i) {
        return width / 2 - 206 + i * 104;
    }

    @Override
    protected void init() {
        for (int i = 0; i < NAMES.length; i++) {
            int choice = i;
            addRenderableWidget(Button.builder(Component.literal(NAMES[i]), button -> {
                ClientPacketDistributor.sendToServer(new MovePayload(30 + choice));
                onClose();
            }).bounds(cardX(i), height / 2 + 62, 100, 20).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        var icons = new net.minecraft.world.item.Item[]{Items.IRON_AXE, Items.BOW, Items.BLAZE_ROD, Items.SHIELD};
        g.centeredText(font, title, width / 2, height / 2 - 92, 0xFFFFDD55);
        for (int i = 0; i < NAMES.length; i++) {
            int x = cardX(i);
            int y = height / 2 - 76;
            g.fill(x, y, x + 100, y + 134, 0xC0201030);
            g.item(new ItemStack(icons[i]), x + 42, y + 8);
            int line = y + 32;
            for (String text : GzHud.wrap(font, INFO[i], 92)) {
                g.centeredText(font, text, x + 50, line, 0xFFFFFFFF);
                line += 10;
            }
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
