package ru.houseupgrade.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.util.math.BlockPos;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import ru.houseupgrade.HouseUpgrade;
import org.lwjgl.glfw.GLFW;

public class HouseUpgradeClient implements ClientModInitializer {
    private static KeyBinding openMenu;

    @Override public void onInitializeClient() {
        openMenu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.houseupgrade.open", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_G, "category.houseupgrade"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openMenu.wasPressed()) {
                if (client.player == null || client.world == null) continue;
                BlockPos house = findHouse(client);
                if (house != null) client.setScreen(new HouseUpgradeScreen(house));
            }
        });
    }

    private BlockPos findHouse(MinecraftClient client) {
        BlockPos origin = client.player.getBlockPos();
        BlockPos best = null;
        double bestDistance = 64.0;
        for (BlockPos pos : BlockPos.iterate(origin.add(-8,-5,-8), origin.add(8,5,8))) {
            if (client.world.getBlockState(pos).isOf(HouseUpgrade.HOUSE_ANCHOR)) {
                double d = client.player.squaredDistanceTo(pos.getX()+0.5,pos.getY()+0.5,pos.getZ()+0.5);
                if (d < bestDistance) { bestDistance=d; best=pos.toImmutable(); }
            }
        }
        return best;
    }
}
