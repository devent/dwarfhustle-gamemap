package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import java.util.HashMap;
import java.util.Map;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.instancing.InstancedNode;
import com.jme3.scene.shape.Box;

public class TerrainGrid {

    public static final int CHUNK_SIZE = 32;

    private final Node root = new Node("terrainGrid");
    private final Box blockMesh = new Box(0.5f, 0.5f, 0.5f);

    private final int width;
    private final int height;
    private final int depth;

    private final Map<Integer, Material> materials = new HashMap<>();
    private final Map<String, TerrainChunk> chunkCache = new HashMap<>();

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

    public void clear() {
        chunkCache.clear();
        root.detachAllChildren();
    }

    public void invalidateChunkAt(int x, int z, int layer) {
        int chunkX = (x / CHUNK_SIZE) * CHUNK_SIZE;
        int chunkZ = (z / CHUNK_SIZE) * CHUNK_SIZE;

        String key = chunkX + ":" + chunkZ + ":" + layer;
        TerrainChunk chunk = chunkCache.remove(key);
        if (chunk != null) {
            root.detachChild(chunk.node);
        }
    }

    public void rebuildVisibleChunks(int layer, MapImageLoader.MapData map, int startX, int startZ, int visibleWidth,
            int visibleHeight) {

        // Always re-create the visible set from current data to avoid duplicates.
        root.detachAllChildren();

        int endX = Math.min(startX + visibleWidth, width);
        int endZ = Math.min(startZ + visibleHeight, height);

        for (int chunkZ = startZ; chunkZ < endZ; chunkZ += CHUNK_SIZE) {
            for (int chunkX = startX; chunkX < endX; chunkX += CHUNK_SIZE) {
                String key = chunkX + ":" + chunkZ + ":" + layer;

                TerrainChunk chunk = chunkCache.get(key);
                if (chunk == null) {
                    chunk = buildChunk(chunkX, chunkZ, layer, map);
                    chunkCache.put(key, chunk);
                }

                root.attachChild(chunk.node);
            }
        }
    }

    private TerrainChunk buildChunk(int chunkX, int chunkZ, int layer, MapImageLoader.MapData map) {
        TerrainChunk chunk = new TerrainChunk(chunkX, chunkZ, chunkX, chunkZ, CHUNK_SIZE);

        Map<Integer, InstancedNode> perType = new HashMap<>();

        int chunkEndX = Math.min(chunkX + CHUNK_SIZE, width);
        int chunkEndZ = Math.min(chunkZ + CHUNK_SIZE, height);

        for (int z = chunkZ; z < chunkEndZ; z++) {
            for (int x = chunkX; x < chunkEndX; x++) {
                int terrainType = map.getTerrainType(x, z, layer);

                if (terrainType == MapImageLoader.VACUUM || terrainType == MapImageLoader.AIR) {
                    //continue;
                }

                Material mat = materials.get(terrainType);
                if (mat == null) {
                    continue;
                }

                InstancedNode typeNode = perType.get(terrainType);
                if (typeNode == null) {
                    typeNode = new InstancedNode("type_" + terrainType + "_chunk_" + chunkX + "_" + chunkZ);
                    typeNode.setMaterial(mat);
                    perType.put(terrainType, typeNode);
                }

                Geometry block = new Geometry("block_" + x + "_" + z, blockMesh);
                block.setMaterial(mat);
                block.setLocalTranslation(x, 0f, z);
                typeNode.attachChild(block);
            }
        }

        for (InstancedNode node : perType.values()) {
            node.instance();
            chunk.node.attachChild(node);
        }

        return chunk;
    }
}
