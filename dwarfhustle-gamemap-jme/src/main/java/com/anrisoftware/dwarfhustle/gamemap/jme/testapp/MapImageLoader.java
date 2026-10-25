package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import java.awt.image.BufferedImage;

public class MapImageLoader {

    public static final int MAX_DEPTH = 512;
    public static final int AIR = 0;

    public static final class MapData {
        public final int width;
        public final int height;
        public final int depth;
        public final byte[] terrain; // 0 = air, 1..5 = terrain type

        public MapData(int width, int height, int depth) {
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.terrain = new byte[width * height * depth];
        }

        public int getIndex(int x, int y, int z) {
            return ((z * height) + y) * width + x;
        }

        public int getTerrainType(int x, int y, int z) {
            if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= depth) {
                return AIR;
            }
            return terrain[getIndex(x, y, z)] & 0xFF;
        }

        public void setTerrainType(int x, int y, int z, int type) {
            if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= depth) {
                return;
            }
            terrain[getIndex(x, y, z)] = (byte) type;
        }
    }

    public static MapData load(BufferedImage image) {
        if (image == null) {
            throw new IllegalArgumentException("Image is null");
        }

        int width = Math.min(image.getWidth(), 512);
        int height = Math.min(image.getHeight(), 512);

        MapData map = new MapData(width, height, MAX_DEPTH);

        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int argb = image.getRGB(x, y);

                int alpha8 = (argb >>> 24) & 0xFF;
                int red8 = (argb >>> 16) & 0xFF;

                int terrainType = clampRed(red8);
                int filledLayers = alphaToDepth(alpha8);

                for (int z = 0; z < filledLayers; z++) {
                    map.setTerrainType(x, y, z, terrainType);
                }
            }
        }

        return map;
    }

    private static int clampRed(int value) {
        if (value < 1) {
            return AIR;
        }
        if (value > 5) {
            return 5;
        }
        return value;
    }

    private static int alphaToDepth(int alpha8) {
        // alpha=0 -> top / shallow
        // alpha=255 -> bottom / deep
        // 512 max depth
        float norm = (alpha8 & 0xFF) / 255f;
        int depth = Math.round(norm * MAX_DEPTH);

        if (depth < 0) {
            return 0;
        }
        if (depth > MAX_DEPTH) {
            return MAX_DEPTH;
        }
        return depth;
    }
}
