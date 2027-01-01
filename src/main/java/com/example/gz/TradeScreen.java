package com.example.gz;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

// данные: -2, стоимость лута игрока, затем три пары (артефакт, цена); -1 - уже продан
class TradeScreen extends Screen {
    private final List<Integer> data;

    TradeScreen(List<Integer> data) {
        super(Component.literal("Лавка торговца"));
        this.data = data;
    }

    private int cardX(int i) {
        return width / 2 - 156 + i * 106;
    }

    @Override
    protected void init() {
        for (int i = 0; i < 3; i++) {
            int slot = i;
            int id = data.get(2 + i * 2);
            if (id < 0) continue;
            Button buy = addRenderableWidget(Button.builder(Component.literal("Купить: " + data.get(3 + i * 2)), button -> {
                ClientPacketDistributor.sendToServer(new MovePayload(200 + slot));
                onClose();
            }).bounds(cardX(i) + 5, height / 2 + 81, 90, 20).build());
            buy.active = data.get(1) >= data.get(3 + i * 2);
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.centeredText(font, title, width / 2, height / 2 - 106, 0xFFFFDD55);
        g.centeredText(font, "Твой лут стоит: " + data.get(1), width / 2, height / 2 - 94, 0xFF55FF55);
        for (int i = 0; i < 3; i++) {
            int id = data.get(2 + i * 2);
            int x = cardX(i);
            int y = height / 2 - 80;
            g.fill(x, y, x + 100, y + 157, 0xC0302010);
            if (id < 0) {
                g.centeredText(font, "Продано", x + 50, y + 48, 0xFF888888);
                continue;
            }
            Item item = Gz.ARTIFACTS.get(id).get();
            ItemStack stack = new ItemStack(item);
            g.item(stack, x + 42, y + 8);
            var tier = Gz.tier(item);
            g.fill(x, y, x + 100, y + 2, tier.color);
            g.centeredText(font, tier.label().getString(), x + 50, y + 28, tier.color);
            int line = y + 42;
            for (String text : GzHud.wrap(font, stack.getHoverName().getString(), 92)) {
                g.centeredText(font, text, x + 50, line, Gz.tier(item).color);
                line += 10;
            }
            line += 4;
            for (String text : GzHud.wrap(font, GzHud.description(item).getString(), 92)) {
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
