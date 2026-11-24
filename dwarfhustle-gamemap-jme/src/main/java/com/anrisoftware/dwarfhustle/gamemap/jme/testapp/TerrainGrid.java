package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.VertexBuffer;
import com.jme3.scene.instancing.InstancedNode;
import com.jme3.scene.shape.Box;
import com.jme3.util.BufferUtils;

public class TerrainGrid {

    public static final int CHUNK_SIZE = 32;
    private static final int MAX_BELOW_LAYERS = 1;
    private static final float DARKEN_STEP = 20.0f;

    private int cachedLayer = Integer.MIN_VALUE;

    private final AssetManager assetManager;
    private final Node root = new Node("terrainGrid");
    private final Box blockMesh = new Box(0.5f, 0.5f, 0.5f);

    private final int width;
    private final int height;
    private final int depth;

    private final Map<String, Material> materials = new HashMap<>();
    private final Map<String, TerrainChunk> chunkCache = new HashMap<>();

    public TerrainGrid(AssetManager assetManager, int width, int height, int depth) {
        this.assetManager = assetManager;
        this.width = width;
        this.height = height;
        this.depth = depth;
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

        int startLayer = Math.max(0, layer - MAX_BELOW_LAYERS);
        for (int renderLayer = layer; renderLayer >= startLayer; renderLayer--) {
            String key = chunkX + ":" + chunkZ + ":" + renderLayer + ":" + chunkWidth + ":" + chunkHeight;
            TerrainChunk chunk = chunkCache.remove(key);
            if (chunk != null) {
                root.detachChild(chunk.node);
            }
        }
    }

    public void rebuildVisibleChunks(int layer, MapImageLoader.MapData map, int startX, int startZ, int visibleWidth,
            int visibleHeight) {
        root.detachAllChildren();

        if (cachedLayer != layer) {
            chunkCache.clear();
            cachedLayer = layer;
        }

        int endX = Math.min(startX + visibleWidth, width);
        int endZ = Math.min(startZ + visibleHeight, height);

        root.setLocalTranslation(-(visibleWidth / 2f), 0f, -(visibleHeight / 2f));

        for (int renderLayer = layer + MAX_BELOW_LAYERS; renderLayer >= 0
                && (layer - renderLayer) < MAX_BELOW_LAYERS; renderLayer--) {
            System.out.printf("renderLayer: %d\n", renderLayer); // TODO
            for (int cz = startZ; cz < endZ; cz += visibleHeight) {
                for (int cx = startX; cx < endX; cx += visibleWidth) {
                    String key = cx + ":" + cz + ":" + renderLayer + ":" + visibleWidth + ":" + visibleHeight;
                    TerrainChunk chunk = chunkCache.get(key);
                    System.out.printf("%s = %s\n", key, chunk); // TODO
                    if (chunk == null) {
                        System.out.printf("[buildChunk] %s\n", key); // TODO
                        chunk = buildChunk(cx, cz, renderLayer, layer, map, visibleWidth, visibleHeight);
                        chunkCache.put(key, chunk);
                    }
                    root.attachChild(chunk.node);
                }
            }
        }
    }

