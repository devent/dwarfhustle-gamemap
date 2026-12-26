package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.material.RenderState;
import com.jme3.material.RenderState.BlendMode;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Plane;
import com.jme3.math.Vector3f;
import com.jme3.renderer.ViewPort;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.Node;
import com.jme3.scene.Spatial;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;
import com.jme3.water.SimpleWaterProcessor;

import lombok.Data;
import lombok.ToString;

@ToString(onlyExplicitlyIncluded = true)
public class TerrainGrid {

    @Data
    private static final class LiquidProcessorKey {
        private final int terrainType;
        private final int depth;
    }

    public static final int CHUNK_SIZE = 32;
    private static final int MAX_BELOW_LAYERS = 1;
    private static final float DARKEN_STEP = 20.0f;

    private int cachedLayer = Integer.MIN_VALUE;

    private final AssetManager assetManager;
    private final Node root = new Node("terrainGrid");

    @ToString.Include
    private final int width;

    @ToString.Include
    private final int height;

    @ToString.Include
    private final int depth;

    private final Map<String, Material> materials = new HashMap<>();
    private final Map<String, TerrainChunk> chunkCache = new HashMap<>();

    private ViewPort liquidViewPort;
    private Spatial reflectionScene;
    private final Map<LiquidProcessorKey, SimpleWaterProcessor> liquidProcessors = new HashMap<>();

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

