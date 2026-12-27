package ru.houseupgrade;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.item.BlockItem;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.item.ItemUsageContext;
import net.minecraft.block.AbstractBlock;
import net.minecraft.state.property.IntProperty;
import net.minecraft.state.StateManager;
import net.minecraft.block.BlockWithEntity;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.world.BlockView;
import net.minecraft.util.math.Direction;
import net.minecraft.block.BlockRenderType;
import net.minecraft.item.ItemPlacementContext;
import net.minecraft.util.math.random.Random;
import net.minecraft.sound.SoundCategory;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

public class HouseUpgrade implements ModInitializer {
    public static final String MOD_ID = "houseupgrade";
    public static Identifier id(String path) { return Identifier.of(MOD_ID, path); }

    public static final IntProperty LEVEL = IntProperty.of("level", 0, 10);
    public static final Block HOUSE_ANCHOR = Registry.register(Registries.BLOCK, id("house_anchor"),
            new Block(AbstractBlock.Settings.create().strength(3.0f).registryKey(RegistryKey.of(RegistryKeys.BLOCK, id("house_anchor")))) {
                { setDefaultState(getStateManager().getDefaultState().with(LEVEL, 0)); }
                @Override protected void appendProperties(StateManager.Builder<Block, BlockState> builder) { builder.add(LEVEL); }
                @Override protected ActionResult onUse(BlockState state, World world, BlockPos pos, PlayerEntity player, BlockHitResult hit) {
                    if (!world.isClient) player.sendMessage(Text.literal("Дом " + state.get(LEVEL) + "/10. Нажми G рядом с домом, чтобы улучшить."), true);
                    return ActionResult.SUCCESS;
                }
            });

