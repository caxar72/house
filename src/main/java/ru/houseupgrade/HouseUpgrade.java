package ru.houseupgrade;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.*;
import net.minecraft.item.*;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.*;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.StateManager;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;
import java.util.Set;
import java.util.HashSet;

public class HouseUpgrade implements ModInitializer {
    public static final String MOD_ID = "houseupgrade";
    public static Identifier id(String path) { return Identifier.of(MOD_ID, path); }
    public static final IntProperty LEVEL = IntProperty.of("level", 0, 10);
    private static final Set<String> WORLDS_WITH_HOUSE = new HashSet<>();

    public static final Block HOUSE_ANCHOR = Registry.register(Registries.BLOCK, id("house_anchor"),
        new Block(AbstractBlock.Settings.create().strength(3.0f)
            .registryKey(RegistryKey.of(RegistryKeys.BLOCK, id("house_anchor")))) {
            { setDefaultState(getStateManager().getDefaultState().with(LEVEL, 0)); }
            @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(LEVEL); }
            @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
                if (!world.isClient()) player.sendMessage(Text.literal("Дом " + state.get(LEVEL) + "/10. Нажми G рядом с домом."), true);
                return ActionResult.SUCCESS;
            }
        });

    public static final Item HOUSE_KIT = Registry.register(Registries.ITEM, id("house_kit"),
        new Item(new Item.Settings().maxCount(16).registryKey(RegistryKey.of(RegistryKeys.ITEM, id("house_kit")))) {
            @Override public ActionResult useOnBlock(ItemUsageContext context) {
                World world = context.getWorld();
                BlockPos base = context.getBlockPos().offset(context.getSide());
                if (!world.isClient()) {
                    String worldId = world.getRegistryKey().getValue().toString();
                    if (WORLDS_WITH_HOUSE.contains(worldId)) {
                        if (context.getPlayer() != null) context.getPlayer().sendMessage(Text.literal("В этом мире уже построен дом! Второй дом поставить нельзя."), true);
                        return ActionResult.FAIL;
                    }
                    if (!world.getBlockState(base).isAir() || !world.getBlockState(base.down()).isSolidBlock(world, base.down())) return ActionResult.FAIL;
                    WORLDS_WITH_HOUSE.add(worldId);
                    world.setBlockState(base, HOUSE_ANCHOR.getDefaultState());
                    buildHouse(world, base, 0);
                    if (context.getPlayer() != null && !context.getPlayer().getAbilities().creativeMode) context.getStack().decrement(1);
                    world.playSound(null, base, SoundEvents.BLOCK_WOOD_PLACE, SoundCategory.BLOCKS, 1f, 1f);
                }
                return ActionResult.SUCCESS;
            }
        });

    public record UpgradePayload(BlockPos pos) implements net.minecraft.network.packet.CustomPayload {
        public static final Id<UpgradePayload> ID = new Id<>(id("upgrade_house"));
        public static final net.minecraft.network.codec.PacketCodec<net.minecraft.network.RegistryByteBuf, UpgradePayload> CODEC =
            net.minecraft.network.codec.PacketCodec.tuple(BlockPos.PACKET_CODEC, UpgradePayload::pos, UpgradePayload::new);
        @Override public Id<? extends net.minecraft.network.packet.CustomPayload> getId() { return ID; }
    }

    @Override public void onInitialize() {
        PayloadTypeRegistry.playC2S().register(UpgradePayload.ID, UpgradePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(UpgradePayload.ID, (payload, context) -> upgrade(context.player(), payload.pos()));
        Registry.register(Registries.ITEM, id("house_anchor"), new BlockItem(HOUSE_ANCHOR,
            new Item.Settings().registryKey(RegistryKey.of(RegistryKeys.ITEM, id("house_anchor")))));
    }

    private static void upgrade(ServerPlayerEntity player, BlockPos pos) {
        if (player.squaredDistanceTo(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5) > 576) return;
        World world = player.getEntityWorld();
        BlockState anchor = world.getBlockState(pos);
        if (!anchor.isOf(HOUSE_ANCHOR)) return;
        int next = anchor.get(LEVEL) + 1;
        if (next > 10) { player.sendMessage(Text.literal("Дом уже максимального уровня!"), true); return; }
        if (!hasMaterials(player, next)) { player.sendMessage(Text.literal("Не хватает материалов для уровня " + next), true); return; }
        takeMaterials(player, next);
        world.setBlockState(pos, HOUSE_ANCHOR.getDefaultState().with(LEVEL, next), 3);
        buildHouse(world, pos, next);
        world.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.BLOCKS, 0.8f, 1f);
        player.sendMessage(Text.literal("Дом улучшен до уровня " + next + "!"), true);
    }

    private static final Item[] COST_ITEMS = {Items.OAK_PLANKS, Items.COBBLESTONE, Items.IRON_INGOT, Items.GLASS,
        Items.GOLD_INGOT, Items.DIAMOND, Items.QUARTZ, Items.EMERALD, Items.AMETHYST_SHARD, Items.NETHERITE_INGOT};
    private static final int[] COSTS = {32,48,24,32,32,16,48,24,32,8};
    private static boolean hasMaterials(PlayerEntity p, int target) {
        int count=0;
        for (int i=0;i<p.getInventory().size();i++) { ItemStack s=p.getInventory().getStack(i); if (s.isOf(COST_ITEMS[target-1])) count+=s.getCount(); }
        return count>=COSTS[target-1];
    }
    private static void takeMaterials(PlayerEntity p, int target) {
        int left=COSTS[target-1];
        for (int i=0;i<p.getInventory().size() && left>0;i++) {
            ItemStack s=p.getInventory().getStack(i);
            if (s.isOf(COST_ITEMS[target-1])) { int n=Math.min(left,s.getCount()); s.decrement(n); left-=n; }
        }
    }

    public static void buildHouse(World w, BlockPos p, int level) {
        // A progressively larger villa: foundation, two wings, balconies, roof and landscaped grounds.
        int r = 4 + Math.min(3, level / 3);
        int h = 4 + Math.min(3, level / 4);
        Block floor = level >= 8 ? Blocks.POLISHED_DEEPSLATE : level >= 5 ? Blocks.SMOOTH_STONE : Blocks.SPRUCE_PLANKS;
        Block wall = level >= 9 ? Blocks.QUARTZ_BLOCK : level >= 7 ? Blocks.POLISHED_DIORITE : level >= 4 ? Blocks.BRICKS : Blocks.OAK_PLANKS;
        Block roof = level >= 8 ? Blocks.DARK_PRISMARINE : level >= 5 ? Blocks.DARK_OAK_PLANKS : Blocks.SPRUCE_PLANKS;
        Block trim = level >= 8 ? Blocks.GOLD_BLOCK : level >= 5 ? Blocks.QUARTZ_BLOCK : Blocks.STRIPPED_SPRUCE_LOG;

        // Foundation and polished entrance terrace.
        for (int x=-r-2;x<=r+2;x++) for (int z=-r-2;z<=r+2;z++) {
            set(w,p.add(x,-1,z), level >= 6 ? Blocks.POLISHED_ANDESITE : Blocks.STONE_BRICKS);
            if (Math.abs(x)<=r && Math.abs(z)<=r) set(w,p.add(x,0,z),floor);
        }
        // Main villa shell with corner pillars and large windows.
        for (int y=1;y<=h;y++) for (int x=-r;x<=r;x++) for (int z=-r;z<=r;z++) {
            boolean edge=Math.abs(x)==r || Math.abs(z)==r;
            if (!edge) continue;
            boolean doorway = z==r && x==0 && y<=2;
            boolean window = level>=2 && y>=2 && y<=3 && ((Math.abs(x)==r && z%3!=0) || (Math.abs(z)==r && x%3!=0));
            if (doorway) continue;
            if (window) set(w,p.add(x,y,z),Blocks.GLASS_PANE);
            else set(w,p.add(x,y,z),(Math.abs(x)==r && Math.abs(z)==r) ? trim : wall);
        }
        // Second floor from level 4, with a wraparound balcony from level 6.
        if(level>=4) {
            int y=h/2+1;
            for(int x=-r+1;x<r;x++) for(int z=-r+1;z<r;z++) if(x%2==0 || z%2==0) set(w,p.add(x,y,z),floor);
            for(int x=-r+1;x<r;x++) for(int z=-r+1;z<r;z++) {
                boolean edge=Math.abs(x)==r-1 || Math.abs(z)==r-1;
                if(edge && (x%3!=0 || z%3!=0)) set(w,p.add(x,y+1,z),level>=7?Blocks.GLASS_PANE:wall);
            }
            if(level>=6) {
                for(int x=-r-1;x<=r+1;x++) for(int z=-r-1;z<=r+1;z++) if(Math.abs(x)==r+1 || Math.abs(z)==r+1) {
                    set(w,p.add(x,h/2+1,z),Blocks.SPRUCE_SLAB);
                    if(level>=7) set(w,p.add(x,h/2+2,z),Blocks.SPRUCE_FENCE);
                }
        }
        }
        // Layered roof with raised central ridge and decorative gables.
        for(int layer=0;layer<=2;layer++) {
            int rr=r+1-layer;
            for(int x=-rr;x<=rr;x++) for(int z=-rr;z<=rr;z++) {
                if(Math.abs(x)==rr || Math.abs(z)==rr || layer==2) set(w,p.add(x,h+1+layer,z),roof);
            }
        }
        for(int x=-r+1;x<r;x++) { set(w,p.add(x,h+2,0),trim); }
        // Interior furniture: living room, kitchen, dining and bedrooms.
        set(w,p.add(-2,1,-1),Blocks.OAK_STAIRS); set(w,p.add(-1,1,-1),Blocks.OAK_STAIRS);
        set(w,p.add(2,1,-1),Blocks.CRAFTING_TABLE); set(w,p.add(3,1,-1),Blocks.BARREL);
        set(w,p.add(1,1,2),Blocks.OAK_FENCE); set(w,p.add(1,2,2),Blocks.LANTERN);
        if(level>=2) { set(w,p.add(-3,1,2),Blocks.BOOKSHELF); set(w,p.add(-2,1,2),Blocks.BOOKSHELF); }
        if(level>=3) { set(w,p.add(2,1,2),Blocks.FURNACE); set(w,p.add(3,1,2),Blocks.SMOKER); }
        if(level>=4) { set(w,p.add(-2,1,-3),Blocks.RED_BED); set(w,p.add(0,1,-3),Blocks.CHEST); }
        if(level>=5) { set(w,p.add(0,1,1),Blocks.ENCHANTING_TABLE); set(w,p.add(-3,1,-1),Blocks.ANVIL); }
        if(level>=7) { set(w,p.add(-1,1,3),Blocks.BREWING_STAND); set(w,p.add(1,1,-3),Blocks.JUKEBOX); }
        if(level>=9) { set(w,p.add(0,1,0),Blocks.BEACON); }
        // Exterior garden paths, hedges, lamps and a fenced property.
        for(int side=-1;side<=1;side+=2) for(int i=-r-2;i<=r+2;i++) {
            set(w,p.add(i,0,side*(r+3)),Blocks.STONE_BRICKS);
            set(w,p.add(side*(r+3),0,i),Blocks.STONE_BRICKS);
        }
        int fenceR=r+5;
        for(int i=-fenceR;i<=fenceR;i++) {
            if(i%4!=0) { set(w,p.add(i,1,-fenceR),Blocks.OAK_FENCE); set(w,p.add(i,1,fenceR),Blocks.OAK_FENCE); set(w,p.add(-fenceR,1,i),Blocks.OAK_FENCE); set(w,p.add(fenceR,1,i),Blocks.OAK_FENCE); }
            else { set(w,p.add(i,1,-fenceR),Blocks.OAK_FENCE); set(w,p.add(i,1,fenceR),Blocks.OAK_FENCE); set(w,p.add(-fenceR,1,i),Blocks.OAK_FENCE); set(w,p.add(fenceR,1,i),Blocks.OAK_FENCE); }
        }
        for(int sx : new int[]{-1,1}) for(int sz : new int[]{-1,1}) {
            int gx=sx*(r+3), gz=sz*(r+3);
            set(w,p.add(gx,1,gz),Blocks.OAK_LEAVES); set(w,p.add(gx,2,gz),Blocks.OAK_LEAVES);
            set(w,p.add(gx+sx,1,gz),Blocks.FLOWER_POT);
            set(w,p.add(sx*(r+4),1,sz*(r+4)),Blocks.LANTERN);
            set(w,p.add(sx*(r+4),0,sz*(r+4)),Blocks.OAK_FENCE);
        }
        if(level>=3) { set(w,p.add(0,1,r+4),Blocks.LANTERN); set(w,p.add(0,0,r+4),Blocks.OAK_FENCE); }
        if(level>=6) { set(w,p.add(-r-3,1,0),Blocks.LANTERN); set(w,p.add(r+3,1,0),Blocks.LANTERN); }
        if(level>=8) { set(w,p.add(-2,1,r+4),Blocks.FLOWERING_AZALEA_LEAVES); set(w,p.add(2,1,r+4),Blocks.FLOWERING_AZALEA_LEAVES); }
        if(level>=10) { set(w,p.add(0,h+3,0),Blocks.BEACON); }

        // The anchor is the persistent marker used by the G key search and by upgrades.
        // Building decorations may temporarily cover the center block, so restore it last.
        w.setBlockState(p, HOUSE_ANCHOR.getDefaultState().with(LEVEL, level), 3);
    }
    private static void set(World w, BlockPos p, Block b) { w.setBlockState(p,b.getDefaultState()); }
}
