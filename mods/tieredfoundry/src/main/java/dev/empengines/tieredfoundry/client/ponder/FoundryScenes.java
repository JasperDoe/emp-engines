package dev.empengines.tieredfoundry.client.ponder;

import com.simibubi.create.foundation.ponder.CreateSceneBuilder;
import dev.empengines.tieredfoundry.Registry;
import dev.empengines.tieredfoundry.block.FoundryProps;
import dev.empengines.tieredfoundry.block.entity.CastingBlockEntity;
import dev.empengines.tieredfoundry.block.entity.TapBlockEntity;
import net.createmod.catnip.math.Pointing;
import net.createmod.ponder.api.PonderPalette;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.api.scene.Selection;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Schematics: assets/tieredfoundry/ponder/foundry.nbt (tier 1) and foundry_t2.nbt (tier 2), 7 x 5 x 7, and
 * foundry_agitator.nbt (tier 1 with an agitator column and a motor on top, 7 x 7 x 7), made by
 * tools/art/ponder_foundry.py; the layout is described there. Ponder's camera sees the north and west faces, so the
 * controller faces north and the fluid hatches, taps, table and cauldron are on the west side.
 */
public final class FoundryScenes {
    private static final BlockPos CONTROLLER = new BlockPos(3, 2, 1), INTAKE = new BlockPos(2, 1, 1), FAN = new BlockPos(2, 1, 0),
            PORT_TABLE = new BlockPos(1, 3, 4), PORT_CAULDRON = new BlockPos(1, 3, 2), LAVA_PORT = new BlockPos(1, 1, 3),
            TAP_TABLE = new BlockPos(0, 3, 4), TAP_CAULDRON = new BlockPos(0, 3, 2),
            TABLE = new BlockPos(0, 2, 4), CAULDRON = new BlockPos(0, 2, 2);

    private static Selection floor(SceneBuildingUtil util) { return util.select().fromTo(4, 1, 4, 2, 1, 2); }
    private static Selection foundry(SceneBuildingUtil util) { return util.select().fromTo(5, 1, 5, 1, 4, 1); }
    private static Selection casting(SceneBuildingUtil util) { return util.select().fromTo(0, 1, 4, 0, 3, 2); }

    /** Controller: the basics of building and lighting a tier 1 foundry. */
    public static void build(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("foundry", "Building a Foundry");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.85f);
        scene.showBasePlate();
        scene.idle(10);

        Selection floor = floor(util);
        Selection ring = util.select().fromTo(5, 1, 5, 1, 1, 1).substract(floor);
        Selection corners = util.select().fromTo(5, 1, 5, 5, 4, 5).add(util.select().fromTo(1, 1, 5, 1, 4, 5))
                .add(util.select().fromTo(5, 1, 1, 5, 4, 1)).add(util.select().fromTo(1, 1, 1, 1, 4, 1));
        Selection walls = util.select().fromTo(5, 2, 5, 1, 4, 1).substract(util.select().fromTo(4, 2, 4, 2, 4, 2))
                .substract(util.select().position(CONTROLLER));

