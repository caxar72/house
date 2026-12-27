package ru.houseupgrade.client;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.client.MinecraftClient;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import ru.houseupgrade.HouseUpgrade;

public class HouseUpgradeScreen extends Screen {
    private final BlockPos house;
    public HouseUpgradeScreen(BlockPos house) { super(Text.literal("Улучшение дома")); this.house=house; }
    @Override protected void init() {
        int cx=width/2, y=height/2;
        addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("Улучшить дом"), b -> {
            ClientPlayNetworking.send(new HouseUpgrade.UpgradePayload(house));
            close();
        }).dimensions(cx-70,y+30,140,20).build());
        addDrawableChild(net.minecraft.client.gui.widget.ButtonWidget.builder(Text.literal("Закрыть"), b -> close())
            .dimensions(cx-70,y+55,140,20).build());
    }
    @Override public void render(DrawContext context,int mouseX,int mouseY,float delta) {
        renderBackground(context,mouseX,mouseY,delta);
        context.drawCenteredTextWithShadow(textRenderer,title,width/2,height/2-45,0xFFFFFF);
        context.drawCenteredTextWithShadow(textRenderer,Text.literal("Материалы списываются из инвентаря"),width/2,height/2-20,0xAAAAAA);
        context.drawCenteredTextWithShadow(textRenderer,Text.literal("10 уровней улучшения"),width/2,height/2-5,0xAAAAAA);
        super.render(context,mouseX,mouseY,delta);
    }
}
