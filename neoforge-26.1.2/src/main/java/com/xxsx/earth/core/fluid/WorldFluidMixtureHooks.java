package com.xxsx.earth.core.fluid;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.api.v1.FluidMixtureApi;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import com.xxsx.earth.core.matter.MatterMixtureEngine;
import com.xxsx.earth.core.matter.SubstanceSpec;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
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
            if (serverLevel.getGameTime() % 10L == 0L && !serverLevel.players().isEmpty()) {
                tickWorldItemDissolution(serverLevel);
            }
        }
    }

    /**
     * Scans water-submerged dropped items near players and dissolves soluble items
     * (e.g. Redstone, Glowstone, Sugar, Xuanxue Spirit Stones/Herbs) into the 3D fluid field
     * respecting solubility ceilings via {@link MatterMixtureEngine#computeDissolution}.
     */
    private static void tickWorldItemDissolution(ServerLevel level) {
        Set<Integer> visited = new HashSet<>();
        int dissolvedCount = 0;
        for (ServerPlayer player : level.players()) {
            if (dissolvedCount >= 16) {
                break;
            }
            AABB box = player.getBoundingBox().inflate(24.0D);
            List<ItemEntity> items = level.getEntitiesOfClass(ItemEntity.class, box,
                    e -> e.isAlive() && e.getAge() >= 8 && !e.getItem().isEmpty());
            for (ItemEntity itemEntity : items) {
                if (dissolvedCount >= 16) {
                    break;
                }
                if (!visited.add(itemEntity.getId())) {
                    continue;
                }
                BlockPos pos = itemEntity.blockPosition();
                if (!WorldFluidMixtureData.isMiscibleWaterCell(level, pos.getX(), pos.getY(), pos.getZ())) {
                    continue;
                }
                ItemStack stack = itemEntity.getItem();
                Identifier itemId = BuiltInRegistries.ITEM.getKey(stack.getItem());
                Optional<ItemSubstanceRegistry.ItemSubstanceProfile> profOpt =
                        EarthCoreApi.itemSubstances().find(itemId.toString());
                if (profOpt.isEmpty() || !profOpt.get().isWaterSoluble()) {
                    continue;
                }
                ItemSubstanceRegistry.ItemSubstanceProfile profile = profOpt.get();
                String soluteId = profile.primarySoluteId();
                FluidCellMixture sparse = WorldFluidMixtureData.get(level).getSparse(pos);
                int currentPpm = sparse.ppmOf(soluteId);
                // Convert per-item dissolve ppm into equivalent solid mass (mg) for 1000 mB water cell
                long equivalentMg = profile.dissolvePpmPerItem();
                MatterMixtureEngine.DissolutionResult res = EarthCoreApi.matter().computeWholeItemDissolution(
                        soluteId, equivalentMg, currentPpm, 1000);
                if (res.remainingSolidMg() > 0L || res.dissolvedMicroUnits() <= 0) {
                    continue; // Preserve whole solid item when cell lacks full headroom
                }
                EarthCoreApi.fluids().injectSolute(level, pos, soluteId, res.dissolvedMicroUnits(), sparse.temperatureK());
                stack.shrink(1);
                if (stack.isEmpty()) {
                    itemEntity.discard();
                } else {
                    itemEntity.setItem(stack);
                }
                SubstanceSpec spec = EarthCoreApi.substances().getOrDefaultAqueous(soluteId);
                level.sendParticles(
                        new DustParticleOptions(spec.tintRgb(), 1.0F),
                        itemEntity.getX(), itemEntity.getY() + 0.25D, itemEntity.getZ(),
                        8, 0.20D, 0.15D, 0.20D, 0.02D
                );
                level.playSound(null, pos, SoundEvents.BUBBLE_COLUMN_UPWARDS_AMBIENT, SoundSource.BLOCKS, 0.6F, 1.25F);
                dissolvedCount++;
            }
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
