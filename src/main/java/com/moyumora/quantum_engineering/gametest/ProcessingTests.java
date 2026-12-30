package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.*;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.menu.HarvestMenu;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import com.moyumora.quantum_engineering.registry.ModBlockEntities;
import com.moyumora.quantum_engineering.registry.ModComponents;
import com.moyumora.quantum_engineering.registry.ModSounds;
import com.moyumora.quantum_engineering.well.WellLevels;
import com.moyumora.quantum_engineering.well.WellType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.PlayLevelSoundEvent;

import java.util.ArrayList;
import java.util.function.Consumer;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class ProcessingTests {
    private static ItemStack fuel(int x, int y, int z) {
        var stack = new ItemStack(ModItems.HARMONIC_EXCITED.get());
        stack.set(ModComponents.levels(WellType.HARMONIC), new WellLevels(x, y, z));
        return stack;
    }

    private static ItemStack atomic(int n) {
        var stack = new ItemStack(ModItems.ATOMIC_EXCITED.get());
        stack.set(ModComponents.levels(WellType.ATOMIC), new WellLevels(n, 0, 0));
        return stack;
    }

    // Drive the actual block ticker synchronously so both sides of each timing boundary are tested.
    private static void advance(ServerLevel server, ProcessingEntity entity, int ticks) {
        var pos = entity.getBlockPos();
        var state = entity.getBlockState();
        if (entity instanceof RandomAcceleratorEntity accelerator) {
            var ticker = state.getTicker(server, ModBlockEntities.ACCELERATOR.get());
            for (int i = 0; i < ticks; i++) ticker.tick(server, pos, entity.getBlockState(), accelerator);
        } else {
            var ticker = state.getTicker(server, ModBlockEntities.HARVEST.get());
            for (int i = 0; i < ticks; i++) ticker.tick(server, pos, entity.getBlockState(), (HarvestEnchanterEntity) entity);
        }
    }

    @GameTest(template = "empty")
    public static void randomAcceleration(GameTestHelper h) {
        var server = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 3, 4));
        var target = p.west();
        var litOre = Blocks.REDSTONE_ORE.defaultBlockState().setValue(BlockStateProperties.LIT, true);
        server.setBlockAndUpdate(p, ModBlocks.ACCELERATOR.get().defaultBlockState());
        var machine = (RandomAcceleratorEntity) server.getBlockEntity(p);
        machine.setItem(0, atomic(100));
        machine.setItem(1, fuel(1, 25, 2));
        machine.setItem(2, new ItemStack(ModItems.EXCITED.get()));
        advance(server, machine, 4);
        h.assertTrue(machine.charge() == 2 && machine.progress() == 0 && machine.getItem(2).isEmpty()
                && !machine.getItem(1).isEmpty(), "Unusable target consumed charge or oversized item");
        server.setBlockAndUpdate(target, litOre);
        server.setBlockAndUpdate(p.east(), litOre);
        advance(server, machine, 19);
        h.assertTrue(server.getBlockState(target) == litOre && machine.progress() == 19 && machine.duration() == 20,
                "Level 100 did not wait a second");
        advance(server, machine, 1);
        h.assertTrue(server.getBlockState(target).is(Blocks.REDSTONE_ORE)
                && !server.getBlockState(target).getValue(BlockStateProperties.LIT)
                && server.getBlockState(p.east()) == litOre, "Wrong random tick target");
        server.setBlockAndUpdate(target, litOre);
        advance(server, machine, 1);
        h.assertTrue(machine.activeLevel() == 5 && machine.charge() == 3 && machine.isEmpty(), "Failed FIFO refill");
        var saved = machine.saveWithFullMetadata(server.registryAccess());
        server.removeBlock(p, false);
        server.setBlockAndUpdate(p, ModBlocks.ACCELERATOR.get().defaultBlockState());
        machine = (RandomAcceleratorEntity) server.getBlockEntity(p);
        machine.loadWithComponents(saved, server.registryAccess());
        h.assertTrue(machine.activeLevel() == 5 && machine.progress() == 1 && machine.duration() == 384,
                "Active charge lost during reload");
        advance(server, machine, 383);
        for (int n : new int[]{1, 25, 2}) {
            server.setBlockAndUpdate(target, litOre);
            advance(server, machine, 1);
            int expected = switch (n) { case 1 -> 400; case 25 -> 307; default -> 396; };
            h.assertTrue(machine.activeLevel() == n && machine.duration() == expected, "Lost cached level " + n);
            advance(server, machine, expected - 1);
            h.assertTrue(!server.getBlockState(target).getValue(BlockStateProperties.LIT), "Did not trigger random tick");
        }
        h.assertTrue(machine.charge() == 0 && machine.progress() == 0, "Leftover work");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void acceleratorSoundOnRandomTick(GameTestHelper h) {
        var server = h.getLevel();
        var pos = h.absolutePos(new BlockPos(5, 3, 4));
        server.setBlockAndUpdate(pos, ModBlocks.ACCELERATOR.get().defaultBlockState());
        var machine = (RandomAcceleratorEntity) server.getBlockEntity(pos);
        machine.setItem(0, atomic(100).copyWithCount(2));
        var volumes = new ArrayList<Float>();
        Consumer<PlayLevelSoundEvent.AtPosition> listen = event -> {
            if (event.getLevel() == server && pos.equals(BlockPos.containing(event.getPosition()))
                    && event.getSound().value() == ModSounds.ACCELERATOR.get()) volumes.add(event.getNewVolume());
        };
        NeoForge.EVENT_BUS.addListener(PlayLevelSoundEvent.AtPosition.class, listen);
        try {
            var target = pos.west();
            var ore = Blocks.REDSTONE_ORE.defaultBlockState().setValue(BlockStateProperties.LIT, true);
            server.setBlockAndUpdate(target, ore);
            advance(server, machine, 19);
            h.assertTrue(volumes.isEmpty(), "Sound during countdown");
            advance(server, machine, 1);
            h.assertTrue(volumes.size() == 1 && !server.getBlockState(target).getValue(BlockStateProperties.LIT),
                    "Expected exactly one sound on random tick");
            advance(server, machine, 40);
            h.assertTrue(volumes.size() == 1, "Sound while paused");
            server.setBlockAndUpdate(pos, machine.getBlockState().setValue(ModSounds.MUFFLED, true));
            server.setBlockAndUpdate(target, ore);
            advance(server, machine, 20);
            h.assertTrue(volumes.size() == 2 && volumes.get(1) == volumes.get(0) * ModSounds.MUFFLED_VOLUME,
                    "Wrong taped sound");
        } finally {
            NeoForge.EVENT_BUS.unregister(listen);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void continuousProcessing(GameTestHelper h) {
        var server = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 3, 4));
        server.setBlockAndUpdate(p, ModBlocks.ACCELERATOR.get().defaultBlockState());
        var m = (RandomAcceleratorEntity) server.getBlockEntity(p);
        m.setItem(0, atomic(100).copyWithCount(4));
        advance(server, m, 1);
        h.assertTrue(m.getBlockState().getValue(RandomAcceleratorBlock.CHARGE) == 3
                && !m.getBlockState().getValue(BlockStateProperties.LIT), "Idle meter or working state");
        server.setBlockAndUpdate(p.west(), Blocks.GRASS_BLOCK.defaultBlockState());
        for (int i = 1; i <= 45; i++) {
            advance(server, m, 1);
            h.assertTrue(m.getBlockState().getValue(BlockStateProperties.LIT)
                    && m.getBlockState().getValue(RandomAcceleratorBlock.CHARGE) == m.charge(), "Flicker at tick " + i);
        }
        server.removeBlock(p.west(), false);
        advance(server, m, 4);
        h.assertTrue(!m.getBlockState().getValue(BlockStateProperties.LIT) && m.progress() == 5 && m.charge() == 1,
                "Paused target did not stop sound or preserve charge");
        server.setBlockAndUpdate(p.west(), Blocks.GRASS_BLOCK.defaultBlockState());
        advance(server, m, 36);
        h.assertTrue(!m.getBlockState().getValue(BlockStateProperties.LIT) && m.progress() == 0 && m.charge() == 0,
                "Accelerator still active after final charge");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void rotatedAcceleration(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 3, 4));
        var block = ModBlocks.ACCELERATOR.get();
        var state = block.turnWithWrench(block.defaultBlockState(), Direction.NORTH);
        var target = RandomAcceleratorEntity.target(state, p);
        h.assertTrue(target.getY() != p.getY(), "Wrench did not rotate working face");
        level.setBlockAndUpdate(p, state);
        level.setBlockAndUpdate(target, Blocks.REDSTONE_ORE.defaultBlockState().setValue(BlockStateProperties.LIT, true));
        var m = (RandomAcceleratorEntity) level.getBlockEntity(p);
        m.setItem(0, atomic(100));
        h.runAfterDelay(23, () -> {
            h.assertTrue(!level.getBlockState(target).getValue(BlockStateProperties.LIT) && m.isEmpty(), "Actual ticker failed");
            h.succeed();
        });
    }

    private static HarvestEnchanterEntity table(GameTestHelper h) {
        var p = h.absolutePos(new BlockPos(5, 3, 4));
        h.getLevel().setBlockAndUpdate(p, ModBlocks.HARVEST.get().defaultBlockState());
        return (HarvestEnchanterEntity) h.getLevel().getBlockEntity(p);
    }

    @GameTest(template = "empty")
    public static void harvestTimingAndLevels(GameTestHelper h) {
        var server = h.getLevel();
        var table = table(h);
        var lookup = server.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var fortune = lookup.getHolderOrThrow(Enchantments.FORTUNE);
        var looting = lookup.getHolderOrThrow(Enchantments.LOOTING);
        var unbreaking = lookup.getHolderOrThrow(Enchantments.UNBREAKING);
        var pick = new ItemStack(Items.DIAMOND_PICKAXE);
        pick.enchant(unbreaking, 2);
        pick.enchant(fortune, 1);
        pick.setDamageValue(37);
        table.setItem(0, pick);
        table.setItem(1, fuel(1, 24, 7).copyWithCount(2));
        advance(server, table, 10);
        h.assertTrue(table.progress() == 0 && table.select(fortune), "Must wait for a selection");
        advance(server, table, 199);
        h.assertTrue(table.getItem(2).isEmpty() && table.getItem(1).getCount() == 2 && table.progress() == 199,
                "Early consumption");
        advance(server, table, 1);
        var tool = table.getItem(2);
        h.assertTrue(tool.getEnchantmentLevel(fortune) == 5 && tool.getEnchantmentLevel(unbreaking) == 2
                && tool.getDamageValue() == 37 && table.getItem(0).isEmpty() && table.getItem(1).getCount() == 1,
                "Wrong maximum axis, cost or item components");
        var sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(looting, 1);
        table.setItem(0, sword);
        table.setItem(1, atomic(100));
        advance(server, table, 205);
        h.assertTrue(table.getItem(2) == tool && !table.getItem(1).isEmpty(), "Overwrote occupied output");
        table.removeItem(2, 1);
        h.assertTrue(table.select(looting), "Could not select looting");
        advance(server, table, 200);
        h.assertTrue(table.getItem(2).getEnchantmentLevel(looting) == 10 && table.getItem(1).isEmpty(), "Looting cap");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void selectHarvestUpgrade(GameTestHelper h) {
        var server = h.getLevel();
        var table = table(h);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(table.getBlockPos().getCenter());
        var menu = new HarvestMenu(5, player.getInventory(), table);
        var lookup = server.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        var power = lookup.getHolderOrThrow(Enchantments.POWER);
        var unbreaking = lookup.getHolderOrThrow(Enchantments.UNBREAKING);
        var infinity = lookup.getHolderOrThrow(Enchantments.INFINITY);
        var mending = lookup.getHolderOrThrow(Enchantments.MENDING);
        var bow = new ItemStack(Items.BOW);
        bow.enchant(power, 5);
        bow.enchant(unbreaking, 2);
        bow.enchant(infinity, 1);
        table.setItem(0, bow);
        table.setItem(1, fuel(3, 4, 20));
        h.assertTrue(!menu.clickMenuButton(player, menu.buttonId(power)) && !menu.clickMenuButton(player, menu.buttonId(infinity))
                && !menu.clickMenuButton(player, menu.buttonId(lookup.getHolderOrThrow(Enchantments.PUNCH)))
                && !menu.clickMenuButton(player, -1) && !menu.clickMenuButton(player, Integer.MAX_VALUE),
                "Equal, fixed, missing or invalid upgrade accepted");
        h.assertTrue(menu.clickMenuButton(player, menu.buttonId(unbreaking)) && menu.selected(unbreaking),
                "Could not select a lower enchantment alongside a maxed one");
        advance(server, table, 90);
        table.setItem(1, fuel(25, 2, 1));
        h.assertTrue(menu.clickMenuButton(player, menu.buttonId(power)) && table.progress() == 0, "Changing selection kept progress");
        advance(server, table, 70);
        var tag = table.saveWithFullMetadata(server.registryAccess());
        var p = table.getBlockPos();
        table.clearContent();
        server.removeBlock(p, false);
        table = table(h);
        table.loadWithComponents(tag, server.registryAccess());
        h.assertTrue(table.progress() == 70 && table.selected().equals(power), "Selection did not survive reload");
        advance(server, table, 130);
        var output = table.getItem(2);
        h.assertTrue(output.getEnchantmentLevel(power) == 6 && output.getEnchantmentLevel(unbreaking) == 2
                && output.getEnchantmentLevel(infinity) == 1 && table.selected() == null, "Wrong upgrade or stale selection");
        table.removeItem(2, 1);
        var rod = new ItemStack(Items.FISHING_ROD);
        rod.enchant(mending, 1);
        rod.enchant(unbreaking, 3);
        table.setItem(0, rod);
        table.setItem(1, atomic(45));
        h.assertTrue(!table.select(mending) && table.select(unbreaking), "Fixed level rules");
        advance(server, table, 100);
        table.setItem(0, bow);
        advance(server, table, 200);
        h.assertTrue(table.getItem(2).isEmpty() && table.selected() == null && !table.getItem(1).isEmpty(),
                "Replaced tool inherited a selection");
        h.assertTrue(HarvestEnchanterEntity.targetLevel(atomic(44)) == 9
                && HarvestEnchanterEntity.targetLevel(atomic(45)) == 10, "Level 10 boundary");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void harvestGuards(GameTestHelper h) {
        var server = h.getLevel();
        var table = table(h);
        var player = h.makeMockPlayer(GameType.SURVIVAL);
        var menu = new HarvestMenu(5, player.getInventory(), table);
        var pick = new ItemStack(Items.IRON_PICKAXE);
        h.assertTrue(menu.slots.size() == 39 && menu.getSlot(0).mayPlace(pick)
                && !menu.getSlot(0).mayPlace(fuel(5, 0, 0)) && !menu.getSlot(2).mayPlace(pick)
                && !menu.getSlot(1).mayPlace(new ItemStack(ModItems.QUANTUM_OBJECT.get())), "Slot restrictions");
        player.getInventory().setItem(9, pick);
        player.getInventory().setItem(10, fuel(2, 0, 0));
        menu.quickMoveStack(player, 3);
        menu.quickMoveStack(player, 4);
        h.assertTrue(!table.getItem(0).isEmpty() && !table.getItem(1).isEmpty(), "Shift-click routing failed");
        advance(server, table, 201);
        h.assertTrue(table.progress() == 0 && !table.getItem(1).isEmpty(), "Zero level upgraded tool");
        var lookup = server.registryAccess().registryOrThrow(Registries.ENCHANTMENT);
        pick = table.getItem(0).copy();
        pick.enchant(lookup.getHolderOrThrow(Enchantments.FORTUNE), 3);
        table.setItem(0, pick);
        table.setItem(1, fuel(7, 0, 0));
        h.assertTrue(!table.select(lookup.getHolderOrThrow(Enchantments.FORTUNE)), "Offered downgrade");
        advance(server, table, 201);
        h.assertTrue(table.getItem(2).isEmpty() && !table.getItem(1).isEmpty(), "Downgraded item");
        var silk = new ItemStack(Items.IRON_PICKAXE);
        silk.enchant(lookup.getHolderOrThrow(Enchantments.SILK_TOUCH), 1);
        table.setItem(0, silk);
        table.setItem(1, fuel(25, 0, 0));
        h.assertTrue(!table.select(lookup.getHolderOrThrow(Enchantments.SILK_TOUCH)), "Upgraded single-level enchantment");
        advance(server, table, 201);
        h.assertTrue(table.getItem(2).isEmpty() && !table.getItem(1).isEmpty(), "Ignored silk touch");
        var shovel = new ItemStack(Items.DIAMOND_SHOVEL);
        var efficiency = lookup.getHolderOrThrow(Enchantments.EFFICIENCY);
        shovel.enchant(efficiency, 1);
        table.setItem(0, shovel);
        h.assertTrue(table.select(efficiency), "Efficiency not selectable");
        advance(server, table, 150);
        table.removeItem(1, 1);
        advance(server, table, 60);
        h.assertTrue(table.progress() == 0 && table.getItem(2).isEmpty(), "Removal did not interrupt work");
        h.succeed();
    }
}