    private TerrainChunk buildChunk(int chunkX, int chunkZ, int renderLayer, int currentLayer,
            MapImageLoader.MapData map, int chunkWidth, int chunkHeight) {

        TerrainChunk chunk = new TerrainChunk(chunkX, chunkZ, chunkX, chunkZ, chunkWidth, chunkHeight);

        Map<Integer, InstancedNode> opaqueByType = new HashMap<>();

        int chunkEndX = Math.min(chunkX + chunkWidth, map.width);
        int chunkEndZ = Math.min(chunkZ + chunkHeight, map.height);

        Map<Integer, List<Vector3f>> transparentVertsByType = new HashMap<>();
        Map<Integer, List<Integer>> transparentIndicesByType = new HashMap<>();

        for (int z = chunkZ; z < chunkEndZ; z++) {
            for (int x = chunkX; x < chunkEndX; x++) {
                int terrainType = map.getTerrainType(x, z, renderLayer);

                if (terrainType == MapImageLoader.VACUUM) {
                    continue;
                }

                if (terrainType == MapImageLoader.AIR
                        && isCoveredByHigherNonVacuum(map, x, z, renderLayer, currentLayer)) {
                    continue;
                }

                // IMPORTANT: find the first non-vacuum block above this one.
                // Transparent layers are treated as gaps, not blockers.
                int aboveType = findVisibleBlockAbove(map, x, z, renderLayer, currentLayer);

                boolean visible = isVisibleForLayer(terrainType, aboveType);
                if (!visible) {
                    continue;
                }

                int belowCurrentLayer = Math.max(0, renderLayer - currentLayer);

                if (isTransparentTerrain(terrainType)) {
                    appendTransparentTopFace(transparentVertsByType, transparentIndicesByType, x - chunkX, z - chunkZ,
                            -belowCurrentLayer, terrainType);
                } else {
                    Material mat = getMaterialForTerrainType(terrainType, belowCurrentLayer);
                    InstancedNode typeNode = opaqueByType.get(terrainType);
                    if (typeNode == null) {
                        String name = "type_" + terrainType + "_layer_" + renderLayer + "_chunk_" + chunkX + "_"
                                + chunkZ;
                        typeNode = new InstancedNode(name);
                        typeNode.setMaterial(mat);
                        opaqueByType.put(terrainType, typeNode);
                    }

                    Geometry block = new Geometry("block_" + x + "_" + z + "_" + renderLayer, blockMesh);
                    block.setMaterial(mat);
                    block.setLocalTranslation(x - chunkX + 0.5f, -belowCurrentLayer, z - chunkZ + 0.5f);
                    block.setQueueBucket(RenderQueue.Bucket.Opaque);
                    typeNode.attachChild(block);
                }
            }
        }

        for (InstancedNode typeNode : opaqueByType.values()) {
            typeNode.instance();
            typeNode.setQueueBucket(RenderQueue.Bucket.Opaque);
            chunk.opaqueNode.attachChild(typeNode);
        }

        System.out.println("transparentVertsByType: " + transparentVertsByType.size()); // TODO
        for (Map.Entry<Integer, List<Vector3f>> entry : transparentVertsByType.entrySet()) {
            int type = entry.getKey();
            List<Vector3f> verts = entry.getValue();
            List<Integer> indices = transparentIndicesByType.get(type);
            System.out.println("verts: " + verts.size()); // TODO

            if (verts == null || indices == null || verts.isEmpty()) {
                continue;
            }

            ColorRGBA color = terrainColorForType(type);

            Geometry transparentMesh = buildTransparentChunkGeometry(
                    "transparent_" + type + "_" + chunkX + "_" + chunkZ + "_" + renderLayer, verts, indices, color);

            chunk.transparentNode.attachChild(transparentMesh);
            System.out.println("transparentNode: " + chunk.transparentNode.getChildren().size()); // TODO
        }

        return chunk;
    }

    private int findVisibleBlockAbove(MapImageLoader.MapData map, int x, int z, int renderLayer, int currentLayer) {
        for (int y = renderLayer - 1; y >= currentLayer; y--) {
            int aboveType = map.getTerrainType(x, z, y);
            if (aboveType != MapImageLoader.VACUUM) {
                return aboveType;
            }
        }
        return MapImageLoader.VACUUM;
    }

    private boolean isHiddenByHigherTransparentSurface(MapImageLoader.MapData map, int x, int z, int renderLayer,
            int currentLayer) {
        for (int y = renderLayer - 1; y >= currentLayer; y--) {
            int aboveType = map.getTerrainType(x, z, y);
            if (aboveType == MapImageLoader.VACUUM) {
                continue;
            }
            return isGasTerrain(aboveType);
        }
        return false;
    }

    private boolean isVisibleForLayer(int terrainType, int aboveType) {
        // Nothing above: visible.
        if (aboveType == MapImageLoader.VACUUM) {
            return true;
        }

        // Transparent blocks are treated as gaps: they are never shown when anything
        // is above them. This allows the solid block below to show through.
        if (isGasTerrain(terrainType)) {
            return false;
        }

        // Liquid blocks are hidden by liquid blocks above them.
        if (isLiquidTerrain(terrainType)) {
            return !isLiquidTerrain(aboveType);
        }

        // Solid blocks are hidden by solid blocks above them.
        if (isSolid(terrainType)) {
            return !isSolid(aboveType);
        }

        // Non-solid, non-transparent blocks remain visible unless a solid block sits
        // above them.
        return !isSolid(aboveType);
    }

    private void appendTransparentTopFace(Map<Integer, List<Vector3f>> transparentVertsByType,
            Map<Integer, List<Integer>> transparentIndicesByType, float localX, float localZ, float worldY,
            int terrainType) {
        List<Vector3f> verts = transparentVertsByType.computeIfAbsent(terrainType, t -> new ArrayList<>());
        List<Integer> indices = transparentIndicesByType.computeIfAbsent(terrainType, t -> new ArrayList<>());

        int base = verts.size();
        float topY = worldY + 0.5f;

        Vector3f a = new Vector3f(localX, topY, localZ);
        Vector3f b = new Vector3f(localX + 1f, topY, localZ);
        Vector3f c = new Vector3f(localX + 1f, topY, localZ + 1f);
        Vector3f d = new Vector3f(localX, topY, localZ + 1f);

        verts.add(a);
        verts.add(b);
        verts.add(c);
        verts.add(d);

        indices.add(base + 0);
        indices.add(base + 1);
        indices.add(base + 2);

        indices.add(base + 0);
        indices.add(base + 2);
        indices.add(base + 3);

        System.out.println(); // TODO
        for (int i : indices) {
            System.out.print(verts.get(i) + "/"); // TODO
        }
        System.out.println(); // TODO
    }

