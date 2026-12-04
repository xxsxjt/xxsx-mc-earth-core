package com.xxsx.earth.core.forging;

import com.xxsx.earth.core.api.v1.EarthCoreApi;
import com.xxsx.earth.core.component.EarthCoreComponents;
import com.xxsx.earth.core.component.SolutionComposition;
import com.xxsx.earth.core.matter.ItemSubstanceRegistry;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Tactile in-world freeform smithing & metallurgy bridge (zero clunky mandatory GUIs):
 * <ul>
 *   <li>Right-click lit Campfire / Furnace / Blast Furnace / Magma / Lava with a forgeable blank to heat or temper.</li>
 *   <li>Right-click a Vanilla Anvil with an off-hand alloy additive (coal, charcoal, flint, gold, ancient debris,
 *       spirit stone...) to fold custom alloy proportions into the hot blank.</li>
 *   <li>Right-click a Vanilla Anvil with a blank to strike Spine (normal), Edge (sneak), or Tip (sprint / upper face).</li>
 *   <li>Right-click ANY world water block (pond, seawater, diffused Spirit Spring) or lava with a hot blank (>= 950 K)
 *       to plunge-quench directly in that live fluid mixture!</li>
 *   <li>Crafting weapons/tools from a forged blank transfers {@link ForgingState} onto the finished item, and
 *       {@link LivingIncomingDamageEvent} applies real forged attack bonuses and untempered brittleness feedback.</li>
 * </ul>
 */
public final class WorldForgingHooks {

