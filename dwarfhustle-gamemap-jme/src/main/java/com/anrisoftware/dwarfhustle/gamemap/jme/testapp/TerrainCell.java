package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.material.Material;
import com.jme3.scene.Geometry;

public class TerrainCell {
    public int mapX;
    public int mapY;
    public int terrainTypeRed;
    public short alpha;
    public Geometry block;
    public Material material;
    public int belowCurrentLayer; // 0 = current layer, 1..3 = how many layers below current
    public boolean solid;        // true for dirt/stone/sand
    public boolean visible;      // false when hidden by solid block above it
    
    public void setMaterial(Material mat) {
        block.setMaterial(mat);
    }
}
