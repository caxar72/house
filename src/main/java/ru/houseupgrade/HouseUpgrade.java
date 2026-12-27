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

public class HouseUpgrade implements ModInitializer {
    public static final String MOD_ID = "houseupgrade";
    public static Identifier id(String path) { return Identifier.of(MOD_ID, path); }
    public static final IntProperty LEVEL = IntProperty.of("level", 0, 10);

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
                    if (!world.getBlockState(base).isAir() || !world.getBlockState(base.down()).isSolidBlock(world, base.down())) return ActionResult.FAIL;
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
        if (player.squaredDistanceTo(pos.getX()+0.5, pos.getY()+0.5, pos.getZ()+0.5) > 64) return;
        World world = player.getEntityWorld();
        BlockState anchor = world.getBlockState(pos);
        if (!anchor.isOf(HOUSE_ANCHOR)) return;
        int next = anchor.get(LEVEL) + 1;
        if (next > 10) { player.sendMessage(Text.literal("Дом уже максимального уровня!"), true); return; }
        if (!hasMaterials(player, next)) { player.sendMessage(Text.literal("Не хватает материалов для уровня " + next), true); return; }
        takeMaterials(player, next);
        world.setBlockState(pos, HOUSE_ANCHOR.getDefaultState().with(LEVEL, next));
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
        int r=2+Math.min(4,level/2), h=3+Math.min(3,level/3);
        Block floor=level>=7?Blocks.DARK_OAK_PLANKS:level>=4?Blocks.SPRUCE_PLANKS:Blocks.OAK_PLANKS;
        Block wall=level>=8?Blocks.QUARTZ_BLOCK:level>=5?Blocks.BRICKS:level>=2?Blocks.SPRUCE_PLANKS:Blocks.OAK_PLANKS;
        for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++) {
            if(x!=0||z!=0) set(w,p.add(x,0,z),floor);
            for(int y=1;y<=h;y++) {
                boolean edge=Math.abs(x)==r||Math.abs(z)==r;
                if(edge) {
                    boolean door=z==r&&x==0&&y<=2;
                    boolean window=level>=2&&y==2&&((Math.abs(x)==r&&z==0)||(Math.abs(z)==r&&x==r-1));
                    set(w,p.add(x,y,z),door?Blocks.AIR:window?Blocks.GLASS_PANE:wall);
                }
            }
        }
        for(int x=-r-1;x<=r+1;x++) for(int z=-r-1;z<=r+1;z++) {
            BlockPos roof=p.add(x,h+1+(Math.max(Math.abs(x),Math.abs(z))>r?0:1),z);
            if(w.getBlockState(roof).isAir()) set(w,roof,level>=5?Blocks.DARK_OAK_PLANKS:Blocks.OAK_PLANKS);
        }
        if(level>=3){set(w,p.add(-r+1,1,-r+1),Blocks.TORCH);set(w,p.add(r-1,1,-r+1),Blocks.TORCH);}
        if(level>=4){set(w,p.add(1,1,1),Blocks.CRAFTING_TABLE);set(w,p.add(-1,1,1),Blocks.BARREL);}
        if(level>=6){set(w,p.add(0,1,-r+1),Blocks.RED_BED);set(w,p.add(0,1,r-1),Blocks.LANTERN);}
        if(level>=9)set(w,p.add(0,h+2,0),Blocks.GLOWSTONE);
    }
    private static void set(World w, BlockPos p, Block b) { w.setBlockState(p,b.getDefaultState()); }
}
