package com.example.gz;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

class ClassScreen extends Screen {
    private static final String[] NAMES = {"Рубака", "Стрелок", "Грозовед", "Страж", "Копейщик", "Булавоносец", "Рыбак"};
    private static final String[] INFO = {
            "+3 сердца, +30% вблизи. R: вихрь с лечением",
            "+60% снарядами, +1 рывок. R: залп ракет",
            "Цепные молнии. R: гроза по 6 врагам",
            "+5 сердец, -25% урона. R: оплот",
            "Сильнее бьёт издалека. R: выпад по линии",
            "Сильнее в прыжке. R: заряд ветра",
            "Удочка-крюк, удача. R: боевые рыбки"};

    ClassScreen() {
        super(Component.literal("Выбери персонажа"));
    }

    // два ряда: четыре карточки сверху, три снизу
    private int cardX(int i) {
        return i < 4 ? width / 2 - 206 + i * 104 : width / 2 - 154 + (i - 4) * 104;
    }

    private int cardY(int i) {
        return height / 2 - 92 + (i < 4 ? 0 : 104);
    }

    @Override
    protected void init() {
        for (int i = 0; i < NAMES.length; i++) {
            int choice = i;
            addRenderableWidget(Button.builder(Component.literal(NAMES[i]), button -> {
                ClientPacketDistributor.sendToServer(new MovePayload(30 + choice));
                onClose();
            }).bounds(cardX(i), cardY(i) + 78, 100, 20).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        var icons = new net.minecraft.world.item.Item[]{Items.IRON_AXE, Items.BOW, Items.BLAZE_ROD, Items.SHIELD,
                Items.IRON_SPEAR, Items.MACE, Items.FISHING_ROD};
        g.centeredText(font, title, width / 2, height / 2 - 106, 0xFFFFDD55);
        for (int i = 0; i < NAMES.length; i++) {
            int x = cardX(i);
            int y = cardY(i);
            g.fill(x, y, x + 100, y + 76, 0xC0201030);
            g.item(new ItemStack(icons[i]), x + 42, y + 4);
            int line = y + 24;
            for (String text : GzHud.wrap(font, INFO[i], 94)) {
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