    private WorldForgingHooks() {}

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.isCanceled() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Player player = event.getEntity();
        ItemStack held = event.getItemStack();
        if (held.isEmpty()) {
            return;
        }
        ForgingState existing = held.get(EarthCoreComponents.FORGING_STATE.get());
        boolean forgeableBlank = isForgeableBlank(held);
        if (!forgeableBlank && existing == null) {
            return;
        }

        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);

        // 1. Heating / Tempering on lit heat sources
        int heatTemp = resolveHeatSourceTempK(state);
        if (heatTemp > 0) {
            if (level instanceof ServerLevel serverLevel) {
                ForgingState cur = existing != null ? existing : initialStateFor(held);
                boolean wasTempered = cur.tempered();
                boolean wasQuenched = cur.quenched();
                ForgingState next = EarthCoreApi.forgingCraft().heat(cur, heatTemp, 0.34D);
                applyForgingState(player, event.getHand(), held, next);

                serverLevel.playSound(null, pos, SoundEvents.FIRE_AMBIENT, SoundSource.BLOCKS, 0.7F, 1.15F);
                serverLevel.sendParticles(ParticleTypes.FLAME,
                        pos.getX() + 0.5D, pos.getY() + 0.95D, pos.getZ() + 0.5D,
                        6, 0.18D, 0.12D, 0.18D, 0.015D);

                if (player instanceof ServerPlayer sp) {
                    if (wasQuenched && !wasTempered && next.tempered()) {
                        serverLevel.sendParticles(ParticleTypes.WAX_OFF,
                                pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                                10, 0.25D, 0.2D, 0.25D, 0.03D);
                        sp.sendSystemMessage(Component.translatable(
                                "msg.earth_core.forge.tempered",
                                next.temperatureK(), next.structuralStress()
                        ).withStyle(ChatFormatting.GOLD), true);
                    } else if (wasQuenched && !next.quenched()) {
                        sp.sendSystemMessage(Component.translatable(
                                "msg.earth_core.forge.annealed",
                                next.temperatureK()
                        ).withStyle(ChatFormatting.YELLOW), true);
                    } else {
                        ChatFormatting color = next.isHotForQuench() ? ChatFormatting.RED
                                : (next.isHotForForging() ? ChatFormatting.GOLD : ChatFormatting.YELLOW);
                        sp.sendSystemMessage(Component.translatable(
                                "msg.earth_core.forge.heated",
                                next.temperatureK(),
                                next.isHotForQuench()
                                        ? Component.translatable("msg.earth_core.forge.temp_quench_ready")
                                        : (next.isHotForForging()
                                                ? Component.translatable("msg.earth_core.forge.temp_forge_ready")
                                                : Component.translatable("msg.earth_core.forge.temp_warming"))
                        ).withStyle(color), true);
                    }
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }

        // 2. Vanilla Anvil: Alloy Folding (with off-hand additive) OR Zone-Specific Hammering
        if (isAnvilBlock(state)) {
            ItemStack offhand = player.getOffhandItem();
            Optional<ItemSubstanceRegistry.ItemSubstanceProfile> additiveOpt = lookupAdditive(offhand);
            boolean shouldIntercept = forgeableBlank
                    || additiveOpt.isPresent()
                    || (existing != null && (existing.temperatureK() >= 500 || player.isShiftKeyDown()));
            if (!shouldIntercept) {
                return; // Keep vanilla anvil GUI accessible for cool finished tools!
            }

            if (level instanceof ServerLevel serverLevel) {
                ForgingState cur = existing != null ? existing : initialStateFor(held);
                if (additiveOpt.isPresent()) {
                    ItemSubstanceRegistry.ItemSubstanceProfile addProfile = additiveOpt.get();
                    ForgingCraftEngine.FoldOutcome outcome = EarthCoreApi.forgingCraft().foldAdditive(
                            cur, addProfile.composition(), addProfile.forgeFoldPermille());
                    if (outcome.accepted()) {
                        applyForgingState(player, event.getHand(), held, outcome.nextState());
                        if (!player.getAbilities().instabuild) {
                            offhand.shrink(1);
                        }
                        serverLevel.playSound(null, pos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.85F, 1.15F);
                        serverLevel.sendParticles(ParticleTypes.LAVA,
                                pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                                8, 0.18D, 0.12D, 0.18D, 0.04D);
                        if (player instanceof ServerPlayer sp) {
                            sp.sendSystemMessage(Component.translatable(
                                    "msg.earth_core.forge.folded",
                                    formatTopAlloy(outcome.nextState()),
                                    outcome.nextState().temperatureK()
                            ).withStyle(ChatFormatting.GOLD), true);
                        }
                    } else if (player instanceof ServerPlayer sp) {
                        serverLevel.playSound(null, pos, SoundEvents.ANVIL_LAND, SoundSource.BLOCKS, 0.45F, 1.55F);
                        sp.sendSystemMessage(Component.translatable(outcome.reasonKey(), cur.temperatureK())
                                .withStyle(ChatFormatting.RED), true);
                    }
                } else {
                    StrikeZone zone = pickStrikeZone(player, event.getHitVec());
                    ForgingCraftEngine.StrikeOutcome strike = EarthCoreApi.forgingCraft().strike(cur, zone);
                    applyForgingState(player, event.getHand(), held, strike.nextState());

                    // Pitch rises when metal is cold (realistic acoustic feedback!)
                    float pitch = strike.coldWorked() || strike.crackedUntempered() ? 1.55F
                            : (cur.temperatureK() >= 900 ? 0.82F : 1.12F);
                    serverLevel.playSound(null, pos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.8F, pitch);
                    serverLevel.sendParticles(
                            strike.coldWorked() || strike.crackedUntempered() ? ParticleTypes.CRIT : ParticleTypes.FLAME,
                            pos.getX() + 0.5D, pos.getY() + 1.05D, pos.getZ() + 0.5D,
                            strike.coldWorked() ? 6 : 10, 0.22D, 0.12D, 0.22D, 0.04D);

                    if (player instanceof ServerPlayer sp) {
                        Component zoneName = Component.translatable("msg.earth_core.forge.zone." + zone.id());
                        if (strike.crackedUntempered()) {
                            sp.sendSystemMessage(Component.translatable(
                                    "msg.earth_core.forge.strike_untempered_crack",
                                    zoneName, strike.nextState().structuralStress()
                            ).withStyle(ChatFormatting.RED), true);
                        } else if (strike.coldWorked()) {
                            sp.sendSystemMessage(Component.translatable(
                                    "msg.earth_core.forge.strike_cold",
                                    zoneName, strike.nextState().temperatureK(), strike.nextState().structuralStress()
                            ).withStyle(ChatFormatting.YELLOW), true);
                        } else {
                            sp.sendSystemMessage(Component.translatable(
                                    "msg.earth_core.forge.strike_clean",
                                    zoneName,
                                    strike.nextState().spineStrikes(),
                                    strike.nextState().edgeStrikes(),
                                    strike.nextState().tipStrikes(),
                                    strike.nextState().temperatureK()
                            ).withStyle(ChatFormatting.AQUA), true);
                        }
                    }
                }
            }
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /**
     * Plunge-quench hot workpieces (>= 950 K) directly into ANY world water block
     * (ocean, river, pond, diffused Spirit Spring) or lava!
     */
    public static void onRightClickItemQuench(PlayerInteractEvent.RightClickItem event) {
        if (event.isCanceled() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        ItemStack held = event.getItemStack();
        ForgingState existing = held.get(EarthCoreComponents.FORGING_STATE.get());
        if (existing == null || !existing.isHotForQuench()) {
            return;
        }
        Level level = event.getLevel();
        Player player = event.getEntity();
        BlockHitResult hit = Item.getPlayerPOVHitResult(level, player, ClipContext.Fluid.ANY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            return;
        }
        BlockPos pos = hit.getBlockPos();
        boolean isWater = level.getFluidState(pos).is(FluidTags.WATER);
        boolean isLava = level.getFluidState(pos).is(FluidTags.LAVA);
        if (!isWater && !isLava) {
            return;
        }

        if (level instanceof ServerLevel serverLevel) {
            SolutionComposition medium = isWater
                    ? EarthCoreApi.fluids().sampleWorldFluid(serverLevel, pos)
                    : new SolutionComposition("minecraft:lava", java.util.Map.of(), 1000, 1300);

            ForgingCraftEngine.QuenchOutcome outcome = EarthCoreApi.forgingCraft().quench(existing, medium, isLava);
            applyForgingState(player, event.getHand(), held, outcome.nextState());

            // Mass-conserving trace solute draw when quenching in diffused Spirit Spring / Oil
            if (isWater && (outcome.absorbedSpiritPpm() > 0 || "oil".equals(outcome.mediumId()))) {
                EarthCoreApi.fluids().extractWorldSolutes(serverLevel, pos, 50); // 5% of block solute absorbed
            }

            serverLevel.playSound(null, pos, SoundEvents.LAVA_EXTINGUISH, SoundSource.BLOCKS, 0.95F, 1.1F);
            serverLevel.sendParticles(ParticleTypes.CLOUD,
                    pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D,
                    14, 0.25D, 0.25D, 0.25D, 0.04D);
            if ("liquid_aether".equals(outcome.mediumId()) || "resonant_flux".equals(outcome.mediumId())) {
                serverLevel.sendParticles(ParticleTypes.ENCHANT,
                        pos.getX() + 0.5D, pos.getY() + 1.15D, pos.getZ() + 0.5D,
                        18, 0.35D, 0.35D, 0.35D, 0.08D);
            } else if ("holy_water".equals(outcome.mediumId())) {
                serverLevel.sendParticles(ParticleTypes.END_ROD,
                        pos.getX() + 0.5D, pos.getY() + 1.15D, pos.getZ() + 0.5D,
                        14, 0.30D, 0.35D, 0.30D, 0.05D);
            }

            if (player instanceof ServerPlayer sp) {
                if ("spirit_spring".equals(outcome.mediumId())) {
                    sp.sendSystemMessage(Component.translatable(
                            "msg.earth_core.forge.quenched_spirit",
                            String.format("%.1f", outcome.absorbedSpiritPpm() / 10_000.0D),
                            outcome.nextState().structuralStress()
                    ).withStyle(ChatFormatting.AQUA), true);
                } else {
                    sp.sendSystemMessage(Component.translatable(
                            "msg.earth_core.forge.quenched_medium",
                            Component.translatable("msg.earth_core.forge.medium." + outcome.mediumId()),
                            outcome.nextState().structuralStress()
                    ).withStyle(ChatFormatting.GOLD), true);
                }
            }
        }
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    /**
     * Gentle passive air cooling for hot workpieces carried in the player's hands (every 40 ticks).
     */
    public static void onPlayerTickCooling(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide() || player.tickCount % 40 != 0) {
            return;
        }
        coolSlotIfHot(player.getMainHandItem());
        coolSlotIfHot(player.getOffhandItem());
    }

    private static void coolSlotIfHot(ItemStack stack) {
        if (stack.isEmpty()) return;
        ForgingState st = stack.get(EarthCoreComponents.FORGING_STATE.get());
        if (st != null && st.temperatureK() > ForgingState.AMBIENT_TEMP_K) {
            stack.set(EarthCoreComponents.FORGING_STATE.get(),
                    EarthCoreApi.forgingCraft().cool(st, ForgingState.AMBIENT_TEMP_K, 0.05D));
        }
    }

    /**
     * Transfers the highest-grade {@link ForgingState} from crafting ingredients onto the crafted weapon/tool/implement.
     */
    public static void onItemCrafted(PlayerEvent.ItemCraftedEvent event) {
        ItemStack crafted = event.getCrafting();
        if (crafted.isEmpty() || crafted.get(EarthCoreComponents.FORGING_STATE.get()) != null) {
            return;
        }
        Container inv = event.getInventory();
        ForgingState best = null;
        double bestScore = -1.0D;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack ing = inv.getItem(i);
            if (ing.isEmpty()) continue;
            ForgingState st = ing.get(EarthCoreComponents.FORGING_STATE.get());
            if (st != null) {
                var metrics = EarthCoreApi.forgingCraft().evaluate(st, EarthCoreApi.substances(), EarthCoreApi.matter());
                double score = metrics.attackBonus() + metrics.qiAffinity() + metrics.durabilityMultiplier();
                if (score > bestScore) {
                    bestScore = score;
                    best = st;
                }
            }
        }
        if (best != null) {
            crafted.set(EarthCoreComponents.FORGING_STATE.get(), best.withTemperature(ForgingState.AMBIENT_TEMP_K));
        }
    }

    /**
     * Applies real combat damage bonuses from custom-forged weapons/implements carrying {@link ForgingState},
     * plus authentic brittleness durability chip warnings on untempered/cold-forged flawed blades.
     */
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        Entity attackerEntity = event.getSource().getEntity();
        if (!(attackerEntity instanceof LivingEntity attacker) || attacker.level().isClientSide()) {
            return;
        }
        ItemStack weapon = attacker.getMainHandItem();
        if (weapon.isEmpty()) {
            return;
        }
        ForgingState st = weapon.get(EarthCoreComponents.FORGING_STATE.get());
        if (st == null) {
            return;
        }
        ForgingCraftEngine.BladeMetrics metrics = EarthCoreApi.forgingCraft()
                .evaluate(st, EarthCoreApi.substances(), EarthCoreApi.matter());
        if (metrics.attackBonus() > 0.05F) {
            event.setAmount(event.getAmount() + metrics.attackBonus());
        }
        if (metrics.hasDefectWarning() && weapon.isDamageableItem()
                && attacker.getRandom().nextFloat() < metrics.brittlenessRisk() * 0.45F) {
            weapon.hurtAndBreak(1, attacker, EquipmentSlot.MAINHAND);
            if (attacker instanceof ServerPlayer sp) {
                sp.sendSystemMessage(Component.translatable("msg.earth_core.forge.brittle_chip")
                        .withStyle(ChatFormatting.RED), true);
            }
        }
    }

    private static void applyForgingState(Player player, InteractionHand hand, ItemStack held, ForgingState next) {
        if (held.getCount() <= 1) {
            held.set(EarthCoreComponents.FORGING_STATE.get(), next);
            return;
        }
        ItemStack single = held.copyWithCount(1);
        single.set(EarthCoreComponents.FORGING_STATE.get(), next);
        held.shrink(1);
        if (!player.getInventory().add(single)) {
            player.drop(single, false);
        }
    }

    private static boolean isForgeableBlank(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return EarthCoreApi.itemSubstances().find(id.toString())
                .map(ItemSubstanceRegistry.ItemSubstanceProfile::forgeableBlank)
                .orElse(false);
    }

    private static ForgingState initialStateFor(ItemStack stack) {
        Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return ForgingState.ofAlloy(EarthCoreApi.itemSubstances().defaultPermilleFor(id.toString()));
    }

    private static Optional<ItemSubstanceRegistry.ItemSubstanceProfile> lookupAdditive(ItemStack offhand) {
        if (offhand.isEmpty()) return Optional.empty();
        Identifier id = BuiltInRegistries.ITEM.getKey(offhand.getItem());
        return EarthCoreApi.itemSubstances().find(id.toString())
                .filter(ItemSubstanceRegistry.ItemSubstanceProfile::forgeAlloyAdditive);
    }

    private static StrikeZone pickStrikeZone(Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown()) {
            return StrikeZone.EDGE;
        }
        if (player.isSprinting()) {
            return StrikeZone.TIP;
        }
        double localY = hit.getLocation().y - Math.floor(hit.getLocation().y);
        if (localY > 0.88D && player.getXRot() > 45.0F) {
            return StrikeZone.TIP;
        }
        return StrikeZone.SPINE;
    }

    private static boolean isAnvilBlock(BlockState state) {
        return state.is(Blocks.ANVIL) || state.is(Blocks.CHIPPED_ANVIL) || state.is(Blocks.DAMAGED_ANVIL);
    }

    private static int resolveHeatSourceTempK(BlockState state) {
        if (state.is(Blocks.LAVA) || state.is(Blocks.LAVA_CAULDRON)) return 1750;
        if (state.is(Blocks.MAGMA_BLOCK)) return 1450;
        if (state.is(Blocks.SOUL_CAMPFIRE) && state.getOptionalValue(BlockStateProperties.LIT).orElse(true)) return 1400;
        if (state.is(Blocks.CAMPFIRE) && state.getOptionalValue(BlockStateProperties.LIT).orElse(true)) return 1150;
        if (state.is(Blocks.BLAST_FURNACE) && state.getOptionalValue(BlockStateProperties.LIT).orElse(false)) return 1500;
        if (state.is(Blocks.FURNACE) && state.getOptionalValue(BlockStateProperties.LIT).orElse(false)) return 1250;
        if (state.is(Blocks.FIRE) || state.is(Blocks.SOUL_FIRE)) return 1300;
        return 0;
    }

    private static String formatTopAlloy(ForgingState state) {
        StringBuilder sb = new StringBuilder();
        int shown = 0;
        for (var e : state.alloyPermille().entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue(), a.getValue())).toList()) {
            if (shown >= 3) break;
            if (shown > 0) sb.append(" · ");
            String shortName = e.getKey().contains(":") ? e.getKey().substring(e.getKey().indexOf(':') + 1) : e.getKey();
            sb.append(shortName).append(' ').append(String.format("%.1f%%", e.getValue() / 10.0D));
            shown++;
        }
        return sb.toString();
    }
}
