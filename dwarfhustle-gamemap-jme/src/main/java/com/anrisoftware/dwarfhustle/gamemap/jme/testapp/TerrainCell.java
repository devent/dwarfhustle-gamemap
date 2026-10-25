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
    public boolean visible;

    public void setMaterial(Material mat) {
        block.setMaterial(mat);
    }
}
