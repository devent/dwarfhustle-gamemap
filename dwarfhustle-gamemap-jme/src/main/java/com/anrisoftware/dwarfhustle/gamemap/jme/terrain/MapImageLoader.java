package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import java.awt.Color;
import java.awt.image.BufferedImage;

public class MapImageLoader {

    public static final int VACUUM = 0;
    public static final int AIR = 1;
    public static final int WATER = 2;
    public static final int SAND = 3;
    public static final int DIRT = 4;
    public static final int CLAY = 5;
    public static final int STONE = 6;
    public static final int MAGMA = 7;

    public static final class MapData implements TerrainMapData {
        public final int width;
        public final int height;
        public final int depth;
        public final byte[] terrain;

        public MapData(int width, int height, int depth) {
            this.width = width;
            this.height = height;
            this.depth = depth;
            this.terrain = new byte[width * height * depth];
        }

        public int getIndex(int x, int y, int z) {
            return ((z * height) + y) * width + x;
        }

        @Override
        public int getWidth() {
            return width;
        }

        @Override
        public int getHeight() {
            return height;
        }

        @Override
        public int getDepth() {
            return depth;
        }

        @Override
        public int getTerrainType(int x, int y, int z) {
            if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= depth) {
                return VACUUM;
            }
            return terrain[getIndex(x, y, z)] & 0xFF;
        }

        @Override
        public void setTerrainType(int x, int y, int z, int type) {
            if (x < 0 || x >= width || y < 0 || y >= height || z < 0 || z >= depth) {
                return;
            }
            terrain[getIndex(x, y, z)] = (byte) type;
        }
    }

    public static MapData load(BufferedImage image, int tileSize, int columns) {
        if (image == null) {
            throw new IllegalArgumentException("Image is null");
        }
        if (tileSize <= 0) {
            throw new IllegalArgumentException("tileSize must be > 0");
        }
        if (columns <= 0) {
            throw new IllegalArgumentException("columns must be > 0");
        }

        int imageWidth = image.getWidth();
        int imageHeight = image.getHeight();

        if (imageWidth % tileSize != 0 || imageHeight % tileSize != 0) {
            throw new IllegalArgumentException(
                "Image dimensions must be multiples of tileSize: " + tileSize
            );
        }

        int rows = imageHeight / tileSize;

        int width = tileSize;
        int height = tileSize;
        int depth = columns * rows;

        MapData map = new MapData(width, height, depth);

        for (int i = 0; i < map.terrain.length; i++) {
            map.terrain[i] = (byte) VACUUM;
        }

        int layer = 0;
        for (int row = 0; row < rows; row++) {
            for (int col = 0; col < columns; col++) {
                int tileX0 = col * tileSize;
                int tileY0 = row * tileSize;

                for (int y = 0; y < tileSize; y++) {
                    for (int x = 0; x < tileSize; x++) {
                        int imgX = tileX0 + x;
                        int imgY = tileY0 + y;

                        int argb = image.getRGB(imgX, imgY);
                        int terrainType = colorToTerrain(new Color(argb, true));

                        map.setTerrainType(x, y, layer, terrainType);
                    }
                }

                layer++;
            }
        }

        return map;
    }

    private static int colorToTerrain(Color color) {
        int r = color.getRed();
        int g = color.getGreen();
        int b = color.getBlue();

        if (r == 0 && g == 0 && b == 0) {
            return VACUUM;
        }
        if (r == 0 && g == 255 && b == 255) {
            return AIR;
        }
        if (r == 0 && g == 0 && b == 255) {
            return WATER;
        }
        if (r == 255 && g == 255 && b == 0) {
            return SAND;
        }
        if (r == 127 && g == 0 && b == 0) {
            return DIRT;
        }
        if (r == 137 && g == 68 && b == 6) {
            return DIRT;
        }
        if (r == 127 && g == 0 && b == 127) {
            return CLAY;
        }
        if (r == 178 && g == 178 && b == 178) {
            return STONE;
        }
        if (r == 127 && g == 127 && b == 127) {
            return STONE;
        }
        if (r == 76 && g == 76 && b == 76) {
            return STONE;
        }
        if (r == 255 && g == 0 && b == 0) {
            return MAGMA;
        }

        return VACUUM;
    }
}
