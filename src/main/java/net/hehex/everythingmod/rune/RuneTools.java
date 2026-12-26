package net.hehex.everythingmod.rune;

import it.unimi.dsi.fastutil.objects.Object2IntMap;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.hehex.everythingmod.EverythingMod;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Runy narzędzi: Excavation (kilof/łopata), Lumber (siekiera), Harvest (motyka).
 * Działają po zniszczeniu bloku. XP = zniszczone bloki / pnie / dojrzałe plony.
 *
 * Efekty obszarowe (3x3, ścinanie drzewa) można wyłączyć, kucając.
 */
public final class RuneTools {

    private RuneTools() {
    }

    private static final int MAX_TREE_LOGS = 64;

    private static final TagKey<Block> ORES = TagKey.create(
            Registries.BLOCK,
            Identifier.fromNamespaceAndPath(EverythingMod.MOD_ID, "rune_ores")
    );

    /** Trwa niszczenie obszarowe - kolejne bloki nie uruchamiają następnego obszaru. */
    private static boolean chaining = false;

    public static void initialize() {
        PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
            if (world instanceof ServerLevel level && player instanceof ServerPlayer serverPlayer) {
                onBreak(level, serverPlayer, pos, state, blockEntity);
            }
        });
    }

    private static void onBreak(
            ServerLevel level,
            ServerPlayer player,
            BlockPos pos,
            BlockState state,
            BlockEntity blockEntity
    ) {
        ItemStack tool = player.getMainHandItem();

        if (Runes.has(tool, RuneType.EXCAVATION)) {
            excavate(level, player, tool, pos, state, blockEntity);
        } else if (Runes.has(tool, RuneType.LUMBER)) {
            lumber(level, player, tool, pos, state);
        } else if (Runes.has(tool, RuneType.HARVEST)) {
            harvest(level, player, tool, pos, state);
        }
    }

    // ==========================================
    // EXCAVATION
    // ==========================================

    private static void excavate(ServerLevel level, ServerPlayer player, ItemStack tool,
                                 BlockPos pos, BlockState state, BlockEntity blockEntity) {

        // Tylko bloki, do których to narzędzie się nadaje.
        if (!tool.isCorrectToolForDrops(state)) {
            return;
        }

        boolean ore = state.is(ORES);

        // Silk Touch wykluczony: inaczej dałoby się w kółko kopać tę samą rudę.
        if (ore && !hasSilkTouch(tool)
                && player.getRandom().nextDouble() < RuneStats.doubleOreChance(tool)) {
            Block.dropResources(state, level, pos, blockEntity, player, tool);
        }

        boolean area = RuneStats.areaMining(tool);
        float hardness = state.getDestroySpeed(level, pos);

        RuneCombat.gainXp(player, tool, RuneType.EXCAVATION, ore ? 5.0F : 1.0F);

        if (area && !chaining && !player.isShiftKeyDown()) {
            mineArea(level, player, tool, pos, hardness);
        }
    }

    /** 3x3 w płaszczyźnie prostopadłej do kierunku patrzenia. */
    private static void mineArea(ServerLevel level, ServerPlayer player, ItemStack tool,
                                 BlockPos center, float centerHardness) {

        boolean horizontal = Math.abs(player.getXRot()) > 45.0F;
        boolean facingX = player.getDirection().getAxis() == Direction.Axis.X;

        chaining = true;

        try {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if ((a == 0 && b == 0) || tool.isEmpty()) {
                        continue;
                    }

                    BlockPos target;

                    if (horizontal) {
                        target = center.offset(a, 0, b);
                    } else if (facingX) {
                        target = center.offset(0, b, a);
                    } else {
                        target = center.offset(a, b, 0);
                    }

                    BlockState other = level.getBlockState(target);

                    if (other.isAir() || !tool.isCorrectToolForDrops(other)) {
                        continue;
                    }

                    float hardness = other.getDestroySpeed(level, target);

                    // Bez bedrocka i bez dużo twardszych bloków (np. obsydian przy kamieniu).
                    if (hardness < 0.0F || hardness > centerHardness + 2.0F) {
                        continue;
                    }

                    player.gameMode.destroyBlock(target);
                }
            }
        } finally {
            chaining = false;
        }
    }

    // ==========================================
    // LUMBER
    // ==========================================

    private static void lumber(ServerLevel level, ServerPlayer player, ItemStack tool,
                               BlockPos pos, BlockState state) {

        if (!state.is(BlockTags.LOGS)) {
            return;
        }

        // Od 5. poziomu: szansa, że siekiera nie straci wytrzymałości.
        if (tool.getDamageValue() > 0
                && player.getRandom().nextDouble() < RuneStats.saveDurabilityChance(tool)) {
            tool.setDamageValue(tool.getDamageValue() - 1);
        }

        boolean fell = RuneStats.treeFelling(tool);

        RuneCombat.gainXp(player, tool, RuneType.LUMBER, 1.0F);

        if (fell && !chaining && !player.isShiftKeyDown()) {
            fellTree(level, player, tool, pos);
        }
    }

    /** Ścina połączone pnie (od tego miejsca w górę). Wymaga liści, żeby nie rozbierać domów. */
    private static void fellTree(ServerLevel level, ServerPlayer player, ItemStack tool, BlockPos start) {

        List<BlockPos> logs = new ArrayList<>();
        Set<BlockPos> visited = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        boolean hasLeaves = false;

        queue.add(start);
        visited.add(start);

        while (!queue.isEmpty() && logs.size() < MAX_TREE_LOGS) {
            BlockPos current = queue.poll();

            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = 0; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos next = current.offset(dx, dy, dz);

                        if (!visited.add(next)) {
                            continue;
                        }

                        BlockState other = level.getBlockState(next);

                        if (other.is(BlockTags.LEAVES)) {
                            hasLeaves = true;
                        } else if (other.is(BlockTags.LOGS)) {
                            logs.add(next);
                            queue.add(next);
                        }
                    }
                }
            }
        }

        if (!hasLeaves) {
            return;
        }

        chaining = true;

        try {
            for (BlockPos log : logs) {
                if (player.getMainHandItem() != tool || tool.isEmpty()) {
                    break;
                }
                player.gameMode.destroyBlock(log);
            }
        } finally {
            chaining = false;
        }
    }

    // ==========================================
    // HARVEST
    // ==========================================

    private static boolean isMature(BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) {
            return crop.isMaxAge(state);
        }
        return state.is(Blocks.NETHER_WART) && state.getValue(NetherWartBlock.AGE) >= 3;
    }

    private static void harvest(ServerLevel level, ServerPlayer player, ItemStack tool,
                                BlockPos pos, BlockState state) {

        if (!isMature(state)) {
            return;
        }

        if (player.getRandom().nextDouble() < RuneStats.extraCropChance(tool)) {
            Block.dropResources(state, level, pos, null, player, tool);
        }

        replant(level, pos, state, RuneStats.fastRegrowth(tool));

        boolean area = RuneStats.areaHarvest(tool);

        RuneCombat.gainXp(player, tool, RuneType.HARVEST, 1.0F);

        if (area && !chaining && !player.isShiftKeyDown()) {
            chaining = true;

            try {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        BlockPos other = pos.offset(dx, 0, dz);

                        if ((dx != 0 || dz != 0) && isMature(level.getBlockState(other))) {
                            player.gameMode.destroyBlock(other);
                        }
                    }
                }
            } finally {
                chaining = false;
            }
        }
    }

    /** Sadzi ten sam plon od nowa (na 10. poziomie od razu trochę podrośnięty). */
    private static void replant(ServerLevel level, BlockPos pos, BlockState state, boolean fast) {
        BlockState replanted = null;

        if (state.getBlock() instanceof CropBlock crop) {
            replanted = crop.getStateForAge(fast ? 2 : 0);
        } else if (state.is(Blocks.NETHER_WART)) {
            replanted = Blocks.NETHER_WART.defaultBlockState().setValue(NetherWartBlock.AGE, fast ? 1 : 0);
        }

        if (replanted != null
                && level.getBlockState(pos).isAir()
                && replanted.canSurvive(level, pos)) {
            level.setBlock(pos, replanted, 3);
        }
    }

    private static boolean hasSilkTouch(ItemStack stack) {
        ItemEnchantments enchantments = stack.get(DataComponents.ENCHANTMENTS);

        if (enchantments == null) {
            return false;
        }

        for (Object2IntMap.Entry<Holder<Enchantment>> entry : enchantments.entrySet()) {
            if (entry.getKey().is(Enchantments.SILK_TOUCH)) {
                return true;
            }
        }

        return false;
    }
}
