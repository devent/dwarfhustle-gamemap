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
package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.FileSystemNotFoundException;
import java.util.HashMap;
import java.util.Map;

/**
 * Sparse, on-demand chunk loader for a fixed-size world. World coords are [0,
 * worldSizeX) etc, and world size follows the imported image dimensions.
 *
 * Heightmap data: - alpha channel -> terrain height - red channel -> terrain
 * type
 */
public class BlockWorld {
    public int worldSizeX;
    public int worldSizeY;
    public int worldSizeZ;
    public int chunkSize;
    public int chunksX;
    public int chunksY;
    public int chunksZ;

    private static final int BASE_FLOOR_Y = 200;
    private static final int MAX_WORLD_Y = 511;

    private final Map<Long, Chunk> chunks = new HashMap<>();
    private double[][] heightMap = null;
    private int[][] terrainTypeMap = null;

    public BlockWorld(int worldSizeX, int worldSizeY, int worldSizeZ, int chunkSize) {
        this.worldSizeX = worldSizeX;
        this.worldSizeY = worldSizeY;
        this.worldSizeZ = worldSizeZ;
        this.chunkSize = chunkSize;
        recalcChunkCounts();
    }

    private void recalcChunkCounts() {
        this.chunksX = (int) Math.ceil(worldSizeX / (double) chunkSize);
        this.chunksY = (int) Math.ceil(worldSizeY / (double) chunkSize);
        this.chunksZ = (int) Math.ceil(worldSizeZ / (double) chunkSize);
    }

    public void setWorldSize(int width, int depth) {
        this.worldSizeX = width;
        this.worldSizeZ = depth;
        recalcChunkCounts();
    }

    private long pack(int cx, int cy, int cz) {
        return (((long) cx) & 0xFFFF) | ((((long) cy) & 0xFFFF) << 16) | ((((long) cz) & 0xFFFF) << 32);
    }

    public boolean inWorldBlock(int bx, int by, int bz) {
        return bx >= 0 && by >= 0 && bz >= 0 && bx < worldSizeX && by < worldSizeY && bz < worldSizeZ;
    }

    public Chunk getOrCreateChunk(int cx, int cy, int cz) {
        if (cx < 0 || cy < 0 || cz < 0 || cx >= chunksX || cy >= chunksY || cz >= chunksZ) {
            return null;
        }
        long key = pack(cx, cy, cz);
        return chunks.computeIfAbsent(key, k -> generateChunk(cx, cy, cz));
    }

    /**
     * Generates one chunk using: - alpha channel -> world height above the base
     * floor at Y=200 - red channel -> terrain type
     *
     * valid terrain: 0..16383 -> AIR (1) 16384..32767 -> GRASS (2) 32768..49151 ->
     * DIRT (3) 49152..65535 -> STONE (4)
     */
    private Chunk generateChunk(int cx, int cy, int cz) {
        Chunk chunk = new Chunk(cx, cy, cz, chunkSize);

        int baseX = cx * chunkSize;
        int baseY = cy * chunkSize;
        int baseZ = cz * chunkSize;

        for (int x = 0; x < chunkSize; x++) {
            for (int z = 0; z < chunkSize; z++) {
                int gx = baseX + x;
                int gz = baseZ + z;

                if (gx >= worldSizeX || gz >= worldSizeZ) {
                    continue;
                }

                int terrainType = terrainTypeAt(gx, gz);

                // AIR => no visible terrain
                if (terrainType == 1) {
                    for (int y = 0; y < chunkSize; y++) {
                        chunk.setBlock(x, y, z, (byte) 0);
                    }
                    continue;
                }

                // alpha-derived height above the base floor
                double heightAboveBase = rawHeightAt(gx, gz); // 0..311
                int terrainTop = BASE_FLOOR_Y + (int) Math.round(heightAboveBase);
                terrainTop = Math.max(BASE_FLOOR_Y, Math.min(MAX_WORLD_Y, terrainTop));

                for (int y = 0; y < chunkSize; y++) {
                    int gy = baseY + y;
                    byte id = 0;

                    // all blocks from 200 up to terrainTop are solid
                    if (gy >= BASE_FLOOR_Y && gy <= terrainTop) {
                        id = (byte) terrainType;
                    }

                    chunk.setBlock(x, y, z, id);
                }
            }
        }

        return chunk;
    }

