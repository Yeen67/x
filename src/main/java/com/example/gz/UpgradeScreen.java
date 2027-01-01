package com.example.gz;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

// данные: -1, класс, затем пары "улучшение, новый уровень"
class UpgradeScreen extends Screen {

    private final List<Integer> data;

    UpgradeScreen(List<Integer> data) {
        super(Component.literal("Прокачка"));
        this.data = data;
    }

    private int options() {
        return (data.size() - 1) / 2;
    }

    private int cardX(int i) {
        return width / 2 - options() * 53 + i * 106;
    }

    @Override
    protected void init() {
        for (int i = 0; i < options(); i++) {
            int choice = i;
            addRenderableWidget(Button.builder(Component.literal("Выбрать"), button -> {
                onClose();
                ClientPacketDistributor.sendToServer(new MovePayload(50 + choice));
            }).bounds(cardX(i) + 10, height / 2 + 40, 80, 20).build());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        g.centeredText(font, title, width / 2, height / 2 - 62, 0xFF55FF55);

        for (int i = 0; i < options(); i++) {
            var item = Gz.ARTIFACTS.get(data.get(1 + i * 2)).get();
            String name = new net.minecraft.world.item.ItemStack(item).getHoverName().getString();
            String info = GzHud.description(item).getString();
            int x = cardX(i);
            int y = height / 2 - 46;
            g.fill(x, y, x + 100, y + 82, 0xC0102818);
            int line = y + 8;
            for (String text : GzHud.wrap(font, name, 92)) {
                g.centeredText(font, text, x + 50, line, 0xFFFFDD55);
                line += 10;
            }
            g.centeredText(font, "есть: " + data.get(2 + i * 2), x + 50, line + 2, 0xFFAAAAAA);
            line += 16;
            for (String text : GzHud.wrap(font, info, 92)) {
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
