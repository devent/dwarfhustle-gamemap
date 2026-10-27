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

    public void invalidateChunkAt(int x, int z, int layer, int chunkWidth, int chunkHeight) {
        int chunkX = (x / chunkWidth) * chunkWidth;
        int chunkZ = (z / chunkHeight) * chunkHeight;

        String key = chunkX + ":" + chunkZ + ":" + layer + ":" + chunkWidth + ":" + chunkHeight;

        TerrainChunk chunk = chunkCache.remove(key);
        if (chunk != null) {
            root.detachChild(chunk.node);
        }
    }

    public void rebuildVisibleChunks(int layer, MapImageLoader.MapData map, int startX, int startZ, int visibleWidth,
            int visibleHeight) {
        root.detachAllChildren();

        int endX = Math.min(startX + visibleWidth, width);
        int endZ = Math.min(startZ + visibleHeight, height);

        // center the visible window in local scene space
        root.setLocalTranslation(-(visibleWidth / 2f), 0f, -(visibleHeight / 2f));

        for (int cz = startZ; cz < endZ; cz += visibleHeight) {
            for (int cx = startX; cx < endX; cx += visibleWidth) {
                String key = cx + ":" + cz + ":" + layer + ":" + visibleWidth + ":" + visibleHeight;
                TerrainChunk chunk = chunkCache.get(key);
                if (chunk == null) {
                    chunk = buildChunk(cx, cz, layer, map, visibleWidth, visibleHeight);
                    chunkCache.put(key, chunk);
                }
                root.attachChild(chunk.node);
            }
        }
    }

    private TerrainChunk buildChunk(int chunkX, int chunkZ, int layer, MapImageLoader.MapData map, int chunkWidth,
            int chunkHeight) {

        TerrainChunk chunk = new TerrainChunk(chunkX, chunkZ, chunkX, chunkZ, chunkWidth, chunkHeight);

        Map<Integer, InstancedNode> perType = new HashMap<>();

        int chunkEndX = Math.min(chunkX + chunkWidth, map.width);
        int chunkEndZ = Math.min(chunkZ + chunkHeight, map.height);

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
                    String name = "type_" + terrainType + "_chunk_" + chunkX + "_" + chunkZ;
                    typeNode = new InstancedNode(name);
                    typeNode.setMaterial(mat);
                    perType.put(terrainType, typeNode);
                }

                Geometry block = new Geometry("block_" + x + "_" + z, blockMesh);
                block.setMaterial(mat);
                block.setLocalTranslation(x - chunkX, 0f, z - chunkZ);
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