    public static final Item HOUSE_KIT = Registry.register(Registries.ITEM, id("house_kit"),
            new Item(new Item.Settings().maxCount(16).registryKey(RegistryKey.of(RegistryKeys.ITEM, id("house_kit")))) {
                @Override public ActionResult useOnBlock(ItemUsageContext context) {
                    World world = context.getWorld();
                    BlockPos base = context.getBlockPos().offset(context.getSide());
                    if (!world.isClient) {
                        if (!world.getBlockState(base).isAir() || !world.getBlockState(base.down()).isSolidBlock(world, base.down())) return ActionResult.FAIL;
                        world.setBlockState(base, HOUSE_ANCHOR.getDefaultState());
                        buildHouse(world, base, 0);
                        if (!context.getPlayer().getAbilities().creativeMode) context.getStack().decrement(1);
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
        if (player.squaredDistanceTo(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5) > 64) return;
        World world = player.getWorld();
        BlockState anchor = world.getBlockState(pos);
        if (!anchor.isOf(HOUSE_ANCHOR)) return;
        int level = anchor.get(LEVEL);
        if (level >= 10) { player.sendMessage(Text.literal("Дом уже максимального уровня!"), true); return; }
        if (!hasMaterials(player, level + 1)) {
            player.sendMessage(Text.literal("Не хватает материалов для уровня " + (level + 1) + ". Открой меню G, чтобы посмотреть стоимость."), true);
            return;
        }
        takeMaterials(player, level + 1);
        world.setBlockState(pos, HOUSE_ANCHOR.getDefaultState().with(LEVEL, level + 1));
        buildHouse(world, pos, level + 1);
        world.playSound(null, pos, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundCategory.BLOCKS, 0.8f, 1f);
        player.sendMessage(Text.literal("Дом улучшен до уровня " + (level + 1) + "!"), true);
    }

    private static final net.minecraft.item.Item[] COST_ITEMS = {ItemsPlaceholder.OAK, ItemsPlaceholder.COBBLE, ItemsPlaceholder.IRON, ItemsPlaceholder.GLASS, ItemsPlaceholder.GOLD, ItemsPlaceholder.DIAMOND, ItemsPlaceholder.QUARTZ, ItemsPlaceholder.EMERALD, ItemsPlaceholder.AMETHYST, ItemsPlaceholder.NETHERITE};
    private static final int[] COSTS = {32, 48, 24, 32, 32, 16, 48, 24, 32, 8};
    private static boolean hasMaterials(PlayerEntity p, int target) {
        int count = 0; for (int i=0;i<p.getInventory().size();i++) { ItemStack s=p.getInventory().getStack(i); if (s.isOf(COST_ITEMS[target-1])) count += s.getCount(); }
        return count >= COSTS[target-1];
    }
    private static void takeMaterials(PlayerEntity p, int target) {
        int left=COSTS[target-1]; for (int i=0;i<p.getInventory().size() && left>0;i++) { ItemStack s=p.getInventory().getStack(i); if (s.isOf(COST_ITEMS[target-1])) { int n=Math.min(left,s.getCount()); s.decrement(n); left-=n; } }
    }

    public static void buildHouse(World w, BlockPos p, int level) {
        int radius = 2 + Math.min(4, level / 2);
        int height = 3 + Math.min(3, level / 3);
        Block floor = level >= 7 ? Blocks.DARK_OAK_PLANKS : level >= 4 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS;
        Block wall = level >= 8 ? Blocks.QUARTZ_BLOCK : level >= 5 ? Blocks.BRICKS : level >= 2 ? Blocks.SPRUCE_PLANKS : Blocks.OAK_PLANKS;
        Block roof = level >= 8 ? Blocks.DEEPSLATE_TILES : level >= 5 ? Blocks.DARK_OAK_STAIRS : Blocks.OAK_STAIRS;
        // Clear only the interior volume; do not overwrite non-air blocks belonging to terrain.
        for (int x=-radius; x<=radius; x++) for (int z=-radius; z<=radius; z++) {
            if (x != 0 || z != 0) set(w,p.add(x,0,z),floor,true);
            for (int y=1;y<=height;y++) {
                boolean edge=Math.abs(x)==radius || Math.abs(z)==radius;
                BlockPos at=p.add(x,y,z);
                if (edge) {
                    boolean door = (z==radius && x==0 && y<=2);
                    boolean window = level>=2 && y==2 && ((Math.abs(x)==radius && z==0) || (Math.abs(z)==radius && x==radius-1));
                    if (door) set(w,at,Blocks.AIR,true);
                    else if (window) set(w,at,Blocks.GLASS_PANE,true);
                    else set(w,at,wall,true);
                } else if (w.getBlockState(at).isOf(Blocks.AIR)) { /* keep interior open */ }
            }
        }
        for (int x=-radius-1;x<=radius+1;x++) for (int z=-radius-1;z<=radius+1;z++) {
            int roofY=height+1+(Math.max(Math.abs(x),Math.abs(z))>radius?0:1);
            BlockPos at=p.add(x,roofY,z);
            if (w.getBlockState(at).isAir()) set(w,at,level>=5?Blocks.DARK_OAK_PLANKS:Blocks.OAK_PLANKS,true);
        }
        if (level>=3) { set(w,p.add(-radius+1,1,-radius+1),Blocks.TORCH,true); set(w,p.add(radius-1,1,-radius+1),Blocks.TORCH,true); }
        if (level>=4) { set(w,p.add(1,1,1),Blocks.CRAFTING_TABLE,true); set(w,p.add(-1,1,1),Blocks.BARREL,true); }
        if (level>=6) { set(w,p.add(0,1,-radius+1),Blocks.BED,true); set(w,p.add(0,1,radius-1),Blocks.LANTERN,true); }
        if (level>=9) { set(w,p.add(0,height+2,0),Blocks.GLOWSTONE,true); }
    }
    private static void set(World w, BlockPos p, Block b, boolean replace) { if (replace || w.getBlockState(p).isAir()) w.setBlockState(p,b.getDefaultState()); }

    private static class ItemsPlaceholder {
        static final net.minecraft.item.Item OAK = net.minecraft.item.Items.OAK_PLANKS;
        static final net.minecraft.item.Item COBBLE = net.minecraft.item.Items.COBBLESTONE;
        static final net.minecraft.item.Item IRON = net.minecraft.item.Items.IRON_INGOT;
        static final net.minecraft.item.Item GLASS = net.minecraft.item.Items.GLASS;
        static final net.minecraft.item.Item GOLD = net.minecraft.item.Items.GOLD_INGOT;
        static final net.minecraft.item.Item DIAMOND = net.minecraft.item.Items.DIAMOND;
        static final net.minecraft.item.Item QUARTZ = net.minecraft.item.Items.QUARTZ;
        static final net.minecraft.item.Item EMERALD = net.minecraft.item.Items.EMERALD;
        static final net.minecraft.item.Item AMETHYST = net.minecraft.item.Items.AMETHYST_SHARD;
        static final net.minecraft.item.Item NETHERITE = net.minecraft.item.Items.NETHERITE_INGOT;
    }
}
