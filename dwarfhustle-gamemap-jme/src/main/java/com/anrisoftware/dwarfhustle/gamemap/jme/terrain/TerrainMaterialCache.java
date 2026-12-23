package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import java.util.HashMap;
import java.util.Map;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;

public class TerrainMaterialCache {
    private final Map<Integer, Material> materials = new HashMap<>();

    public TerrainMaterialCache(AssetManager as) {
        for (TerrainType type : TerrainType.values()) {
            Material mat = new Material(as, "Common/MatDefs/Misc/Unshaded.j3md");
            mat.setColor("Color", type.color);
            materials.put(type.redValue, mat);
        }
    }

    public Material get(int redValue) {
        TerrainType t = TerrainType.fromRed(redValue);
        return materials.getOrDefault(t.redValue, materials.get(TerrainType.DIRT.redValue));
    }
}