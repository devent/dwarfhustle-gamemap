package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.math.ColorRGBA;

public enum TerrainType {
    AIR(1, ColorRGBA.Black),
    WATER(2, ColorRGBA.Blue),
    SAND(3, ColorRGBA.Yellow),
    DIRT(4, new ColorRGBA(0.5f, 0.3f, 0.15f, 1f)),
    STONE(5, ColorRGBA.Gray);

    public final int redValue;
    public final ColorRGBA color;

    TerrainType(int redValue, ColorRGBA color) {
        this.redValue = redValue;
        this.color = color;
    }

    public static TerrainType fromRed(int red) {
        switch (red) {
            case 1: return AIR;
            case 2: return WATER;
            case 3: return SAND;
            case 4: return DIRT;
            case 5: return STONE;
            default: return DIRT;
        }
    }
}