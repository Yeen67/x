package com.example.gz;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

// данные: -1, класс, затем пары "улучшение, новый уровень"
class UpgradeScreen extends Screen {
    private static final String[] NAMES = {"Заточка оружия", "Быстрые руки", "Закалка брони", "Усиленные пластины",
            "Живучесть", "Сила умения", "Перезарядка умения", "", "Ковка оружия", "Ковка доспехов"};
    private static final String[] INFO = {"+15% урона", "+10% скорости атаки", "-6% получаемого урона",
            "+2 брони", "+2 сердца", "+25% урона умения (у Стража не влияет)", "Умение готово на 12% быстрее", "",
            "Оружие и кирка из лучшего материала, +10% урона", "Броня из лучшего материала, -4% урона"};
    private static final String[] CLASS_NAMES = {"Жажда крови", "Меткий глаз", "Грозовая кровь", "Несокрушимость",
            "Длинный выпад", "Удар с небес", "Рыбацкая удача"};
    private static final String[] CLASS_INFO = {"Удары вблизи лечат", "+20% урона снарядами",
            "Чаще бьёт цепная молния", "Ещё -6% получаемого урона",
            "+15% урона издалека", "+20% урона в прыжке", "+10% к шансу срабатывания"};

    private final List<Integer> data;

    UpgradeScreen(List<Integer> data) {
        super(Component.literal("Прокачка"));
        this.data = data;
    }

    private int options() {
        return (data.size() - 2) / 2;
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
    public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        g.centeredText(font, title, width / 2, height / 2 - 62, 0xFF55FF55);
        int hero = Math.max(0, data.get(1));
        for (int i = 0; i < options(); i++) {
            int id = data.get(2 + i * 2);
            boolean artifact = id >= 100;
            var item = artifact ? Gz.ARTIFACTS.get(id - 100).get() : null;
            String name = artifact ? new net.minecraft.world.item.ItemStack(item).getHoverName().getString()
                    : id == 7 ? CLASS_NAMES[hero] : NAMES[id];
            String info = artifact ? GzHud.description(item).getString() : id == 7 ? CLASS_INFO[hero] : INFO[id];
            int x = cardX(i);
            int y = height / 2 - 46;
            g.fill(x, y, x + 100, y + 82, 0xC0102818);
            int line = y + 8;
            for (String text : GzHud.wrap(font, name, 92)) {
                g.centeredText(font, text, x + 50, line, 0xFFFFDD55);
                line += 10;
            }
            g.centeredText(font, artifact ? "есть: " + data.get(3 + i * 2) : "ур. " + data.get(3 + i * 2) + "/5", x + 50, line + 2, 0xFFAAAAAA);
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
