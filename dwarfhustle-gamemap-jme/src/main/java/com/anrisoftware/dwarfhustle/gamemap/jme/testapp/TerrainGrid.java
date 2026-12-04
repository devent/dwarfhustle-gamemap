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
import com.jme3.util.BufferUtils;

public class TerrainGrid {

    public static final int CHUNK_SIZE = 32;
    private static final int MAX_BELOW_LAYERS = 20;
    private static final float DARKEN_STEP = 20.0f;

    private int cachedLayer = Integer.MIN_VALUE;

    private final AssetManager assetManager;
    private final Node root = new Node("terrainGrid");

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
            int visibleHeight, float cameraHeight) {
        root.detachAllChildren();

        if (cachedLayer != layer) {
            chunkCache.clear();
            cachedLayer = layer;
        }

        float baseCenterX = startX + visibleWidth / 2f;
        float baseCenterZ = startZ + visibleHeight / 2f;

        root.setLocalTranslation(-(visibleWidth / 2f), 0f, -(visibleHeight / 2f));

        for (int renderLayer = layer + MAX_BELOW_LAYERS; renderLayer >= layer; renderLayer--) {
            int depth = renderLayer - layer;
            float perspectiveScale = (cameraHeight + depth) / cameraHeight;

            int layerWidth = Math.min(map.width, Math.max(1, (int) Math.ceil(visibleWidth * perspectiveScale)));
            int layerHeight = Math.min(map.height, Math.max(1, (int) Math.ceil(visibleHeight * perspectiveScale)));

            int layerStartX = clamp(Math.round(baseCenterX - layerWidth / 2f), 0, map.width - layerWidth);
            int layerStartZ = clamp(Math.round(baseCenterZ - layerHeight / 2f), 0, map.height - layerHeight);

            Node layerNode = new Node("terrainLayer_" + renderLayer);
            layerNode.setLocalTranslation(layerStartX - startX, 0f, layerStartZ - startZ);
            root.attachChild(layerNode);

            for (int cz = layerStartZ; cz < layerStartZ + layerHeight; cz += layerHeight) {
                for (int cx = layerStartX; cx < layerStartX + layerWidth; cx += layerWidth) {
                    String key = cx + ":" + cz + ":" + renderLayer + ":" + layerWidth + ":" + layerHeight;

                    TerrainChunk chunk = chunkCache.get(key);
                    if (chunk == null) {
                        chunk = buildChunk(cx, cz, renderLayer, layer, map, layerStartX, layerStartZ, layerWidth,
                                layerHeight);
                        chunkCache.put(key, chunk);
                    }

                    layerNode.attachChild(chunk.node);
                }
            }
        }
    }

    private TerrainChunk buildChunk(int chunkX, int chunkZ, int renderLayer, int currentLayer,
            MapImageLoader.MapData map, int layerStartX, int layerStartZ, int chunkWidth, int chunkHeight) {

        TerrainChunk chunk = new TerrainChunk(chunkX - layerStartX, chunkZ - layerStartZ, chunkX, chunkZ, chunkWidth,
                chunkHeight);

        Map<Integer, OpaqueMeshData> opaqueByType = new HashMap<>();

        int chunkEndX = Math.min(chunkX + chunkWidth, map.width);
        int chunkEndZ = Math.min(chunkZ + chunkHeight, map.height);

        Map<Integer, List<Vector3f>> waterVertsByType = new HashMap<>();
        Map<Integer, List<Integer>> waterIndicesByType = new HashMap<>();

        Map<Integer, List<Vector3f>> transparentVertsByType = new HashMap<>();
        Map<Integer, List<Integer>> transparentIndicesByType = new HashMap<>();

        int belowCurrentLayer = Math.max(0, renderLayer - currentLayer);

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

                int aboveType = findVisibleBlockAbove(map, x, z, renderLayer, currentLayer);
                boolean visible = isVisibleForLayer(terrainType, aboveType);
                if (!visible) {
                    continue;
                }

                if (isTransparentTerrain(terrainType)) {
                    if (terrainType == MapImageLoader.WATER) {
                        appendTransparentTopFace(waterVertsByType, waterIndicesByType, x - chunkX, z - chunkZ,
                                -belowCurrentLayer, terrainType);
                    } else if (isTransparentTerrain(terrainType)) {
                        appendTransparentTopFace(transparentVertsByType, transparentIndicesByType, x - chunkX,
                                z - chunkZ, -belowCurrentLayer, terrainType);
                    }
                } else {
                    OpaqueMeshData meshData = opaqueByType.computeIfAbsent(terrainType,
                            ignored -> new OpaqueMeshData());

                    float localX = x - chunkX + 0.5f;
                    float localZ = z - chunkZ + 0.5f;
                    float centerY = -belowCurrentLayer;

                    boolean sameLeft = sameTerrainAt(map, x - 1, z, renderLayer, terrainType);
                    boolean sameRight = sameTerrainAt(map, x + 1, z, renderLayer, terrainType);
                    boolean sameBack = sameTerrainAt(map, x, z - 1, renderLayer, terrainType);
                    boolean sameFront = sameTerrainAt(map, x, z + 1, renderLayer, terrainType);

                    appendBlockExposedFaces(meshData, localX, centerY, localZ, !sameLeft, !sameRight, true, true,
                            !sameBack, !sameFront);
                }
            }
        }

        for (Map.Entry<Integer, OpaqueMeshData> entry : opaqueByType.entrySet()) {
            int terrainType = entry.getKey();
            OpaqueMeshData data = entry.getValue();

            if (data.indices.isEmpty()) {
                continue;
            }

            Mesh mesh = data.toMesh();
            Geometry geometry = new Geometry("opaque_" + terrainType + "_" + chunkX + "_" + chunkZ + "_" + renderLayer,
                    mesh);
            geometry.setMaterial(getMaterialForTerrainType(terrainType, Math.max(0, renderLayer - currentLayer)));
            geometry.setQueueBucket(RenderQueue.Bucket.Opaque);
            chunk.opaqueNode.attachChild(geometry);
        }

        for (Map.Entry<Integer, List<Vector3f>> entry : waterVertsByType.entrySet()) {
            int type = entry.getKey();
            List<Vector3f> verts = entry.getValue();
            List<Integer> indices = waterIndicesByType.get(type);

            Geometry geometry = buildTransparentChunkGeometry("water_" + chunkX + "_" + chunkZ + "_" + renderLayer,
                    verts, indices, terrainColorForType(type));

            geometry.setUserData("terrainType", type);
            chunk.waterNode.attachChild(geometry);
        }

        for (Map.Entry<Integer, List<Vector3f>> entry : transparentVertsByType.entrySet()) {
            int type = entry.getKey();
            List<Vector3f> verts = entry.getValue();
            List<Integer> indices = transparentIndicesByType.get(type);

            Geometry geometry = buildTransparentChunkGeometry(
                    "transparent_" + type + "_" + chunkX + "_" + chunkZ + "_" + renderLayer, verts, indices,
                    terrainColorForType(type));
            geometry.setUserData("terrainType", type);

            chunk.transparentNode.attachChild(geometry);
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

        // Liquid blocks are hidden by solid blocks above them.
        if (isLiquidTerrain(terrainType)) {
            return !isSolid(aboveType);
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
    }

    private Geometry buildTransparentChunkGeometry(String name, List<Vector3f> verts, List<Integer> indices,
            ColorRGBA color) {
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

    private static int clamp(int value, int min, int max) {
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
            return new ColorRGBA(200.2f / 255f, 200.6f / 255f, 255f / 255f, 0.5f);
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
        mat.setBoolean("UseInstancing", false);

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

    private boolean sameTerrainAt(MapImageLoader.MapData map, int x, int z, int layer, int terrainType) {
        return x >= 0 && x < map.width && z >= 0 && z < map.height && map.getTerrainType(x, z, layer) == terrainType;
    }

    private static void appendBlockExposedFaces(OpaqueMeshData mesh, float x, float y, float z, boolean left,
            boolean right, boolean bottom, boolean top, boolean back, boolean front) {

        float h = 0.5f;

        if (right) {
            mesh.addFace(x + h, y - h, z - h, x + h, y + h, z - h, x + h, y + h, z + h, x + h, y - h, z + h, 1, 0, 0);
        }
        if (left) {
            mesh.addFace(x - h, y - h, z + h, x - h, y + h, z + h, x - h, y + h, z - h, x - h, y - h, z - h, -1, 0, 0);
        }
        if (top) {
            mesh.addFace(x - h, y + h, z - h, x - h, y + h, z + h, x + h, y + h, z + h, x + h, y + h, z - h, 0, 1, 0);
        }
        if (bottom) {
            mesh.addFace(x - h, y - h, z + h, x - h, y - h, z - h, x + h, y - h, z - h, x + h, y - h, z + h, 0, -1, 0);
        }
        if (front) {
            mesh.addFace(x + h, y - h, z + h, x + h, y + h, z + h, x - h, y + h, z + h, x - h, y - h, z + h, 0, 0, 1);
        }
        if (back) {
            mesh.addFace(x - h, y - h, z - h, x - h, y + h, z - h, x + h, y + h, z - h, x + h, y - h, z - h, 0, 0, -1);
        }
    }

}