    public void rebuildVisibleChunks(int layer, TerrainMapData map, int startX, int startZ, int visibleWidth,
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

            int layerWidth = Math.min(map.getWidth(), Math.max(1, (int) Math.ceil(visibleWidth * perspectiveScale)));
            int layerHeight = Math.min(map.getHeight(), Math.max(1, (int) Math.ceil(visibleHeight * perspectiveScale)));

            int layerStartX = clamp(Math.round(baseCenterX - layerWidth / 2f), 0, map.getWidth() - layerWidth);
            int layerStartZ = clamp(Math.round(baseCenterZ - layerHeight / 2f), 0, map.getHeight() - layerHeight);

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

    private TerrainChunk buildChunk(int chunkX, int chunkZ, int renderLayer, int currentLayer, TerrainMapData map,
            int layerStartX, int layerStartZ, int chunkWidth, int chunkHeight) {

        TerrainChunk chunk = new TerrainChunk(chunkX - layerStartX, chunkZ - layerStartZ, chunkX, chunkZ, chunkWidth,
                chunkHeight);

        Map<Integer, OpaqueMeshData> opaqueByType = new HashMap<>();

        int chunkEndX = Math.min(chunkX + chunkWidth, map.getWidth());
        int chunkEndZ = Math.min(chunkZ + chunkHeight, map.getHeight());

        Map<Integer, List<Vector3f>> surfaceVertsByType = new HashMap<>();
        Map<Integer, List<Integer>> surfaceIndicesByType = new HashMap<>();

        Map<Integer, List<Vector3f>> liquidEffectVertsByType = new HashMap<>();
        Map<Integer, List<Integer>> liquidEffectIndicesByType = new HashMap<>();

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
                    appendTransparentTopFace(surfaceVertsByType, surfaceIndicesByType, x - chunkX, z - chunkZ,
                            -belowCurrentLayer, terrainType, 0f);

                    if (terrainType == MapImageLoader.WATER || terrainType == MapImageLoader.MAGMA) {
                        appendTransparentTopFace(liquidEffectVertsByType, liquidEffectIndicesByType, x - chunkX,
                                z - chunkZ, -belowCurrentLayer, terrainType, 0.01f);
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

        for (Map.Entry<Integer, List<Vector3f>> entry : surfaceVertsByType.entrySet()) {
            int type = entry.getKey();
            List<Vector3f> verts = entry.getValue();
            List<Integer> indices = surfaceIndicesByType.get(type);

            Geometry surface = buildSurfaceGeometry("surface_" + type + "_" + chunkX + "_" + chunkZ + "_" + renderLayer,
                    verts, indices, createTransparentSurfaceMaterial(terrainColorForType(type)));

            chunk.transparentNode.attachChild(surface);
        }

        for (Map.Entry<Integer, List<Vector3f>> entry : liquidEffectVertsByType.entrySet()) {
            int type = entry.getKey();
            List<Vector3f> verts = entry.getValue();
            List<Integer> indices = liquidEffectIndicesByType.get(type);

            Geometry effect = new Geometry("liquid_effect_" + type + "_" + chunkX + "_" + chunkZ + "_" + renderLayer,
                    createSurfaceMesh(verts, indices));

            effect.setMaterial(getLiquidProcessor(type, belowCurrentLayer).getMaterial());
            effect.setQueueBucket(RenderQueue.Bucket.Transparent);
            chunk.liquidNode.attachChild(effect);
        }

        return chunk;
    }

    private int findVisibleBlockAbove(TerrainMapData map, int x, int z, int renderLayer, int currentLayer) {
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

    private void appendTransparentTopFace(Map<Integer, List<Vector3f>> vertsByType,
            Map<Integer, List<Integer>> indicesByType, float localX, float localZ, float worldY, int terrainType,
            float surfaceOffset) {
        List<Vector3f> verts = vertsByType.computeIfAbsent(terrainType, ignored -> new ArrayList<>());
        List<Integer> indices = indicesByType.computeIfAbsent(terrainType, ignored -> new ArrayList<>());

        appendTransparentTopFace(verts, indices, localX, localZ, worldY, surfaceOffset);
    }

    private void appendTransparentTopFace(List<Vector3f> verts, List<Integer> indices, float localX, float localZ,
            float worldY, float surfaceOffset) {

        int base = verts.size();
        float topY = worldY + 0.5f + surfaceOffset;

        verts.add(new Vector3f(localX, topY, localZ));
        verts.add(new Vector3f(localX + 1, topY, localZ));
        verts.add(new Vector3f(localX + 1, topY, localZ + 1));
        verts.add(new Vector3f(localX, topY, localZ + 1));

        // Upward-facing winding.
        indices.add(base);
        indices.add(base + 2);
        indices.add(base + 1);
        indices.add(base);
        indices.add(base + 3);
        indices.add(base + 2);
    }

    private Material createTransparentSurfaceMaterial(ColorRGBA color) {
        Material material = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        material.setColor("Color", color);

        material.getAdditionalRenderState().setBlendMode(BlendMode.Alpha);
        material.getAdditionalRenderState().setDepthTest(true);
        material.getAdditionalRenderState().setDepthWrite(false);
        material.getAdditionalRenderState().setFaceCullMode(RenderState.FaceCullMode.Off);

        return material;
    }

    private Geometry buildSurfaceGeometry(String name, List<Vector3f> verts, List<Integer> indices, Material material) {
        Mesh mesh = createSurfaceMesh(verts, indices);
        Geometry geometry = new Geometry(name, mesh);
        geometry.setMaterial(material);
        geometry.setQueueBucket(RenderQueue.Bucket.Transparent);
        return geometry;
    }

    private Mesh createSurfaceMesh(List<Vector3f> verts, List<Integer> indices) {
        Mesh mesh = new Mesh();

        float[] positions = new float[verts.size() * 3];
        float[] normals = new float[verts.size() * 3];
        float[] texCoords = new float[verts.size() * 2];
        int[] indexArray = new int[indices.size()];

        int p = 0;
        int n = 0;
        int t = 0;
        for (Vector3f vertex : verts) {
            positions[p++] = vertex.x;
            positions[p++] = vertex.y;
            positions[p++] = vertex.z;

            normals[n++] = 0f;
            normals[n++] = 1f;
            normals[n++] = 0f;

            texCoords[t++] = vertex.x;
            texCoords[t++] = vertex.z;
        }

        for (int i = 0; i < indices.size(); i++) {
            indexArray[i] = indices.get(i);
        }

        mesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(positions));
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, BufferUtils.createFloatBuffer(normals));
        mesh.setBuffer(VertexBuffer.Type.TexCoord, 2, BufferUtils.createFloatBuffer(texCoords));
        mesh.setBuffer(VertexBuffer.Type.Index, 1, BufferUtils.createIntBuffer(indexArray));
        mesh.updateBound();

        return mesh;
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
            return new ColorRGBA(200.2f / 255f, 200.6f / 255f, 255f / 255f, 0.0f);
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

    private boolean isCoveredByHigherNonVacuum(TerrainMapData map, int x, int z, int renderLayer, int currentLayer) {
        for (int y = renderLayer - 1; y >= currentLayer; y--) {
            int aboveType = map.getTerrainType(x, z, y);
            if (aboveType == MapImageLoader.VACUUM) {
                continue;
            }
            return true;
        }
        return false;
    }

    private boolean sameTerrainAt(TerrainMapData map, int x, int z, int layer, int terrainType) {
        return x >= 0 && x < map.getWidth() && z >= 0 && z < map.getHeight()
                && map.getTerrainType(x, z, layer) == terrainType;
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

    public void configureWater(ViewPort viewPort, Spatial reflectionScene) {
        this.liquidViewPort = viewPort;
        this.reflectionScene = reflectionScene;
    }

    public void clearWaterProcessors() {
        if (liquidViewPort != null) {
            for (SimpleWaterProcessor processor : liquidProcessors.values()) {
                liquidViewPort.removeProcessor(processor);
            }
        }
        liquidProcessors.clear();
    }

    private SimpleWaterProcessor getLiquidProcessor(int terrainType, int depth) {
        if (liquidViewPort == null || reflectionScene == null) {
            throw new IllegalStateException("Call configureWater() before building liquid geometry.");
        }

        LiquidProcessorKey key = new LiquidProcessorKey(terrainType, depth);
        return liquidProcessors.computeIfAbsent(key, ignored -> {
            SimpleWaterProcessor processor = new SimpleWaterProcessor(assetManager);
            processor.setReflectionScene(reflectionScene);

            // The effect mesh is 0.01 units above its colored surface.
            processor.setPlane(new Plane(Vector3f.UNIT_Y, 0.51f - depth));

            if (terrainType == MapImageLoader.WATER) {
                processor.setWaterColor(new ColorRGBA(0.0f, 0.15f, 0.8f, 1.0f));
                processor.setWaterTransparency(0.15f);
                processor.setWaveSpeed(0.03f);
            } else if (terrainType == MapImageLoader.MAGMA) {
                processor.setWaterColor(new ColorRGBA(1.0f, 0.12f, 0.0f, 1.0f));
                processor.setWaterTransparency(0.05f);
                processor.setWaveSpeed(0.01f);
            }

            liquidViewPort.addProcessor(processor);
            return processor;
        });
    }
}