    public byte getBlockAt(int bx, int by, int bz) {
        if (!inWorldBlock(bx, by, bz))
            return 0;

        int cx = bx / chunkSize;
        int cy = by / chunkSize;
        int cz = bz / chunkSize;

        Chunk c = getOrCreateChunk(cx, cy, cz);
        if (c == null)
            return 0;

        int lx = bx - cx * chunkSize;
        int ly = by - cy * chunkSize;
        int lz = bz - cz * chunkSize;
        return c.getBlock(lx, ly, lz);
    }

    public double rawHeightAt(int gx, int gz) {
        if (heightMap != null) {
            if (gx < 0)
                gx = 0;
            if (gz < 0)
                gz = 0;
            if (gx >= worldSizeX)
                gx = worldSizeX - 1;
            if (gz >= worldSizeZ)
                gz = worldSizeZ - 1;
            return heightMap[gx][gz];
        }

        // fallback
        return 64 + 40 * Math.sin(gx * 0.01) + 30 * Math.cos(gz * 0.013);
    }

    public int terrainTypeAt(int gx, int gz) {
        if (terrainTypeMap != null) {
            if (gx < 0)
                gx = 0;
            if (gz < 0)
                gz = 0;
            if (gx >= worldSizeX)
                gx = worldSizeX - 1;
            if (gz >= worldSizeZ)
                gz = worldSizeZ - 1;
            return terrainTypeMap[gx][gz];
        }

        return 2; // default grass
    }

    /**
     * 16-bit PNG model: - alpha channel: 0..65535 => terrain height above base
     * floor - red channel: 0..65535 => terrain type
     *
     * alpha range: 0..65535 -> heightAboveBase range: 0..(511 - 200) red ranges:
     * 0..16383 = AIR 16384..32767 = GRASS 32768..49151 = DIRT 49152..65535 = STONE
     */
    public boolean loadHeightMap(BufferedImage img) throws IOException {
        if (img == null) {
            throw new IOException("BufferedImage is null");
        }

        if (img.getWidth() < 64 || img.getHeight() < 64) {
            throw new IOException("Image too small: minimum accepted size is 64x64");
        }

        setWorldSize(img.getWidth(), img.getHeight());

        Raster r = img.getRaster();
        int bands = r.getNumBands();
        if (bands < 4) {
            throw new IOException("Image does not contain an alpha channel — an RGBA PNG is required.");
        }

        int bits = r.getSampleModel().getSampleSize(0);
        int maxSample = (bits >= 31) ? Integer.MAX_VALUE : ((1 << bits) - 1);

        double[][] newHeightMap = new double[worldSizeX][worldSizeZ];
        int[][] newTerrainTypeMap = new int[worldSizeX][worldSizeZ];

        for (int x = 0; x < worldSizeX; x++) {
            for (int z = 0; z < worldSizeZ; z++) {
                double alphaSample = r.getSample(x, z, 3); // alpha 0..65535
                double alphaNormalized = (maxSample > 0) ? (alphaSample / (double) maxSample) : 0.0;

                // Map full 16-bit alpha to 0..311 above the base floor (200..511)
                newHeightMap[x][z] = alphaNormalized * (MAX_WORLD_Y - BASE_FLOOR_Y);

                int redSample = r.getSample(x, z, 0); // red 0..65535
                newTerrainTypeMap[x][z] = mapRedToTerrainType(redSample);
            }
        }

        this.heightMap = newHeightMap;
        this.terrainTypeMap = newTerrainTypeMap;

        synchronized (chunks) {
            chunks.clear();
        }
        return true;
    }

    public boolean loadHeightMap(InputStream in) throws IOException {
        BufferedImage img = ImageIO.read(in);
        if (img == null) {
            throw new IOException("Unsupported image format or cannot read stream");
        }
        return loadHeightMap(img);
    }

    private static int mapRedToTerrainType(int redSample) {
        if (redSample < 8192)
            return 1; // AIR
        if (redSample < 16384)
            return 2; // WATER
        if (redSample < 32768)
            return 3; // GRASS
        if (redSample < 49152)
            return 4; // DIRT
        return 5; // STONE
    }

    public void clearHeightMap() {
        this.heightMap = null;
        this.terrainTypeMap = null;
        synchronized (chunks) {
            chunks.clear();
        }
    }
}
