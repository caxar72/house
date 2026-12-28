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
    private float drawer = 0f;
    private float glow = 0f;
    private ButtonWidget upgradeButton;
    private int levelWhenOpened;
    private long requestAt = 0L;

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
    private static final int GOLD = 0xFFFFC66D;
    private static final int MUTED = 0xFF9A9AA5;
    private static final int WHITE = 0xFFF4F1EA;

    public HouseUpgradeScreen(BlockPos house) {
        super(Text.literal("Улучшение дома"));
        this.house = house;
        this.levelWhenOpened = level();
    }

    private int level() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null) return 0;
        var state = client.world.getBlockState(house);
        return state.isOf(HouseUpgrade.HOUSE_ANCHOR) ? state.get(HouseUpgrade.LEVEL) : 0;
    }

    @Override protected void init() {
        int baseX = Math.max(width / 2 - 30, 250);
        int y = height - 66;
        upgradeButton = addDrawableChild(ButtonWidget.builder(Text.literal("✦  УЛУЧШИТЬ ДОМ"), b -> {
            ClientPlayNetworking.send(new HouseUpgrade.UpgradePayload(house));
            requestAt = System.currentTimeMillis();
            upgradeButton.active = false;
            upgradeButton.setMessage(Text.literal("УЛУЧШЕНИЕ ОТПРАВЛЕНО..."));
        }).dimensions(baseX, y, 184, 28).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
            .dimensions(baseX + 194, y, 88, 28).build());
    }

    private void panel(DrawContext c, int x, int y, int w, int h, int fill) {
        c.fill(x - 5, y - 5, x + w + 5, y + h + 5, 0x50000000);
        c.fill(x, y, x + w, y + h, fill);
        c.fill(x, y, x + w, y + 2, 0xFF5C5141);
        c.fill(x, y + h - 2, x + w, y + h, 0xFF171512);
    }

    @Override public void render(DrawContext c, int mouseX, int mouseY, float delta) {
        int lvl = level();
        boolean hoverDrawer = mouseX >= 12 && mouseX <= 245 && mouseY >= 112 && mouseY <= height - 82;
        drawer = MathHelper.lerp(Math.min(1f, delta * 0.22f + 0.08f), drawer, hoverDrawer ? 1f : 0f);
        long now = System.currentTimeMillis();
        glow = (float)(0.5 + 0.5 * Math.sin(now / 520.0));

        // Dimmed world and warm ambient accents.
        c.fill(0, 0, width, height, 0xB9000000);
        c.fill(0, 0, width, 3, 0xFFB77B35);
        c.fill(0, height - 3, width, height, 0xFF332316);

        int frameW = Math.min(760, width - 70);
        int frameH = Math.min(470, height - 118);
        int left = (width - frameW) / 2 + 28;
        int top = Math.max(100, (height - frameH) / 2 + 24);
        int bottom = top + frameH;
        panel(c, left, top, frameW, frameH, 0xF20A0908);
        c.fill(left + 1, top + 1, left + 5, bottom - 1, 0xFFFFC66D);

        // Header.
        c.drawTextWithShadow(textRenderer, Text.literal("HOUSE  /  UPGRADE STUDIO"), left + 24, top + 17, GOLD);
        c.drawTextWithShadow(textRenderer, Text.literal("ПУТЬ РАЗВИТИЯ ТВОЕГО ДОМА"), left + 24, top + 34, MUTED);
        c.drawTextWithShadow(textRenderer, Text.literal("LVL " + lvl + " / 10"), left + frameW - 84, top + 22, GOLD);

        // Ten-step progression track.
        int trackX = left + 30;
        int trackY = top + 70;
        int trackW = frameW - 60;
        c.fill(trackX, trackY + 5, trackX + trackW, trackY + 8, 0xFF302A23);
        c.fill(trackX, trackY + 5, trackX + trackW * lvl / 10, trackY + 8, 0xFFD49A4E);
        for (int i = 0; i <= 10; i++) {
            int x = trackX + trackW * i / 10;
            int color = i < lvl ? 0xFFFFC66D : i == lvl ? 0xFFFFE0A3 : 0xFF5A5146;
            int r = i == lvl ? 5 : 3;
            c.fill(x - r, trackY + 4 - r, x + r + 1, trackY + 9 + r, color);
            c.drawCenteredTextWithShadow(textRenderer, Text.literal("" + i), x, trackY + 17,
                i == lvl ? GOLD : i < lvl ? 0xFFD5B17C : MUTED);
        }

        // Main content area.
        int contentX = left + 30;
        int contentY = top + 112;
        int contentW = frameW - 60;
        int contentH = frameH - 142;
        c.fill(contentX, contentY, contentX + contentW, contentY + contentH, 0xFF100F0D);
        c.fill(contentX, contentY, contentX + contentW, contentY + 1, 0xFF393026);

        String currentName = lvl == 0 ? "Первый дом" : LEVEL_NAMES[Math.min(lvl - 1, 9)];
        c.drawTextWithShadow(textRenderer, Text.literal("ТЕКУЩАЯ СТУПЕНЬ"), contentX + 20, contentY + 18, MUTED);
        c.drawTextWithShadow(textRenderer, Text.literal(currentName), contentX + 20, contentY + 38, WHITE);
        c.drawTextWithShadow(textRenderer, Text.literal(lvl == 10 ? "МАКСИМАЛЬНЫЙ УРОВЕНЬ" : "СЛЕДУЮЩЕЕ УЛУЧШЕНИЕ"), contentX + 20, contentY + 78, GOLD);

        if (lvl < 10) {
            ItemStack item = new ItemStack(MATERIALS[lvl]);
            int cardX = contentX + 20;
            int cardY = contentY + 99;
            int cardW = Math.min(310, contentW - 40);
            c.fill(cardX, cardY, cardX + cardW, cardY + 58, 0xFF211B14);
            c.fill(cardX, cardY, cardX + 3, cardY + 58, 0xFFD49A4E);
            c.drawItem(item, cardX + 14, cardY + 17);
            c.drawTextWithShadow(textRenderer, Text.literal(item.getName().getString()), cardX + 43, cardY + 13, WHITE);
            c.drawTextWithShadow(textRenderer, Text.literal("Нужно: " + COSTS[lvl] + " шт."), cardX + 43, cardY + 31, GOLD);
            c.drawTextWithShadow(textRenderer, Text.literal("ЭТАП " + (lvl + 1) + "  →  " + LEVEL_NAMES[lvl]), cardX, cardY + 72, MUTED);
            int barW = Math.min(310, contentW - 40);
            c.fill(cardX, cardY + 91, cardX + barW, cardY + 95, 0xFF393026);
            c.fill(cardX, cardY + 91, cardX + (int)(barW * ((lvl + 1) / 10.0)), cardY + 95, 0xFFD49A4E);
        } else {
            c.drawCenteredTextWithShadow(textRenderer, Text.literal("✦  ТЫ ПОСТРОИЛ ЛЕГЕНДАРНЫЙ ДОМ  ✦"), contentX + contentW / 2, contentY + 130, GOLD);
        }

        // Left navigation drawer: compact rail expands smoothly on hover.
        int drawerW = (int)(54 + 174 * drawer);
        int drawerX = 12;
        int drawerY = top + 5;
        int drawerH = Math.min(frameH - 10, height - drawerY - 24);
        panel(c, drawerX, drawerY, drawerW, drawerH, 0xF20C0B09);
        c.drawCenteredTextWithShadow(textRenderer, Text.literal("⌂"), drawerX + 27, drawerY + 18, GOLD);
        int textAlpha = MathHelper.clamp((int)(drawer * 255), 0, 255);
        if (drawer > 0.04f) {
            int col = (textAlpha << 24) | 0x00F4EBDD;
            c.drawTextWithShadow(textRenderer, Text.literal("ДОМ И УЛУЧШЕНИЯ"), drawerX + 56, drawerY + 20, col);
            c.drawTextWithShadow(textRenderer, Text.literal("МАТЕРИАЛЫ ПО УРОВНЯМ"), drawerX + 56, drawerY + 42, (textAlpha << 24) | 0x00C5A978);
            for (int i = 0; i < 10; i++) {
                int yy = drawerY + 67 + i * 25;
                if (yy + 23 > drawerY + drawerH - 8) break;
                boolean done = i < lvl;
                boolean active = i == lvl;
                c.fill(drawerX + 8, yy - 3, drawerX + drawerW - 8, yy + 21,
                    active ? 0xFF392A18 : done ? 0xFF1D211B : 0xFF151310);
                c.drawItem(new ItemStack(MATERIALS[i]), drawerX + 14, yy);
                c.drawTextWithShadow(textRenderer, Text.literal((i + 1) + ". " + COSTS[i] + " × " + MATERIALS[i].getName().getString()),
                    drawerX + 39, yy + 5, done ? 0xFF9CB89A : active ? GOLD : 0xFFB8B0A4);
                if (done) c.drawTextWithShadow(textRenderer, Text.literal("✓"), drawerX + drawerW - 22, yy + 5, 0xFF9BCB8A);
            }
        } else {
            for (int i = 0; i < 5; i++) {
                c.drawCenteredTextWithShadow(textRenderer, Text.literal(new String[]{"◆", "◇", "✦", "▣", "⌂"}[i]), drawerX + 27, drawerY + 65 + i * 39, i == 0 ? GOLD : MUTED);
            }
        }

        if (upgradeButton != null) {
            if (lvl > levelWhenOpened) {
                levelWhenOpened = lvl;
                requestAt = 0L;
            }
            boolean waiting = requestAt != 0L && System.currentTimeMillis() - requestAt < 3000L;
            upgradeButton.active = lvl < 10 && !waiting;
            if (lvl >= 10) upgradeButton.setMessage(Text.literal("ДОМ УЛУЧШЕН ДО МАКСИМУМА"));
            else if (!waiting) upgradeButton.setMessage(Text.literal("✦  УЛУЧШИТЬ ДОМ"));
        }
        super.render(c, mouseX, mouseY, delta);
    }

    @Override public boolean shouldPause() { return false; }
}
