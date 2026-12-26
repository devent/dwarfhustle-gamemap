/*
 * dwarfhustle-gamemap-jme - Game map.
 * Copyright © 2023 Erwin Müller (erwin.mueller@anrisoftware.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.EMPTY;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.FILLED;
import static com.anrisoftware.dwarfhustle.model.api.objects.MapBlockFlags.LIQUID;

import java.util.HashSet;
import java.util.Set;

import com.anrisoftware.dwarfhustle.model.api.objects.GameBlockPos;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.MapBlock;
import com.anrisoftware.dwarfhustle.model.api.objects.MapChunk;

final class GameMapTerrainData implements TerrainMapData {

    private final GameMap gameMap;
    private final Set<GameBlockPos> loadedChunks = new HashSet<>();

    GameMapTerrainData(GameMap gameMap) {
        this.gameMap = gameMap;
        for (MapChunk chunk : gameMap.getChunks()) {
            loadedChunks.add(new GameBlockPos(chunk.getPos()));
        }
    }

    @Override
    public int getWidth() {
        return gameMap.getWidth();
    }

    @Override
    public int getHeight() {
        return gameMap.getHeight();
    }

    @Override
    public int getDepth() {
        return gameMap.getDepth();
    }

    @Override
    public int getTerrainType(int x, int y, int z) {
        if (!contains(x, y, z) || !hasChunk(x, y, z)) {
            return MapImageLoader.VACUUM;
        }

        int properties = gameMap.getMapBlockProperties(x, y, z);
        if ((properties & EMPTY.flag) != 0) {
            return MapImageLoader.AIR;
        }
        if ((properties & LIQUID.flag) != 0) {
            return MapImageLoader.WATER;
        }
        if ((properties & FILLED.flag) != 0) {
            return MapImageLoader.DIRT;
        }
        return MapImageLoader.VACUUM;
    }

    @Override
    public void setTerrainType(int x, int y, int z, int terrainType) {
        if (!contains(x, y, z) || !hasChunk(x, y, z)) {
            return;
        }

        MapBlock block = gameMap.getMapBlock(x, y, z);
        block.setEmpty(terrainType == MapImageLoader.AIR);
        block.setLiquid(terrainType == MapImageLoader.WATER || terrainType == MapImageLoader.MAGMA);
        block.setFilled(terrainType == MapImageLoader.DIRT || terrainType == MapImageLoader.CLAY
                || terrainType == MapImageLoader.STONE || terrainType == MapImageLoader.SAND);
        gameMap.setMapBlock(x, y, z, block);
    }

    private boolean contains(int x, int y, int z) {
        return x >= 0 && x < getWidth() && y >= 0 && y < getHeight() && z >= 0 && z < getDepth();
    }

    private boolean hasChunk(int x, int y, int z) {
        int chunkX = Math.floorDiv(x, MapChunk.SIZE_X) * MapChunk.SIZE_X;
        int chunkY = Math.floorDiv(y, MapChunk.SIZE_Y) * MapChunk.SIZE_Y;
        int chunkZ = Math.floorDiv(z, MapChunk.SIZE_Z) * MapChunk.SIZE_Z;
        return loadedChunks.contains(new GameBlockPos(chunkX, chunkY, chunkZ));
    }
}
