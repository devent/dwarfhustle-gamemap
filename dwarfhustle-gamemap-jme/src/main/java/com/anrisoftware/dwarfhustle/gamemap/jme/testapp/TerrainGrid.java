package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import java.util.HashMap;
import java.util.Map;

import com.jme3.asset.AssetManager;
import com.jme3.material.MatParam;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.instancing.InstancedNode;
import com.jme3.scene.shape.Box;

public class TerrainGrid {

    private final Node root = new Node("terrainGrid");
    private final Box blockMesh = new Box(0.5f, 0.5f, 0.5f);

    private final int width;
    private final int height;
    private final int depth;

    private final Map<Integer, Material> materials = new HashMap<>();
    private final Map<Integer, InstancedNode> typeNodes = new HashMap<>();

    public TerrainGrid(AssetManager assetManager, int width, int height, int depth) {
        this.width = width;
        this.height = height;
        this.depth = depth;

        initMaterials(assetManager);
        root.setLocalTranslation(-(width / 2f), 0f, -(height / 2f));
    }

    private void initMaterials(AssetManager assetManager) {
        materials.put(MapImageLoader.VACUUM, createMaterial(assetManager, ColorRGBA.Black));
        materials.put(MapImageLoader.AIR, createMaterial(assetManager, ColorRGBA.Cyan));
        materials.put(MapImageLoader.WATER, createMaterial(assetManager, ColorRGBA.Blue));
        materials.put(MapImageLoader.SAND, createMaterial(assetManager, ColorRGBA.Yellow));
        materials.put(MapImageLoader.DIRT, createMaterial(assetManager, new ColorRGBA(0.55f, 0.33f, 0.12f, 1f)));
        materials.put(MapImageLoader.STONE, createMaterial(assetManager, ColorRGBA.Gray));
        materials.put(MapImageLoader.MAGMA, createMaterial(assetManager, ColorRGBA.Red));
    }

    private Material createMaterial(AssetManager assetManager, ColorRGBA color) {
        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
        mat.setBoolean("UseInstancing", true);
        return mat;
    }

    public Node getNode() {
        return root;
    }

    public void rebuildLayer(int layer, MapImageLoader.MapData map) {
        root.detachAllChildren();
        typeNodes.clear();

        for (int z = 0; z < height; z++) {
            for (int x = 0; x < width; x++) {
                int terrainType = map.getTerrainType(x, z, layer);

                System.out.printf("%d/%d/%d type: %d\n", x, z, layer, terrainType);

                if (terrainType == MapImageLoader.VACUUM || terrainType == MapImageLoader.AIR) {
                    // continue;
                }

                Material mat = materials.get(terrainType);
                if (mat == null) {
                    System.err.println("Unknown terrain type: " + terrainType + " at layer " + layer);
                    continue;
                }

                InstancedNode instancedNode = typeNodes.get(terrainType);
                if (instancedNode == null) {
                    instancedNode = new InstancedNode("layer_" + layer + "_type_" + terrainType);
                    instancedNode.setMaterial(mat);
                    typeNodes.put(terrainType, instancedNode);
                }

                Geometry block = new Geometry("block_" + x + "_" + z, blockMesh);
                block.setMaterial(mat);
                block.setLocalTranslation(x, 0f, z);
                instancedNode.attachChild(block);
            }
        }

        for (InstancedNode node : typeNodes.values()) {
            node.instance();
            root.attachChild(node);
        }
    }
}
