package com.moyumora.quantum_engineering.gametest;

import com.moyumora.quantum_engineering.QuantumEngineering;
import com.moyumora.quantum_engineering.block.PipeBlock;
import com.moyumora.quantum_engineering.item.ModItems;
import com.moyumora.quantum_engineering.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(QuantumEngineering.MODID)
@PrefixGameTestTemplate(false)
public final class ParadoxTntTests {
    private static ItemStack craft(GameTestHelper h, Item... grid) {
        var level = h.getLevel();
        var input = CraftingInput.of(3, 3, List.of(grid).stream().map(ItemStack::new).toList());
        return level.getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, level)
                .map(recipe -> recipe.value().assemble(input, level.registryAccess())).orElse(ItemStack.EMPTY);
    }

    @GameTest(template = "empty")
    public static void calculatorAndMetalStorage(GameTestHelper h) {
        var i = ModItems.CRYOGENIC_METAL_INGOT.get();
        var e = Items.AIR;
        var q = Items.QUARTZ;
        var block = craft(h, i,i,i, i,i,i, i,i,i);
        h.assertTrue(block.is(ModItems.CRYOGENIC_METAL_BLOCK.get()) && block.getCount() == 1, "Compress nine ingots");
        var ingots = craft(h, e,e,e, e,block.getItem(),e, e,e,e);
        h.assertTrue(ingots.is(i) && ingots.getCount() == 9, "Recover nine ingots");
        for (var source : List.of(ModItems.QUANTUM_OBJECT, ModItems.EXCITED, ModItems.HARMONIC_EXCITED, ModItems.ATOMIC_EXCITED)) {
            var result = craft(h, e,e,e, e,Items.REDSTONE,source.get(), e,q,q);
            h.assertTrue(result.is(ModItems.QUANTUM_CALCULATOR.get()), "Calculator input " + source.getId());
        }
        h.assertTrue(craft(h, Items.REDSTONE,i,e, q,q,e, e,e,e).isEmpty(), "Only quantum objects are valid");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void transitionCoreMachines(GameTestHelper h) {
        var a = ModItems.FRAME.get();
        var c = ModItems.TRANSITION_CORE.get();
        for (var b : List.of(ModItems.EXCITED.get(), ModItems.HARMONIC_EXCITED.get(),
                ModItems.ATOMIC_EXCITED.get(), ModItems.QUANTUM_OBJECT.get())) {
            boolean excited = b != ModItems.QUANTUM_OBJECT.get();
            h.assertTrue(craft(h, a,a,a, a,b,a, a,c,a).is(ModItems.BLOCK_PLACER.get()) == excited, "Placer recipe " + b);
            h.assertTrue(craft(h, a,c,a, c,b,c, a,Items.ENCHANTING_TABLE,a).is(ModItems.HARVEST.get()) == excited,
                    "Enchanter recipe " + b);
            h.assertTrue(craft(h, c,a,c, a,b,a, c,Items.CLOCK,c).is(ModItems.ACCELERATOR.get()) == excited,
                    "Accelerator recipe " + b);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void machineRecipesAndTools(GameTestHelper h) {
        Item f = ModItems.FRAME.get(), i = Items.IRON_INGOT, r = Items.REDSTONE;
        Item a = Items.ACACIA_PLANKS, b = Items.BIRCH_PLANKS;
        h.assertTrue(craft(h, a,r,b, b,i,a, f,f,f).is(ModItems.ROLLER.get()), "Mixed plank roller");
        h.assertTrue(craft(h, f,i,f, f,i,f, r,i,r).is(ModItems.STEPPER_MOTOR.get()), "Motor recipe");
        Item wall = ModItems.POTENTIAL_BARRIER_WALL.get(), torch = Items.REDSTONE_TORCH;
        Item e = Items.AIR, chest = Items.CHEST;
        for (var result : List.of(craft(h, wall,chest,e, e,e,e, e,e,e), craft(h, chest,e,e, e,e,e, e,e,wall))) {
            h.assertTrue(result.is(ModItems.INTERFACE.get()) && result.getCount() == 1, "Shapeless logistics interface recipe");
        }
        Item quartz = Items.QUARTZ, stone = Items.STONE;
        for (var quantum : List.of(ModItems.QUANTUM_OBJECT, ModItems.EXCITED, ModItems.HARMONIC_EXCITED, ModItems.ATOMIC_EXCITED)) {
            h.assertTrue(craft(h, wall,wall,wall, f,quantum.get(),f, wall,f,wall).is(ModItems.EXCITER.get()),
                    "Exciter recipe " + quantum);
            h.assertTrue(craft(h, f,f,f, quantum.get(),r,ModItems.QUANTUM_OBJECT.get(), f,f,f).is(ModItems.TRANSFER.get()),
                    "Mixed quantum objects in transfer recipe " + quantum);
            var pulse = craft(h, torch,torch,torch, quartz,quantum.get(),quartz, stone,stone,stone);
            h.assertTrue(pulse.is(ModItems.PULSE_GENERATOR.get()) && pulse.getCount() == 1, "Pulse recipe " + quantum);
        }
        h.assertTrue(craft(h, f,f,f, Items.ENDER_PEARL,r,Items.ENDER_PEARL, f,f,f).isEmpty(), "Old pearl recipe still active");
        h.assertTrue(craft(h, wall,wall,wall, i,ModItems.QUANTUM_OBJECT.get(),i, wall,i,wall).isEmpty(), "Old ingot recipe still active");
        var blocks = new ArrayList<Block>(List.of(ModBlocks.POTENTIAL_BARRIER_WALL.get(), ModBlocks.BARRIER_GLASS.get(),
                ModBlocks.EXCITER.get(), ModBlocks.HARMONIC_EXCITER.get(), ModBlocks.ATOMIC_EXCITER.get(),
                ModBlocks.WELL_1D.get(), ModBlocks.WELL_2D.get(), ModBlocks.WELL_3D.get(), ModBlocks.PROBABILITY.get(), ModBlocks.TRANSFER.get()));
        ModBlocks.COLORED_GLASS.values().forEach(glass -> blocks.add(glass.get()));
        for (Block block : blocks) {
            var state = block.defaultBlockState();
            h.assertTrue(state.requiresCorrectToolForDrops() && !new ItemStack(Items.WOODEN_PICKAXE).isCorrectToolForDrops(state)
                    && new ItemStack(Items.STONE_PICKAXE).isCorrectToolForDrops(state), "Wrong tool tier for " + block);
        }
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void frameRecipes(GameTestHelper h) {
        Item a = ModItems.FRAME.get(), b = Items.STICK, e = Items.AIR;
        Item w = ModItems.POTENTIAL_BARRIER_WALL.get();
        h.assertTrue(craft(h, e,e,e, w,a,w, e,e,e).is(ModItems.WELL_1D.get()), "One-dimensional well");
        h.assertTrue(craft(h, e,w,e, w,a,w, e,w,e).is(ModItems.WELL_2D.get()), "Two-dimensional well");
        h.assertTrue(craft(h, w,w,e, w,a,w, e,w,w).is(ModItems.WELL_3D.get()), "Three-dimensional well");
        var wrench = craft(h, e,e,a, e,b,e, b,e,e);
        h.assertTrue(wrench.is(ModItems.WRENCH.get()) && wrench.getCount() == 1, "Wrong wrench recipe");
        h.assertTrue(craft(h, a,e,e, e,b,e, e,e,b).is(ModItems.WRENCH.get()), "Mirrored wrench recipe");
        var pipes = craft(h, a,a,a, e,e,e, a,a,a);
        h.assertTrue(pipes.is(ModItems.PIPE.get()) && pipes.getCount() == 16, "Wrong pipe recipe");
        h.assertTrue(craft(h, a,a,a, a,a,a, e,e,e).isEmpty(), "Pipe recipe requires a gap");
        var ports = craft(h, e,e,e, a,a,a, e,e,e);
        h.assertTrue(ports.is(ModItems.PORT.get()) && ports.getCount() == 6, "Wrong port recipe");
        h.assertTrue(craft(h, a,e,e, a,e,e, a,e,e).isEmpty(), "Ports require a horizontal row");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void paradoxTntIgnition(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        var state = ModBlocks.PARADOX_TNT.get().defaultBlockState();
        h.assertTrue(state.isFlammable(level, p, Direction.UP), "Paradox TNT not flammable");
        level.setBlockAndUpdate(p, state);
        level.setBlockAndUpdate(p.east(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        var primed = level.getEntitiesOfClass(PrimedTnt.class, new AABB(p).inflate(1));
        h.assertTrue(level.isEmptyBlock(p) && primed.size() == 1 && primed.getFirst().getFuse() == 80
                && primed.getFirst().getBlockState().is(ModBlocks.PARADOX_TNT.get()),
                "Redstone did not prime vanilla TNT");
        primed.getFirst().discard();
        level.setBlockAndUpdate(p, state);
        var next = level.getEntitiesOfClass(PrimedTnt.class, new AABB(p).inflate(1));
        h.assertTrue(level.isEmptyBlock(p) && next.size() == 1, "Placement next to power did not prime TNT");
        next.getFirst().discard();
        level.removeBlock(p.east(), false);
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var hand = net.minecraft.world.InteractionHand.MAIN_HAND;
        var hit = new net.minecraft.world.phys.BlockHitResult(p.getCenter(), Direction.UP, p, false);
        for (var igniter : List.of(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE)) {
            level.setBlockAndUpdate(p, state);
            player.setItemInHand(hand, new ItemStack(igniter));
            state.useItemOn(player.getItemInHand(hand), level, player, hand, hit);
            var lit = level.getEntitiesOfClass(PrimedTnt.class, new AABB(p).inflate(1));
            h.assertTrue(level.isEmptyBlock(p) && lit.size() == 1 && lit.getFirst().getOwner() == player, "Ignition failed");
            lit.getFirst().discard();
        }
        level.setBlockAndUpdate(p, state);
        level.explode(null, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 1F, net.minecraft.world.level.Level.ExplosionInteraction.TNT);
        var chain = level.getEntitiesOfClass(PrimedTnt.class, new AABB(p).inflate(1));
        h.assertTrue(level.isEmptyBlock(p) && chain.size() == 1 && chain.getFirst().getFuse() < 30
                && chain.getFirst().getBlockState().is(ModBlocks.PARADOX_TNT.get()), "Explosion did not chain");
        chain.getFirst().discard();
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void dispenseParadoxTnt(GameTestHelper h) {
        var level = h.getLevel();
        var center = h.absolutePos(new BlockPos(5, 3, 5));
        // Side-power vertical dispensers to keep the setup inside the test structure.
        var power = new ArrayList<BlockPos>();
        for (var d : Direction.values()) {
            var pos = center.relative(d, 2);
            level.setBlockAndUpdate(pos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, d.getOpposite()));
            var dispenser = (DispenserBlockEntity) level.getBlockEntity(pos);
            dispenser.setItem(0, new ItemStack(ModItems.PARADOX_TNT.get(), 2));
            power.add(pos.relative(d.getAxis().isVertical() ? Direction.EAST : d));
        }
        Runnable pulse = () -> power.forEach(pos -> level.setBlockAndUpdate(pos, Blocks.REDSTONE_BLOCK.defaultBlockState()));
        pulse.run();
        h.runAfterDelay(5, () -> {
            for (var d : Direction.values()) {
                var dispenser = (DispenserBlockEntity) level.getBlockEntity(center.relative(d, 2));
                h.assertTrue(level.getBlockState(center.relative(d)).is(ModBlocks.PARADOX_TNT.get())
                        && dispenser.getItem(0).getCount() == 1, "Placement failed toward " + d.getOpposite());
            }
            power.forEach(pos -> level.removeBlock(pos, false));
            pulse.run();
        });
        h.runAfterDelay(10, () -> {
            for (var d : Direction.values()) {
                var dispenser = (DispenserBlockEntity) level.getBlockEntity(center.relative(d, 2));
                h.assertTrue(dispenser.getItem(0).is(ModItems.PARADOX_TNT.get()) && dispenser.getItem(0).getCount() == 1,
                        "Blocked dispenser consumed an item toward " + d.getOpposite());
                h.assertTrue(level.getBlockState(center.relative(d)).is(ModBlocks.PARADOX_TNT.get()), "Lost Paradox TNT");
            }
            h.assertTrue(level.isEmptyBlock(center), "Dispenser placed through a block");
            h.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(center).inflate(3)).isEmpty(), "Ejected item");
            power.forEach(pos -> level.removeBlock(pos, false));
            for (var d : Direction.values()) level.removeBlock(center.relative(d), false);
            pulse.run();
        });
        h.runAfterDelay(15, () -> {
            for (var d : Direction.values()) {
                var dispenser = (DispenserBlockEntity) level.getBlockEntity(center.relative(d, 2));
                h.assertTrue(dispenser.isEmpty() && level.getBlockState(center.relative(d)).is(ModBlocks.PARADOX_TNT.get()),
                        "Could not place the retained Paradox TNT toward " + d.getOpposite());
            }
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void paradoxTntRecipeAndMining(GameTestHelper h) {
        var level = h.getLevel();
        var crafted = craft(h,
                Items.STRING, Items.RAIL, Items.STRING,
                Items.RAIL, Items.TNT, Items.RAIL,
                Items.STRING, Items.RAIL, Items.STRING);
        h.assertTrue(crafted.is(ModItems.PARADOX_TNT.get()) && crafted.getCount() == 1, "Wrong Paradox TNT recipe");
        h.assertTrue(ModItems.FRAME.get().getBlock() == ModBlocks.FRAME.get(), "B36 frame must place the core block");
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, ModBlocks.PARADOX_TNT.get().defaultBlockState());
        var sounds = level.getBlockState(p).getSoundType(level, p, null);
        var tnt = Blocks.TNT.defaultBlockState().getSoundType(level, p, null);
        h.assertTrue(sounds.getPlaceSound() == tnt.getPlaceSound() && sounds.getBreakSound() == tnt.getBreakSound()
                && sounds.getVolume() == tnt.getVolume() && sounds.getPitch() == tnt.getPitch(),
                "ParadoxTnt placement and break sounds must match TNT");
        level.destroyBlock(p, true);
        var drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(p));
        h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ModItems.PARADOX_TNT.get()), "Normal Paradox TNT drop");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void paradoxDetonationAndFrameImmunity(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(5, 7, 5));
        var area = new AABB(p).inflate(2);
        // The first nextInt(100) rolls for seeds 18 and 76 are 0 and 1.
        for (int i = 0; i < 3; i++) {
            var block = i == 0 ? Blocks.TNT : ModBlocks.PARADOX_TNT.get();
            block.defaultBlockState().onCaughtFire(level, p, null, null);
            var tnt = level.getEntitiesOfClass(PrimedTnt.class, area).getFirst();
            h.assertTrue(tnt.getBlockState().is(block) && level.getEntitiesOfClass(ItemEntity.class, area).isEmpty(),
                    "Lost TNT identity or dropped a frame during ignition");
            tnt.getRandom().setSeed(i == 1 ? 76 : 18);
            tnt.setFuse(1);
            tnt.setNoGravity(true);
            tnt.setDeltaMovement(net.minecraft.world.phys.Vec3.ZERO);
            tnt.tick();
            h.assertTrue(tnt.isRemoved(), "Fuse did not expire");
            var drops = level.getEntitiesOfClass(ItemEntity.class, area);
            if (i != 2) {
                h.assertTrue(drops.isEmpty(), "Unexpected frame on vanilla TNT or a missed roll");
                continue;
            }
            h.assertTrue(drops.size() == 1 && drops.getFirst().getItem().is(ModItems.FRAME.get())
                    && drops.getFirst().getItem().getCount() == 1, "Expected one frame on a winning roll");
            var frame = drops.getFirst();
            var damage = level.damageSources();
            h.assertTrue(frame.fireImmune() && !frame.hurt(damage.inFire(), 20) && !frame.hurt(damage.lava(), 20)
                    && !frame.hurt(damage.explosion(null), 20) && frame.isAlive(), "Frame lost to fire or blast");
            h.assertTrue(frame.hurt(damage.cactus(), 20) && frame.isRemoved(), "Frame is immune to unrelated damage");
        }
        h.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 240)
    public static void smeltParadoxTnt(GameTestHelper h) {
        var level = h.getLevel();
        var p = h.absolutePos(new BlockPos(4, 2, 4));
        level.setBlockAndUpdate(p, Blocks.FURNACE.defaultBlockState());
        level.setBlockAndUpdate(p.east(), Blocks.BLAST_FURNACE.defaultBlockState());
        var furnace = (net.minecraft.world.Container) level.getBlockEntity(p);
        var blast = (net.minecraft.world.Container) level.getBlockEntity(p.east());
        for (var device : List.of(furnace, blast)) {
            device.setItem(0, new ItemStack(ModItems.PARADOX_TNT.get()));
            device.setItem(1, new ItemStack(Items.COAL));
        }
        h.runAfterDelay(95, () -> h.assertTrue(blast.getItem(2).isEmpty(), "Blasting too fast"));
        h.runAfterDelay(105, () -> h.assertTrue(blast.getItem(0).isEmpty() && blast.getItem(2).is(ModItems.FRAME.get())
                && blast.getItem(2).getCount() == 1 && furnace.getItem(2).isEmpty(), "Expected a frame after 100 ticks"));
        h.runAfterDelay(195, () -> h.assertTrue(furnace.getItem(2).isEmpty(), "Smelting too fast"));
        h.runAfterDelay(205, () -> {
            h.assertTrue(furnace.getItem(0).isEmpty() && furnace.getItem(2).is(ModItems.FRAME.get())
                    && furnace.getItem(2).getCount() == 1, "Expected a frame after 200 ticks");
            h.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void framePistonAndNetwork(GameTestHelper h) {
        var state = ModBlocks.FRAME.get().defaultBlockState();
        h.assertTrue(state.getCollisionShape(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 4))).isEmpty(),
                "Frame must have no collision");
        var pos = h.absolutePos(new BlockPos(3, 2, 4));
        h.assertTrue(state.propagatesSkylightDown(h.getLevel(), pos)
                && state.getLightBlock(h.getLevel(), pos) == 0 && !state.canOcclude(), "Frame blocked light");
        pistonAndNetwork(h, ModBlocks.FRAME.get());
    }

    @GameTest(template = "empty")
    public static void paradoxTntPistonAndNetwork(GameTestHelper h) {
        pistonAndNetwork(h, ModBlocks.PARADOX_TNT.get());
    }

    private static void pistonAndNetwork(GameTestHelper h, Block block) {
        var level = h.getLevel();
        var direct = h.absolutePos(new BlockPos(3, 2, 4));
        var exit = direct.east(7);
        level.setBlockAndUpdate(direct, block.defaultBlockState());
        level.setBlockAndUpdate(exit, block.defaultBlockState());
        var pipe = ModBlocks.PIPE.get().defaultBlockState()
                .setValue(PipeBlock.FACES.get(Direction.WEST), PipeBlock.Face.PORT)
                .setValue(PipeBlock.FACES.get(Direction.EAST), PipeBlock.Face.PORT);
        level.setBlockAndUpdate(exit.west(), pipe);
        level.setBlockAndUpdate(exit.west(2), Blocks.IRON_BLOCK.defaultBlockState());
        for (var piston : List.of(direct.west(), exit.west(3))) {
            level.setBlockAndUpdate(piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, Direction.EAST));
            level.setBlockAndUpdate(piston.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        }
        h.runAfterDelay(5, () -> {
            h.assertTrue(level.getBlockState(direct).is(Blocks.PISTON_HEAD), "Block obstructed piston");
            h.assertTrue(level.getBlockState(exit).is(Blocks.IRON_BLOCK), "Block obstructed network exit");
            for (var pos : List.of(direct, exit)) {
                var area = new AABB(pos).inflate(1.5);
                h.assertTrue(level.getEntitiesOfClass(PrimedTnt.class, area).isEmpty(), "Piston primed TNT");
                var items = level.getEntitiesOfClass(ItemEntity.class, area);
                if (block == ModBlocks.FRAME.get()) {
                    h.assertTrue(items.size() == 1 && items.getFirst().getItem().is(ModItems.FRAME.get())
                            && items.getFirst().getItem().getCount() == 1, "Expected one dropped frame");
                } else {
                    h.assertTrue(level.getBlockState(pos.east()).is(block) && items.isEmpty(), "TNT did not move intact");
                }
            }
            h.succeed();
        });
    }
}
