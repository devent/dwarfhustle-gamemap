package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;
public class HeightMapData {
    public int width;
    public int height;
    public int[] red;    // terrain type on each map pixel
    public short[] alpha; // height/heightmap value for each pixel

    public HeightMapData(int width, int height) {
        this.width = width;
        this.height = height;
        this.red = new int[width * height];
        this.alpha = new short[width * height];
    }
}