package com.thebeyond.isleweaver.compat.phantasm;

import com.mojang.datafixers.util.Either;
import com.thebeyond.api.worldgen.BeyondTerrain;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.IntStream;

public final class RuinHouses {
    public static final ResourceLocation END_RUIN = ResourceLocation.fromNamespaceAndPath("phantasm", "end_ruin");
    public static final int SETTLED = 1;
    private static final int APART = 8;
    private static final int SLOPE = 16;
    private static final int VOID = Integer.MIN_VALUE;

    private RuinHouses() {}

    // a chunk can cross several islands, so the village goes to the one where most of its houses find ground
    public static Optional<Structure.GenerationStub> settle(Structure.GenerationContext context, HolderSet<Biome> biomes,
                                                            StructurePiecesBuilder village) {
        if (village.isEmpty()) return Optional.empty();
        List<TemplateStructurePiece> houses = village.build().pieces().stream()
                .filter(TemplateStructurePiece.class::isInstance).map(TemplateStructurePiece.class::cast).toList();
        BlockPos middle = village.getBoundingBox().getCenter();
        BlockPos start = null;
        Map<TemplateStructurePiece, BlockPos> standing = Map.of();
        for (BlockPos ground : Util.shuffledCopy(grounds(context, biomes).toArray(BlockPos[]::new), context.random())) {
            Map<TemplateStructurePiece, BlockPos> tried = around(ground, houses, middle);
            if (tried.size() > standing.size()) {
                start = ground;
                standing = tried;
            }
            if (standing.size() == houses.size()) break;
        }
        if (start == null) return Optional.empty();
        StructurePiecesBuilder settled = new StructurePiecesBuilder();
        standing.forEach((house, corner) -> {
            Vec3i way = corner.subtract(house.templatePosition());
            house.move(way.getX(), way.getY(), way.getZ());
            house.setGenDepth(SETTLED);
            settled.addPiece(house);
        });
        return Optional.of(new Structure.GenerationStub(start, Either.right(settled)));
    }

    private static List<BlockPos> grounds(Structure.GenerationContext context, HolderSet<Biome> biomes) {
        ChunkPos chunk = context.chunkPos();
        int floor = context.heightAccessor().getMinBuildHeight();
        int ceiling = context.heightAccessor().getMaxBuildHeight() - 1;
        List<BlockPos> grounds = new ArrayList<>();
        for (int x = chunk.getMinBlockX() - APART / 2; x <= chunk.getMaxBlockX() + APART; x += APART) {
            for (int z = chunk.getMinBlockZ() - APART / 2; z <= chunk.getMaxBlockZ() + APART; z += APART) {
                BlockPos column = new BlockPos(x, 0, z);
                if (IntStream.rangeClosed(QuartPos.fromBlock(floor), QuartPos.fromBlock(ceiling))
                        .noneMatch(y -> isIn(biomes, context, column.atY(QuartPos.toBlock(y))))) continue;
                BeyondTerrain.streamPancakeTops(x, z, floor, ceiling).filter(top -> top <= ceiling)
                        .mapToObj(column::atY).filter(ground -> isIn(biomes, context, ground)).forEach(grounds::add);
            }
        }
        return grounds;
    }

    private static boolean isIn(HolderSet<Biome> biomes, Structure.GenerationContext context, BlockPos at) {
        return biomes.contains(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(at.getX()),
                QuartPos.fromBlock(at.getY()), QuartPos.fromBlock(at.getZ()), context.randomState().sampler()));
    }

    // Beyond islands are smaller, so a house left without ground comes closer to the middle, clear of the others
    private static Map<TemplateStructurePiece, BlockPos> around(BlockPos ground, List<TemplateStructurePiece> houses,
                                                                 BlockPos middle) {
        Map<TemplateStructurePiece, BlockPos> standing = new LinkedHashMap<>();
        List<BoundingBox> taken = new ArrayList<>();
        for (int quarters = 4; quarters >= 2; quarters--) {
            for (TemplateStructurePiece house : houses) {
                if (standing.containsKey(house)) continue;
                BlockPos planned = house.templatePosition();
                BlockPos corner = ground.offset((planned.getX() - middle.getX()) * quarters / 4, 0,
                        (planned.getZ() - middle.getZ()) * quarters / 4);
                BoundingBox box = house.getBoundingBox().moved(corner.getX() - planned.getX(), 0,
                        corner.getZ() - planned.getZ());
                if (quarters < 4 && taken.stream().anyMatch(other ->
                        other.intersects(box.minX(), box.minZ(), box.maxX(), box.maxZ()))) continue;
                int y = footing(house, corner);
                if (y == VOID) continue;
                taken.add(box);
                standing.put(house, corner.atY(y));
            }
        }
        return standing;
    }

    // the game's rule for an ocean ruin on a slope, read on this island alone because the heightmap only knows the topmost one
    private static int footing(TemplateStructurePiece house, BlockPos at) {
        Vec3i size = house.template().getSize();
        BlockPos end = StructureTemplate.transform(new BlockPos(size.getX() - 1, 0, size.getZ() - 1),
                Mirror.NONE, house.getRotation(), BlockPos.ZERO).offset(at);
        int y = at.getY();
        int corner = BeyondTerrain.streamPancakeTops(at.getX(), at.getZ(), y - SLOPE, y + SLOPE).map(top -> top - 1)
                .filter(top -> BeyondTerrain.findSurfaceTop(at.getX(), at.getZ(), top + 1, top + size.getY()) == VOID)
                .boxed().min(Comparator.comparingInt(top -> Math.abs(top - y))).orElse(VOID);
        if (corner == VOID) return VOID;
        int lowest = corner;
        int hanging = 0;
        for (BlockPos column : BlockPos.betweenClosed(at, end)) {
            int top = BeyondTerrain.findSurfaceTop(column.getX(), column.getZ(), corner - SLOPE, corner);
            lowest = Math.min(lowest, top);
            if (top < corner - 2) hanging++;
        }
        boolean drops = lowest < corner - 2 && hanging > Math.abs(at.getX() - end.getX()) - 2;
        if (!drops) return corner + 1;
        return lowest == VOID ? VOID : lowest + 1;
    }
}
