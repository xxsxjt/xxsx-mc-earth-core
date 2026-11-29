package com.xxsx.earth.core.fluid;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.api.v1.FluidMixtureApi;
import com.xxsx.earth.core.component.SolutionComposition;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Runtime NeoForge event bridge for {@link WorldFluidMixtureData}:
 * - Drives budgeted 3D solute diffusion on {@link LevelTickEvent.Post}.
 * - Wakes dormant equilibrated pools when neighboring blocks change (e.g. dam breach).
 * - Dispatches solute immersion hooks when players swim in diffused world water.
 * - Attaches exact {@link SolutionComposition} to scooped water bottles/buckets (including ocean salt + diffused solutes).
 */
public final class WorldFluidMixtureHooks {
    private WorldFluidMixtureHooks() {}

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            WorldFluidMixtureData.get(serverLevel).tick(serverLevel);
        }
    }

    public static void onNeighborNotify(BlockEvent.NeighborNotifyEvent event) {
        if (event.getLevel() instanceof ServerLevel serverLevel) {
            WorldFluidMixtureData data = WorldFluidMixtureData.get(serverLevel);
            BlockPos pos = event.getPos();
            data.removeIfNotFluid(serverLevel, pos);
            data.wakeAround(pos);
        }
    }

    public static void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || !(player.level() instanceof ServerLevel serverLevel)) {
            return;
        }
        if (player.tickCount % 15 != 0 || !player.isInWater()) {
            return;
        }
        BlockPos feet = player.blockPosition();
        BlockPos probe = serverLevel.getFluidState(feet).is(FluidTags.WATER) ? feet : feet.above();
        if (!serverLevel.getFluidState(probe).is(FluidTags.WATER)) {
            return;
        }
        WorldFluidMixtureData data = WorldFluidMixtureData.get(serverLevel);
        FluidCellMixture sparse = data.getSparse(probe);
        if (sparse.isEmpty()) {
            return;
        }
        SolutionComposition effective = EarthCoreApi.fluids().sampleWorldFluid(serverLevel, probe);
        for (FluidMixtureApi.SoluteImmersionHook hook : EarthCoreApi.fluids().immersionHooks()) {
            hook.onPlayerImmersed(serverLevel, player, probe, sparse, effective);
        }
    }

    /**
     * Low-priority fallback so specialized addon bottle/bucket handlers (e.g. earth_xuanxue taking
     * high-concentration spirit_qi into SpiritSpringBottleItem) run first; if unclaimed, ordinary
     * water bottles/buckets scooped from seawater or weakly diffused water still carry exact
     * {@link SolutionComposition} data components!
     */
    public static void onBottleOrBucketSample(PlayerInteractEvent.RightClickItem event) {
        if (event.isCanceled()) {
            return;
        }
        ItemStack held = event.getItemStack();
        boolean isBottle = held.is(Items.GLASS_BOTTLE);
        boolean isBucket = held.is(Items.BUCKET);
        if (!isBottle && !isBucket) {
            return;
        }
        Level level = event.getLevel();
        Player player = event.getEntity();
        BlockHitResult hit = Item.getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        FluidState fs = state.getFluidState();
        if (!state.is(Blocks.WATER) || !fs.isSource()) {
            return;
        }
        if (!level.mayInteract(player, pos)) {
            return;
        }

        SolutionComposition sampled = EarthCoreApi.fluids().sampleWorldFluid(level, pos);
        if (sampled.solutePermille().isEmpty()) {
            return; // Pure freshwater: let vanilla handle untouched
        }

        InteractionHand hand = event.getHand();
        if (level instanceof ServerLevel serverLevel) {
            int volMb = isBottle ? 333 : 1000;
            SolutionComposition extracted = EarthCoreApi.fluids().extractWorldSolutes(serverLevel, pos, volMb);
            ItemStack filled;
            if (isBottle) {
                filled = PotionContents.createItemStack(Items.POTION, Potions.WATER);
                EarthCoreApi.fluids().writeComposition(filled, extracted);
                level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            } else {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 11);
                filled = new ItemStack(Items.WATER_BUCKET);
                EarthCoreApi.fluids().writeComposition(filled, extracted);
                level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
            ItemStack result = ItemUtils.createFilledResult(held, player, filled);
            player.setItemInHand(hand, result);
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    public static EventPriority pickupPriority() {
        return EventPriority.LOW;
    }
}
