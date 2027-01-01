package com.example.gz;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

class ChoiceScreen extends Screen {
    private final List<Integer> offer;

    ChoiceScreen(List<Integer> offer) {
        super(Component.literal("Выбери артефакт"));
        this.offer = offer;
    }

    private int cardX(int i) {
        return width / 2 - 156 + i * 106;
    }

    @Override
    protected void init() {
        for (int i = 0; i < offer.size(); i++) {
            int choice = i;
            addRenderableWidget(Button.builder(Component.literal("Взять"), button -> {
                ClientPacketDistributor.sendToServer(new MovePayload(10 + choice));
                onClose();
            }).bounds(cardX(i) + 10, height / 2 + 81, 80, 20).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.centeredText(font, title, width / 2, height / 2 - 98, 0xFFFFDD55);
        for (int i = 0; i < offer.size(); i++) {
            Item item = Gz.ARTIFACTS.get(offer.get(i)).get();
            ItemStack stack = new ItemStack(item);
            int x = cardX(i);
            int y = height / 2 - 80;
            g.fill(x, y, x + 100, y + 157, 0xC0201030);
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
