package ru.houseupgrade.client;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import ru.houseupgrade.HouseUpgrade;

public class HouseUpgradeScreen extends Screen {
    private final BlockPos house;
    private float panelProgress = 0f;
    private ButtonWidget upgradeButton;

    private static final Item[] MATERIALS = {
        Items.OAK_PLANKS, Items.COBBLESTONE, Items.IRON_INGOT, Items.GLASS,
        Items.GOLD_INGOT, Items.DIAMOND, Items.QUARTZ, Items.EMERALD,
        Items.AMETHYST_SHARD, Items.NETHERITE_INGOT
    };
    private static final int[] COSTS = {32,48,24,32,32,16,48,24,32,8};
    private static final String[] LEVEL_NAMES = {
        "Уютная хижина", "Крепкий дом", "Железная отделка", "Стеклянная вилла",
        "Золотой особняк", "Алмазная резиденция", "Кварцевый дворец",
        "Изумрудная усадьба", "Аметистовый замок", "Легендарный дом"
    };

    public HouseUpgradeScreen(BlockPos house) {
        super(Text.literal("Улучшение дома"));
        this.house = house;
    }

    private int level() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return 0;
        var state = client.world.getBlockState(house);
        return state.isOf(HouseUpgrade.HOUSE_ANCHOR) ? state.get(HouseUpgrade.LEVEL) : 0;
    }

    @Override protected void init() {
        int y = height - 58;
        upgradeButton = addDrawableChild(ButtonWidget.builder(Text.literal("✦  УЛУЧШИТЬ ДОМ"), b -> {
            ClientPlayNetworking.send(new HouseUpgrade.UpgradePayload(house));
            close();
        }).dimensions(width / 2 - 92, y, 184, 28).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
            .dimensions(width / 2 - 92, y + 34, 184, 20).build());
    }

    @Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        int lvl = level();
        boolean hoverPanel = mouseX >= 12 && mouseX <= 250 && mouseY >= 70 && mouseY <= height - 18;
        panelProgress = MathHelper.lerp(0.22f, panelProgress, hoverPanel ? 1f : 0f);

        c.fill(0, 0, width, height, 0xD9081018);
        // Main frame
        int left = Math.max(270, width / 2 - 245), right = Math.min(width - 28, width / 2 + 245);
        int top = 92, bottom = height - 92;
        c.fill(left, top, right, bottom, 0xF0182634);
        c.fill(left, top, right, top + 2, 0xFF55D6C2);
        c.fill(left, bottom - 2, right, bottom, 0xFF28495B);
        c.drawCenteredTextWithShadow(textRenderer, Text.literal("УЛУЧШЕНИЕ ДОМА"), width / 2, 28, 0xFFF3FAFF);
        c.drawCenteredTextWithShadow(textRenderer, Text.literal("ТВОЙ ДОМ  •  ПУТЬ К СОВЕРШЕНСТВУ"), width / 2, 48, 0xFF83A9B8);

        // Level path across the top
        int pathY = 76, pathLeft = Math.max(110, width / 2 - 220), pathRight = Math.min(width - 110, width / 2 + 220);
        c.fill(pathLeft, pathY + 5, pathRight, pathY + 7, 0xFF344A59);
        int completedX = pathLeft + (pathRight - pathLeft) * lvl / 10;
        c.fill(pathLeft, pathY + 5, completedX, pathY + 7, 0xFF55D6C2);
        for (int i = 0; i <= 10; i++) {
            int x = pathLeft + (pathRight - pathLeft) * i / 10;
            int color = i < lvl ? 0xFF55D6C2 : i == lvl ? 0xFFFFD477 : 0xFF536B7B;
            c.fill(x - 5, pathY, x + 5, pathY + 12, color);
            c.drawCenteredTextWithShadow(textRenderer, Text.literal("" + i), x, pathY + 15, i == lvl ? 0xFFFFE1A1 : 0xFF9CB1BE);
        }
        c.drawCenteredTextWithShadow(textRenderer, Text.literal("УРОВЕНЬ " + lvl + " / 10"), width / 2, 112, 0xFF55D6C2);

        // Center information
        String name = lvl == 0 ? "Начальный дом" : LEVEL_NAMES[Math.min(lvl - 1, 9)];
        c.drawCenteredTextWithShadow(textRenderer, Text.literal(name), width / 2, 143, 0xFFFFFFFF);
        c.drawCenteredTextWithShadow(textRenderer, Text.literal(lvl == 10 ? "ТВОЙ ДОМ ДОСТИГ ВЕРШИНЫ" : "Следующий этап сделает дом ещё лучше"), width / 2, 166, 0xFFB4C7D2);
        if (lvl < 10) {
            c.drawCenteredTextWithShadow(textRenderer, Text.literal("СЛЕДУЮЩИЙ УРОВЕНЬ  " + (lvl + 1)), width / 2, 204, 0xFFFFD477);
            ItemStack stack = new ItemStack(MATERIALS[lvl]);
            int itemX = width / 2 - 82;
            c.drawItem(stack, itemX, 224);
            c.drawTextWithShadow(textRenderer, Text.literal(COSTS[lvl] + " × " + stack.getName().getString()), itemX + 25, 229, 0xFFEAF4F8);
            c.drawCenteredTextWithShadow(textRenderer, Text.literal("Наведи на левую панель, чтобы увидеть все требования"), width / 2, 260, 0xFF8099A8);
        } else {
            c.drawCenteredTextWithShadow(textRenderer, Text.literal("✦  ВСЕ 10 УРОВНЕЙ ОТКРЫТЫ  ✦"), width / 2, 232, 0xFFFFD477);
        }

        // Expanding materials drawer on the left
        int panelW = (int)(48 + 174 * panelProgress);
        int panelTop = 118, panelBottom = Math.min(height - 82, panelTop + 318);
        c.fill(12, panelTop, 12 + panelW, panelBottom, 0xF0192B3A);
        c.fill(12 + panelW - 2, panelTop, 12 + panelW, panelBottom, 0xFF55D6C2);
        c.drawCenteredTextWithShadow(textRenderer, Text.literal("≡"), 36, panelTop + 15, 0xFF55D6C2);
        if (panelProgress > 0.08f) {
            int alpha = MathHelper.clamp((int)(panelProgress * 255), 0, 255);
            c.drawTextWithShadow(textRenderer, Text.literal("МАТЕРИАЛЫ УРОВНЕЙ"), 57, panelTop + 14, (alpha << 24) | 0xEAF6FF);
            c.drawTextWithShadow(textRenderer, Text.literal("Текущий этап: " + (lvl == 10 ? "MAX" : lvl + 1)), 57, panelTop + 31, (alpha << 24) | 0x8FAFBD);
            for (int i = 0; i < 10; i++) {
                int yy = panelTop + 51 + i * 20;
                if (yy + 21 > panelBottom) break;
                boolean done = i < lvl;
                c.fill(51, yy - 3, 12 + panelW - 8, yy + 19, i == lvl ? 0xFF294A50 : 0x552E4050);
                c.drawItem(new ItemStack(MATERIALS[i]), 56, yy - 1);
                c.drawTextWithShadow(textRenderer, Text.literal((i + 1) + ". " + COSTS[i] + " × " + MATERIALS[i].getName().getString()), 80, yy + 4,
                    done ? 0xFF7FAF9D : i == lvl ? 0xFFFFD477 : 0xFFB6C7D0);
                if (done) c.drawTextWithShadow(textRenderer, Text.literal("✓"), 12 + panelW - 23, yy + 4, 0xFF55D6C2);
            }
        }

        if (lvl >= 10) upgradeButton.active = false;
        super.render(c, mouseX, mouseY, delta);
    }

    @Override public boolean shouldPause() { return false; }
}
