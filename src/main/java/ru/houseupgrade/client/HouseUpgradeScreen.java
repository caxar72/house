package ru.houseupgrade.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import ru.houseupgrade.HouseUpgrade;
import net.minecraft.item.Items;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public class HouseUpgradeScreen extends Screen {
    private final BlockPos housePos;
    private int level;

    public HouseUpgradeScreen(BlockPos pos) {
        super(Text.literal("Улучшение дома"));
        this.housePos = pos;
    }

    @Override protected void init() {
        if (client != null && client.world != null) {
            BlockState state = client.world.getBlockState(housePos);
            if (state.isOf(HouseUpgrade.HOUSE_ANCHOR)) level = state.get(HouseUpgrade.LEVEL);
        }
        int cx = width / 2;
        addDrawableChild(ButtonWidget.builder(Text.literal("Улучшить дом"), button -> {
            if (client != null && client.getNetworkHandler() != null) {
                ClientPlayNetworking.send(new HouseUpgrade.UpgradePayload(housePos));
                close();
            }
        }).dimensions(cx - 70, height / 2 + 38, 140, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Закрыть"), button -> close())
                .dimensions(cx - 70, height / 2 + 64, 140, 20).build());
    }

    @Override public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int cx = width / 2;
        context.drawCenteredTextWithShadow(textRenderer, "УЛУЧШЕНИЕ ДОМА", cx, height / 2 - 68, 0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer, "Уровень: " + level + "/10", cx, height / 2 - 45, 0xFFD36A);
        if (level >= 10) {
            context.drawCenteredTextWithShadow(textRenderer, "Максимальный уровень!", cx, height / 2 - 18, 0x55FF55);
        } else {
            String[] materials = {"Доски", "Булыжник", "Железо", "Стекло", "Золото", "Алмазы", "Кварц", "Изумруды", "Аметисты", "Незерит"};
            int[] amounts = {32,48,24,32,32,16,48,24,32,8};
            context.drawCenteredTextWithShadow(textRenderer, "Следующий уровень требует:", cx, height / 2 - 18, 0xFFFFFF);
            context.drawCenteredTextWithShadow(textRenderer, amounts[level] + " x " + materials[level], cx, height / 2 + 2, 0xAADDFF);
        }
        super.render(context, mouseX, mouseY, delta);
    }

    @Override public boolean shouldPause() { return false; }
}