        scene.world().showSection(floor, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("A foundry stands on a floor of heaters, one under every block of the inside, up to 7 by 7")
                .pointAt(util.vector().blockSurface(new BlockPos(2, 1, 2), Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(ring, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("Ring the heaters with bricks")
                .pointAt(util.vector().blockSurface(new BlockPos(1, 1, 3), Direction.WEST)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(walls, Direction.DOWN);
        scene.idle(15);
        scene.overlay().showOutline(PonderPalette.GREEN, "corners", corners, 80);
        scene.overlay().showText(80).text("Build the walls on the ring, up to 8 tall, with a Brick Wall up every corner")
                .pointAt(util.vector().blockSurface(new BlockPos(1, 3, 1), Direction.NORTH)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(util.select().position(CONTROLLER), Direction.SOUTH);
        scene.idle(15);
        scene.overlay().showText(80).text("Put the Foundry Controller in a wall, facing out. Its screen takes the items to melt and the fuel")
                .pointAt(util.vector().blockSurface(CONTROLLER, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.overlay().showControls(util.vector().blockSurface(CONTROLLER, Direction.NORTH), Pointing.DOWN, 40)
                .rightClick().withItem(new ItemStack(Items.COAL));
        scene.idle(20);
        scene.world().modifyBlocks(floor, FoundryScenes::lit, false);
        scene.world().modifyBlock(CONTROLLER, FoundryScenes::lit, false);
        scene.effects().emitParticles(util.vector().of(3.5, 5, 3.5),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.SMOKE, new Vec3(0, 0.05, 0)), 1, 60);
        scene.overlay().showText(80).text("With fuel and something to melt, the heaters light and the foundry heats up")
                .pointAt(util.vector().blockSurface(CONTROLLER, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.overlay().showText(100).text("Foundries can be upgraded: blow a fan into an air intake, rebuild in fire bricks with lava heaters, add an agitator to alloy, and pour the metal out through fluid hatches")
                .pointAt(util.vector().centerOf(3, 4, 3)).placeNearTarget().colored(PonderPalette.BLUE).attachKeyFrame();
        scene.idle(110);
        scene.markAsFinished();
    }

    /** Foundry Fluid Hatch, tap, casting table and cauldron. */
    public static void fluidPort(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("fluid_port", "Getting the Metal Out");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.85f);
        scene.showBasePlate();
        scene.world().showSection(foundry(util), Direction.DOWN);
        scene.world().modifyBlocks(foundry(util), FoundryScenes::lit, false);
        scene.idle(20);

        Selection ports = util.select().position(PORT_TABLE).add(util.select().position(PORT_CAULDRON));
        scene.overlay().showOutline(PonderPalette.WHITE, "ports", ports, 80);
        scene.overlay().showText(80).text("Foundry Fluid Hatches go in the walls. Above the bottom row they let molten metal out, and take it back in")
                .pointAt(util.vector().blockSurface(PORT_TABLE, Direction.WEST)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(casting(util), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(80).text("A tap on a hatch pours into what is below it. Click the tap, or give it a redstone pulse")
                .pointAt(util.vector().blockSurface(TAP_TABLE, Direction.WEST)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        // casting table: a cast, then iron poured over it
        CompoundTag cast = new CompoundTag();
        cast.putString("id", Registry.GOLD_CAST.getId().toString());
        cast.putInt("count", 1);
        CompoundTag comps = new CompoundTag();
        comps.putString(Registry.PATTERN.getId().toString(), "ingot");
        cast.put("components", comps);
        scene.world().modifyBlockEntityNBT(util.select().position(TABLE), CastingBlockEntity.class, t -> t.put("Cast", cast.copy()), false);
        pour(scene, util, TAP_TABLE, TABLE, 90);
        scene.overlay().showText(80).text("On a casting table, a cast shapes it: ingots, nuggets, plates, gems or tool parts")
                .pointAt(util.vector().topOf(TABLE)).placeNearTarget().attachKeyFrame();
        scene.idle(60);
        cooled(scene, util, TAP_TABLE, TABLE, "minecraft:iron_ingot");
        scene.idle(30);

        // cauldron: becomes a molten cauldron, cools into a block
        scene.world().setBlock(CAULDRON, Registry.MOLTEN_CAULDRON.get().defaultBlockState(), false);
        pour(scene, util, TAP_CAULDRON, CAULDRON, 810);
        scene.overlay().showText(80).text("Pour into a plain cauldron for blocks: the metal cools in it. Take the block by hand, or with a hopper underneath")
                .pointAt(util.vector().blockSurface(CAULDRON, Direction.WEST)).placeNearTarget().attachKeyFrame();
        scene.idle(60);
        cooled(scene, util, TAP_CAULDRON, CAULDRON, "minecraft:iron_block");
        scene.idle(40);

        scene.overlay().showText(80).text("A hatch in the ring around the heaters, level with the floor, is the lava input instead: see Lava Heaters")
                .pointAt(util.vector().blockSurface(LAVA_PORT, Direction.WEST)).placeNearTarget().colored(PonderPalette.RED);
        scene.idle(90);
        scene.markAsFinished();
    }

    /** Lava heaters in a fire brick foundry, fed through the port in the ring around them. */
    public static void lavaHeater(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("lava_heater", "Lava Heaters");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.85f);
        scene.showBasePlate();
        scene.idle(10);

        scene.world().showSection(floor(util), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("Lava heaters make the floor of a fire brick foundry, the hottest kind")
                .pointAt(util.vector().blockSurface(new BlockPos(2, 1, 2), Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(foundry(util).substract(floor(util)), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("Every brick is a fire brick, with Fire Brick Walls up the corners")
                .pointAt(util.vector().blockSurface(new BlockPos(1, 3, 1), Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.overlay().showOutline(PonderPalette.RED, "lava_port", util.select().position(LAVA_PORT), 90);
        scene.overlay().showText(90).text("Feed them lava through a Foundry Fluid Hatch in the ring around them, level with the floor: pipe it in, or pour it in with a bucket")
                .pointAt(util.vector().blockSurface(LAVA_PORT, Direction.WEST)).placeNearTarget().colored(PonderPalette.RED).attachKeyFrame();
        scene.idle(30);
        scene.overlay().showControls(util.vector().blockSurface(LAVA_PORT, Direction.WEST), Pointing.LEFT, 40)
                .rightClick().withItem(new ItemStack(Items.LAVA_BUCKET));
        scene.idle(70);

        scene.world().modifyBlocks(foundry(util), FoundryScenes::lit, false);
        scene.effects().emitParticles(util.vector().of(3.5, 5, 3.5),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.LAVA, new Vec3(0, 0.1, 0)), 1, 40);
        scene.overlay().showText(80).text("They burn the lava slowly and run hotter than any solid fuel")
                .pointAt(util.vector().blockSurface(new BlockPos(3, 1, 2), Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);
        scene.markAsFinished();
    }

    /** Air intake and fans: billowing smoke. */
    public static void airIntake(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("air_intake", "Blowing Air into a Foundry");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.85f);
        scene.showBasePlate();
        scene.world().showSection(foundry(util), Direction.DOWN);
        scene.world().modifyBlocks(floor(util), FoundryScenes::lit, false);
        scene.world().modifyBlock(CONTROLLER, FoundryScenes::lit, false);
        scene.idle(20);

        scene.overlay().showOutline(PonderPalette.WHITE, "intake", util.select().position(INTAKE), 80);
        scene.overlay().showText(80).text("Air Intakes take the place of a brick in the ring around the heaters, along a side, not at a corner")
                .pointAt(util.vector().blockSurface(INTAKE, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.world().showSection(util.select().position(FAN), Direction.SOUTH);
        scene.idle(10);
        scene.world().setKineticSpeed(util.select().position(FAN), -64);   // facing south: negative speed blows south, into the intake
        scene.world().modifyBlock(INTAKE, FoundryScenes::lit, false);
        scene.overlay().showText(90).text("Blow an encased fan into it. Forced air makes the foundry hotter (faster fans, more heat) and gets more metal out of ores")
                .pointAt(util.vector().blockSurface(FAN, Direction.NORTH)).placeNearTarget().colored(PonderPalette.BLUE).attachKeyFrame();
        scene.idle(30);

        // smoke billows out of the open top, thicker as more air is forced through
        billow(scene, util, 1, 70);
        scene.idle(70);
        scene.overlay().showText(90).text("Smoke billows out of the open top. More fans in more intakes: more smoke, and the foundry loses its heat more slowly")
                .pointAt(util.vector().centerOf(3, 4, 3)).placeNearTarget().attachKeyFrame();
        billow(scene, util, 2, 100);
        scene.idle(100);
        scene.overlay().showText(80).text("Better bricks cut heat loss too: fire bricks lose heat 40% slower than plain bricks")
                .pointAt(util.vector().blockSurface(new BlockPos(1, 3, 1), Direction.NORTH)).placeNearTarget();
        billow(scene, util, 1, 90);
        scene.idle(90);
        scene.markAsFinished();
    }

    /** Foundry Agitator, seen through the foundry with the two walls facing the camera cut away. */
    public static void agitator(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("foundry_agitator", "Alloying with a Foundry Agitator");
        scene.configureBasePlate(0, 0, 7);
        scene.scaleSceneView(0.8f);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos bottom = new BlockPos(3, 2, 3), middle = new BlockPos(3, 3, 3), top = new BlockPos(3, 4, 3);
        Selection column = util.select().fromTo(3, 2, 3, 3, 4, 3);
        Selection drive = util.select().fromTo(3, 5, 3, 3, 6, 3);   // shaft, and a motor on top
        // Ponder's camera looks at the north side (the controller's) and the west side: those two walls slide away
        // to show the inside, all but the controller
        Selection northWall = util.select().fromTo(2, 2, 1, 4, 4, 1).substract(util.select().position(CONTROLLER)),
                westWall = util.select().fromTo(1, 2, 2, 1, 4, 4);

        scene.world().modifyBlocks(column, s -> sized(s, 1), false);
        scene.world().showSection(foundry(util).substract(column), Direction.DOWN);
        scene.idle(20);
        scene.overlay().showText(80).text("A foundry only makes alloys while a Foundry Agitator turns inside it")
                .pointAt(util.vector().blockSurface(CONTROLLER, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        // cut-through: slide the front walls away to look inside
        scene.world().hideSection(northWall, Direction.NORTH);
        scene.world().hideSection(westWall, Direction.WEST);
        scene.idle(20);

        for (BlockPos p : new BlockPos[]{bottom, middle, top}) {
            scene.world().showSection(util.select().position(p), Direction.DOWN);
            scene.idle(8);
        }
        scene.overlay().showText(90).text("Stack agitator layers up the middle of the inside, the top one level with the top of the inside")
                .pointAt(util.vector().blockSurface(middle, Direction.WEST)).placeNearTarget().attachKeyFrame();
        scene.idle(100);

        scene.world().modifyBlocks(column, s -> sized(s, 3), false);
        scene.overlay().showOutline(PonderPalette.GREEN, "drum", util.select().fromTo(2, 2, 2, 4, 4, 4), 90);
        scene.overlay().showText(90).text("Each layer opens into the largest odd square that fits the inside: 1x1, 3x3 or 5x5 (a 4x4 inside takes a 3x3)")
                .pointAt(util.vector().blockSurface(top, Direction.NORTH)).placeNearTarget().colored(PonderPalette.GREEN).attachKeyFrame();
        scene.idle(100);
        scene.overlay().showText(80).text("It needs as many layers as it is wide (three for a 3x3), or the full inside height in a lower foundry")
                .pointAt(util.vector().blockSurface(bottom, Direction.NORTH)).placeNearTarget();
        scene.idle(90);

        scene.world().showSection(drive, Direction.DOWN);
        scene.idle(15);
        scene.world().setKineticSpeed(column.copy().add(drive), 32);
        scene.overlay().showText(90).text("Turn the top layer from above with a shaft or gearbox. The layers pass the rotation down the column")
                .pointAt(util.vector().blockSurface(new BlockPos(3, 5, 3), Direction.WEST)).placeNearTarget().colored(PonderPalette.BLUE).attachKeyFrame();
        scene.idle(100);

        // molten copper and zinc inside, then brass
        scene.world().modifyBlocks(floor(util), FoundryScenes::lit, false);
        scene.world().modifyBlock(CONTROLLER, FoundryScenes::lit, false);
        scene.world().modifyBlockEntityNBT(util.select().position(CONTROLLER), dev.empengines.tieredfoundry.block.entity.ControllerBlockEntity.class,
                t -> molten(t, "copper", 2700, "zinc", 2700), false);
        scene.idle(10);
        scene.overlay().showText(90).text("With the metals of an alloy molten inside and the heat for it, the turning drum mixes them")
                .pointAt(util.vector().centerOf(3, 2, 3)).placeNearTarget().attachKeyFrame();
        scene.idle(50);
        scene.world().modifyBlockEntityNBT(util.select().position(CONTROLLER), dev.empengines.tieredfoundry.block.entity.ControllerBlockEntity.class,
                t -> molten(t, "copper", 1350, "zinc", 1350, "brass", 2700), false);
        scene.idle(40);
        scene.world().modifyBlockEntityNBT(util.select().position(CONTROLLER), dev.empengines.tieredfoundry.block.entity.ControllerBlockEntity.class,
                t -> molten(t, "brass", 5400), false);
        scene.idle(20);

        scene.world().setKineticSpeed(column.copy().add(drive), 128);
        scene.overlay().showText(100).text("Faster turning mixes more each cycle, and a bigger drum more again. Below 16 RPM it doesn't mix at all")
                .pointAt(util.vector().blockSurface(new BlockPos(3, 6, 3), Direction.WEST)).placeNearTarget().attachKeyFrame();
        scene.idle(110);
        scene.overlay().showText(90).text("Every layer adds stress, more for a bigger drum: check it with Engineer's Goggles")
                .pointAt(util.vector().blockSurface(top, Direction.NORTH)).placeNearTarget().colored(PonderPalette.RED);
        scene.idle(100);

        scene.world().showSection(northWall, Direction.SOUTH);
        scene.world().showSection(westWall, Direction.EAST);
        scene.idle(20);
        scene.markAsFinished();
    }

    /** Melter: schematic melter.nbt (5 x 3 x 5): a solid fuel heater (2,1,2) under the melter (2,2,2), a tap on its west
     * side (1,2,2) over a casting table (1,1,2). */
    public static void melter(SceneBuilder builder, SceneBuildingUtil util) {
        CreateSceneBuilder scene = new CreateSceneBuilder(builder);
        scene.title("melter", "The Melter");
        scene.configureBasePlate(0, 0, 5);
        scene.showBasePlate();
        scene.idle(10);

        BlockPos heater = new BlockPos(2, 1, 2), melter = new BlockPos(2, 2, 2), tap = new BlockPos(1, 2, 2), table = new BlockPos(1, 1, 2);
        scene.world().showSection(util.select().position(heater), Direction.DOWN);
        scene.idle(10);
        scene.world().showSection(util.select().position(melter), Direction.DOWN);
        scene.idle(15);
        scene.overlay().showText(80).text("The Melter is a small foundry for your first castings. Place it on top of a Solid Fuel Heater")
                .pointAt(util.vector().blockSurface(melter, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.overlay().showControls(util.vector().topOf(melter), Pointing.DOWN, 40).rightClick().withItem(new ItemStack(Items.COAL));
        scene.idle(20);
        scene.world().modifyBlock(heater, FoundryScenes::lit, false);
        scene.world().modifyBlock(melter, FoundryScenes::lit, false);
        scene.world().modifyBlockEntityNBT(util.select().position(melter), dev.empengines.tieredfoundry.block.entity.ControllerBlockEntity.class, t -> {
            t.putBoolean("Formed", true);
            t.putInt("Tier", 1);
            t.putInt("Capacity", 1000);
            t.putInt("Slots", 3);
            t.putLong("MinOff", 0L);
            t.putLong("MaxOff", 0L);
            net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
            CompoundTag f = new CompoundTag();
            f.putString("id", "tieredfoundry:molten_iron");
            f.putInt("amount", 270);
            list.add(f);
            t.put("Molten", list);
        }, false);
        scene.effects().emitParticles(util.vector().of(2.5, 3.1, 2.5),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.SMOKE, new Vec3(0, 0.05, 0)), 1, 60);
        scene.overlay().showText(80).text("With fuel and something to melt, the heater lights and the Melter heats up enough to melt basic ores")
                .pointAt(util.vector().blockSurface(heater, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.overlay().showText(80).text("Get more metal per ore depending on the heat! Sadly, this basic version is capped at 1000°")
                .pointAt(util.vector().topOf(melter)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.overlay().showText(70).text("It can't make alloys")
                .pointAt(util.vector().topOf(melter)).placeNearTarget().colored(PonderPalette.RED);
        scene.idle(80);

        scene.world().showSection(util.select().position(table), Direction.EAST);
        scene.idle(10);
        scene.world().showSection(util.select().position(tap), Direction.EAST);
        scene.idle(15);
        scene.overlay().showText(80).text("Put a Foundry Tap on its side, over a casting table. Click the tap, or give it a redstone pulse, to pour")
                .pointAt(util.vector().blockSurface(tap, Direction.WEST)).placeNearTarget().attachKeyFrame();
        scene.idle(60);
        pour(scene, util, tap, table, 90);
        scene.idle(30);
        cooled(scene, util, tap, table, "minecraft:iron_ingot");
        scene.idle(30);

        scene.world().modifyBlock(heater, FoundryScenes::unlit, false);
        scene.world().modifyBlock(melter, FoundryScenes::unlit, false);
        scene.overlay().showText(80).text("With nothing left to melt, the heater goes out and the Melter cools down")
                .pointAt(util.vector().blockSurface(heater, Direction.NORTH)).placeNearTarget().attachKeyFrame();
        scene.idle(90);

        scene.overlay().showText(80).text("For more metal, faster, build a Foundry")
                .pointAt(util.vector().topOf(melter)).placeNearTarget().colored(PonderPalette.BLUE);
        scene.idle(90);
        scene.markAsFinished();
    }

    private static BlockState sized(BlockState s, int size) {
        return s.hasProperty(dev.empengines.tieredfoundry.block.AgitatorBlock.SIZE) ? s.setValue(dev.empengines.tieredfoundry.block.AgitatorBlock.SIZE, size) : s;
    }

    /** Fills the agitator scene's controller with molten metal (pairs of metal, mB), as a formed 3x3x3 foundry. */
    private static void molten(CompoundTag t, Object... metalsAndAmounts) {
        t.putBoolean("Formed", true);
        t.putInt("Tier", 1);
        t.putInt("Capacity", 27000);
        t.putLong("MinOff", new BlockPos(-1, 0, 1).asLong());   // inside (2..4, 2..4, 2..4), controller at (3, 2, 1)
        t.putLong("MaxOff", new BlockPos(1, 2, 3).asLong());
        net.minecraft.nbt.ListTag list = new net.minecraft.nbt.ListTag();
        for (int i = 0; i + 1 < metalsAndAmounts.length; i += 2) {
            CompoundTag f = new CompoundTag();
            f.putString("id", "tieredfoundry:molten_" + metalsAndAmounts[i]);
            f.putInt("amount", (Integer) metalsAndAmounts[i + 1]);
            list.add(f);
        }
        t.put("Molten", list);
    }

    private static void billow(CreateSceneBuilder scene, SceneBuildingUtil util, int strength, int ticks) {
        for (double[] at : new double[][]{{2.5, 2.5}, {3.5, 3.5}, {4.5, 2.5}, {2.5, 4.5}, {4.5, 4.5}}) {
            Vec3 top = util.vector().of(at[0], 5.05, at[1]);
            scene.effects().emitParticles(top, scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.LARGE_SMOKE,
                    new Vec3(0, 0.08 + 0.05 * strength, 0)), 0.6F * strength, ticks);
            scene.effects().emitParticles(top, scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    new Vec3(0, 0.05 + 0.03 * strength, 0)), 0.15F * strength, ticks);
        }
    }

    /** Shows a tap pouring molten iron into the block below, filled to {@code need}. */
    private static void pour(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos tap, BlockPos target, int need) {
        CompoundTag iron = fluid(1);
        scene.overlay().showControls(util.vector().blockSurface(tap, Direction.WEST), Pointing.LEFT, 30).rightClick();
        scene.idle(10);
        scene.world().modifyBlockEntityNBT(util.select().position(tap), TapBlockEntity.class, t -> t.put("Showing", iron.copy()), false);
        for (int step = 1; step <= 4; step++) {
            int amount = need * step / 4;
            scene.world().modifyBlockEntityNBT(util.select().position(target), CastingBlockEntity.class, t -> {
                t.put("Fluid", fluid(amount));
                t.putInt("Need", need);
            }, false);
            scene.idle(8);
        }
    }

    /** The tap stops and the metal in the block below has cooled into this item. */
    private static void cooled(CreateSceneBuilder scene, SceneBuildingUtil util, BlockPos tap, BlockPos target, String item) {
        scene.world().modifyBlockEntityNBT(util.select().position(tap), TapBlockEntity.class, t -> t.remove("Showing"), false);
        CompoundTag out = new CompoundTag();
        out.putString("id", item);
        out.putInt("count", 1);
        scene.world().modifyBlockEntityNBT(util.select().position(target), CastingBlockEntity.class, t -> {
            t.remove("Fluid");
            t.putInt("Need", 0);
            t.put("Output", out.copy());
        }, false);
        scene.effects().emitParticles(util.vector().topOf(target),
                scene.effects().particleEmitterWithinBlockSpace(ParticleTypes.CLOUD, new Vec3(0, 0.05, 0)), 2, 8);
    }

    private static CompoundTag fluid(int amount) {
        CompoundTag f = new CompoundTag();
        f.putString("id", "tieredfoundry:molten_iron");
        f.putInt("amount", amount);
        return f;
    }

    private static BlockState lit(BlockState s) {
        return s.hasProperty(FoundryProps.LIT) ? s.setValue(FoundryProps.LIT, true) : s;
    }

    private static BlockState unlit(BlockState s) {
        return s.hasProperty(FoundryProps.LIT) ? s.setValue(FoundryProps.LIT, false) : s;
    }

    private FoundryScenes() {}
}