    private Geometry buildTransparentChunkGeometry(String name, List<Vector3f> verts, List<Integer> indices,
            ColorRGBA color) {
        System.out.printf("[TerrainGrid.buildTransparentChunkGeometry()] name=%s vertices=%d indices=%d color=%s%n",
                name, verts.size(), indices.size(), color);
        Mesh mesh = new Mesh();

        float[] pos = new float[verts.size() * 3];
        int[] idx = new int[indices.size()];

        int i = 0;
        for (Vector3f v : verts) {
            pos[i++] = v.x;
            pos[i++] = v.y;
            pos[i++] = v.z;
        }

        i = 0;
        for (Integer value : indices) {
            idx[i++] = value;
        }

        mesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(pos));
        mesh.setBuffer(VertexBuffer.Type.Index, 1, BufferUtils.createIntBuffer(idx));
        mesh.updateBound();

        Geometry g = new Geometry(name, mesh);
        g.setLocalTranslation(0, 0.0f, 0);

        Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        mat.setColor("Color", color);
        mat.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        mat.getAdditionalRenderState().setDepthWrite(false);
        mat.getAdditionalRenderState().setDepthTest(true);
        mat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        g.setQueueBucket(RenderQueue.Bucket.Transparent);
        g.setMaterial(mat);

        return g;
    }

    private Material getMaterialForTerrainType(int terrainType, int belowCurrentLayer) {
        if (isGasTerrain(terrainType)) {
            belowCurrentLayer = 0;
        }

        String key = terrainType + ":" + belowCurrentLayer;
        Material mat = materials.get(key);
        if (mat == null) {
            ColorRGBA base = terrainColorForType(terrainType);
            ColorRGBA shaded = shadeForDepth(base, belowCurrentLayer);
            mat = createMaterial(assetManager, shaded);
            materials.put(key, mat);
        }
        return mat;
    }

    private static ColorRGBA shadeForDepth(ColorRGBA base, int belowCurrentLayer) {
        if (base.a < 1f) {
            return new ColorRGBA(base.r, base.g, base.b, base.a);
        }

        float r = clamp(base.r - (DARKEN_STEP * belowCurrentLayer), 0f, 1f);
        float g = clamp(base.g - (DARKEN_STEP * belowCurrentLayer), 0f, 1f);
        float b = clamp(base.b - (DARKEN_STEP * belowCurrentLayer), 0f, 1f);
        return new ColorRGBA(r, g, b, base.a);
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static boolean isSolid(int terrainType) {
        return terrainType == MapImageLoader.DIRT || terrainType == MapImageLoader.STONE
                || terrainType == MapImageLoader.SAND;
    }

    private static boolean isGasTerrain(int terrainType) {
        return terrainType == MapImageLoader.AIR;
    }

    private static boolean isLiquidTerrain(int terrainType) {
        return terrainType == MapImageLoader.WATER || terrainType == MapImageLoader.MAGMA;
    }

    private static boolean isTransparentTerrain(int terrainType) {
        return terrainType == MapImageLoader.AIR || terrainType == MapImageLoader.WATER
                || terrainType == MapImageLoader.MAGMA;
    }

    private static ColorRGBA terrainColorForType(int terrainType) {
        switch (terrainType) {
        case MapImageLoader.VACUUM:
            return ColorRGBA.Black;
        case MapImageLoader.AIR:
            return new ColorRGBA(0f, 1f, 1f, 0.25f);
        case MapImageLoader.WATER:
            return new ColorRGBA(0f, 0f, 1f, 0.55f);
        case MapImageLoader.SAND:
            return ColorRGBA.Yellow;
        case MapImageLoader.DIRT:
            return new ColorRGBA(0.55f, 0.33f, 0.12f, 1f);
        case MapImageLoader.CLAY:
            return new ColorRGBA(0.50f, 0.0f, 0.50f, 1f);
        case MapImageLoader.STONE:
            return ColorRGBA.Gray;
        case MapImageLoader.MAGMA:
            return new ColorRGBA(1f, 0f, 0f, 0.65f);
        default:
            return ColorRGBA.Black;
        }
    }

    private Material createMaterial(AssetManager assetManager, ColorRGBA color) {
        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setColor("Ambient", color.mult(0.25f));
        mat.setColor("Diffuse", color);
        mat.setColor("Specular", ColorRGBA.White);
        mat.setFloat("Shininess", 16f);
        mat.setBoolean("UseInstancing", true);

        if (color.a < 1f) {
            mat.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
            mat.getAdditionalRenderState().setDepthWrite(false);
            mat.getAdditionalRenderState().setDepthTest(true);
            mat.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);
        }

        return mat;
    }

    private boolean isCoveredByHigherNonVacuum(MapImageLoader.MapData map, int x, int z, int renderLayer,
            int currentLayer) {
        for (int y = renderLayer - 1; y >= currentLayer; y--) {
            int aboveType = map.getTerrainType(x, z, y);
            if (aboveType == MapImageLoader.VACUUM) {
                continue;
            }
            return true;
        }
        return false;
    }
}