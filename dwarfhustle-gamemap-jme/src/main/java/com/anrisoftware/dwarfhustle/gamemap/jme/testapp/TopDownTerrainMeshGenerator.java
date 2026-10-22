package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

import java.util.ArrayList;
import java.util.List;

public class TopDownTerrainMeshGenerator {

    /**
     * Build a top-down terrain mesh. One top quad per map cell.
     *
     * Base floor is Y = 200. Alpha defines height above that base, so: alpha=0 ->
     * terrain top = 200 alpha=65535 -> terrain top = 511
     *
     * Red defines material: 0..16383 = AIR 16384..32767 = GRASS 32768..49151 = DIRT
     * 49152..65535 = STONE
     */
    public static Geometry buildTopDownTerrain(BlockWorld world, int minX, int minZ, int width, int depth,
            AssetManager assetManager) {
        List<Float> positions = new ArrayList<>();
        List<Float> normals = new ArrayList<>();
        List<Float> colors = new ArrayList<>();
        List<Integer> indices = new ArrayList<>();

        for (int x = 0; x < width; x++) {
            for (int z = 0; z < depth; z++) {
                int wx = minX + x;
                int wz = minZ + z;

                int terrainType = world.terrainTypeAt(wx, wz);
                if (terrainType == 1) {
                    continue; // AIR => no top surface
                }

                Block block = Block.fromTerrainType(terrainType);
                ColorRGBA color = block.getColor();

                // Alpha-derived height above the 200 base floor
                int height = (int) Math.round(world.rawHeightAt(wx, wz));
                float y = 200f + height + 0.01f;

                int baseIndex = positions.size() / 3;

                float[] verts = new float[] { wx, y, wz, wx + 1, y, wz, wx + 1, y, wz + 1, wx, y, wz + 1 };

                for (int i = 0; i < 4; i++) {
                    positions.add(verts[i * 3 + 0]);
                    positions.add(verts[i * 3 + 1]);
                    positions.add(verts[i * 3 + 2]);

                    normals.add(0f);
                    normals.add(1f);
                    normals.add(0f);

                    colors.add(color.r);
                    colors.add(color.g);
                    colors.add(color.b);
                    colors.add(1f);
                }

                indices.add(baseIndex + 0);
                indices.add(baseIndex + 1);
                indices.add(baseIndex + 2);

                indices.add(baseIndex + 0);
                indices.add(baseIndex + 2);
                indices.add(baseIndex + 3);
            }
        }

        if (positions.isEmpty()) {
            return null;
        }

        float[] posArray = new float[positions.size()];
        for (int i = 0; i < positions.size(); i++) {
            posArray[i] = positions.get(i);
        }

        float[] normArray = new float[normals.size()];
        for (int i = 0; i < normals.size(); i++) {
            normArray[i] = normals.get(i);
        }

        float[] colArray = new float[colors.size()];
        for (int i = 0; i < colors.size(); i++) {
            colArray[i] = colors.get(i);
        }

        int[] idxArray = new int[indices.size()];
        for (int i = 0; i < indices.size(); i++) {
            idxArray[i] = indices.get(i);
        }

        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(posArray));
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, BufferUtils.createFloatBuffer(normArray));
        mesh.setBuffer(VertexBuffer.Type.Color, 4, BufferUtils.createFloatBuffer(colArray));
        mesh.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(idxArray));
        mesh.updateBound();

        Geometry geom = new Geometry("topdown-terrain", mesh);

        Material mat = new Material(assetManager, "Common/MatDefs/Light/Lighting.j3md");
        mat.setBoolean("UseMaterialColors", true);
        mat.setBoolean("UseVertexColor", true);
        mat.setColor("Ambient", new ColorRGBA(0.7f, 0.7f, 0.7f, 1f));
        mat.setColor("Diffuse", new ColorRGBA(1f, 1f, 1f, 1f));
        mat.setColor("Specular", new ColorRGBA(0.1f, 0.1f, 0.1f, 1f));
        mat.setFloat("Shininess", 1f);

        geom.setMaterial(mat);
        return geom;
    }
}
