/*
 * dwarfhustle-gamemap-jme - Game map.
 * Copyright © 2023 Erwin Müller (erwin.mueller@anrisoftware.com)
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program. If not, see <http://www.gnu.org/licenses/>.
 */
package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.scene.Geometry;
import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * Builds a single mesh containing cubes for blocks present at a single Y layer.
 * Only emits faces that are exposed (neighbor block at that adjacent position
 * is air).
 *
 * Supports a heatmap mode: if heatmap==true, color each block by the procedural
 * height of its column using a blue->green->red ramp. Otherwise use the block
 * color modulated by the BlockProperty color (as before).
 *
 * Uses: - alpha channel (height) from the imported map - red channel (terrain
 * type) from the imported map
 *
 * Terrain type mapping: red 0..63 => AIR red 64..127 => GRASS red 128..191 =>
 * DIRT red 192..255 => STONE
 */
public class LayerMeshGenerator {

    // neighbor offsets for the 6 faces: +Z, -Z, +X, -X, +Y, -Y
    private static final int[][] NEI = { { 0, 0, 1 }, { 0, 0, -1 }, { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 },
            { 0, -1, 0 } };

    private static final float[][] FACE_VERTS = { { 0, 0, 1, 1, 0, 1, 1, 1, 1, 0, 1, 1 }, // +Z
            { 1, 0, 0, 0, 0, 0, 0, 1, 0, 1, 1, 0 }, // -Z
            { 1, 0, 1, 1, 0, 0, 1, 1, 0, 1, 1, 1 }, // +X
            { 0, 0, 0, 0, 0, 1, 0, 1, 1, 0, 1, 0 }, // -X
            { 0, 1, 1, 1, 1, 1, 1, 1, 0, 0, 1, 0 }, // +Y
            { 0, 0, 0, 1, 0, 0, 1, 0, 1, 0, 0, 1 } // -Y
    };

    private static final Vector3f[] NORMALS = { new Vector3f(0, 0, 1), new Vector3f(0, 0, -1), new Vector3f(1, 0, 0),
            new Vector3f(-1, 0, 0), new Vector3f(0, 1, 0), new Vector3f(0, -1, 0) };

    // expected raw height range for the procedural fallback
    private static final double RAW_MIN = -6.0;
    private static final double RAW_MAX = 134.0;
    private static final double RAW_RANGE = RAW_MAX - RAW_MIN;

    /**
     * Build a Geometry that covers world X=[minX, minX+width), Z=[minZ, minZ+width)
     * for a single layer Y=layerY. Returns null if nothing to render.
     *
     * properties: array length 4096 (64*64) with BlockProperty for each index
     * gridOriginX/gridOriginZ: world coords of the top-left corner of the logical
     * 64x64 index grid heatmap: if true color blocks by the column height;
     * otherwise by the terrain type color
     */
    public static Geometry buildLayerGeometry(BlockWorld world, int layerY, int minX, int minZ, int width,
            AssetManager assetManager, BlockProperty[] properties, int gridOriginX, int gridOriginZ, boolean heatmap) {
        List<Float> pos = new ArrayList<>();
        List<Float> norm = new ArrayList<>();
        List<Float> col = new ArrayList<>();
        List<Integer> idx = new ArrayList<>();

        for (int lx = 0; lx < width; lx++) {
            for (int lz = 0; lz < width; lz++) {
                int wx = minX + lx;
                int wz = minZ + lz;
                int wy = layerY;

                byte id = world.getBlockAt(wx, wy, wz);
                if (id == 0)
                    continue; // air

                Block block = Block.fromTerrainType(id);
                ColorRGBA blockColor = block.getColor();

                // property index: 0..4095 in a 64x64 logical grid
                int localX64 = wx - gridOriginX;
                int localZ64 = wz - gridOriginZ;
                BlockProperty prop = null;
                if (localX64 >= 0 && localX64 < 64 && localZ64 >= 0 && localZ64 < 64) {
                    int number = localX64 + localZ64 * 64;
                    if (properties[number] == null) {
                        properties[number] = new BlockProperty(number, world.terrainTypeAt(wx, wz));
                    }
                    prop = properties[number];
                }

                // heatmap color by height if requested
                ColorRGBA heatColor = null;
                if (heatmap) {
                    double raw = world.rawHeightAt(wx, wz);
                    double t = (raw - RAW_MIN) / RAW_RANGE;
                    if (t < 0)
                        t = 0;
                    if (t > 1)
                        t = 1;
                    heatColor = colorForNormalized((float) t);
                }

                // for each face, emit if neighbor is air (or outside world)
                for (int f = 0; f < 6; f++) {
                    int nx = wx + NEI[f][0];
                    int ny = wy + NEI[f][1];
                    int nz = wz + NEI[f][2];
                    byte nid = 0;
                    if (world.inWorldBlock(nx, ny, nz))
                        nid = world.getBlockAt(nx, ny, nz);
                    if (nid != 0)
                        continue; // neighbor present -> face hidden

                    int baseIndex = pos.size() / 3;

                    for (int v = 0; v < 4; v++) {
                        float vx = FACE_VERTS[f][v * 3 + 0] + wx;
                        float vy = FACE_VERTS[f][v * 3 + 1] + wy;
                        float vz = FACE_VERTS[f][v * 3 + 2] + wz;

                        pos.add(vx);
                        pos.add(vy);
                        pos.add(vz);

                        Vector3f n = NORMALS[f];
                        norm.add(n.x);
                        norm.add(n.y);
                        norm.add(n.z);

                        // final color
                        float r, g, b;
                        if (heatmap && heatColor != null) {
                            r = heatColor.r;
                            g = heatColor.g;
                            b = heatColor.b;
                        } else {
                            r = blockColor.r;
                            g = blockColor.g;
                            b = blockColor.b;

                            // if property is present and carries the terrain type, use it as the source
                            if (prop != null && prop.color != null) {
                                r *= prop.color.r;
                                g *= prop.color.g;
                                b *= prop.color.b;
                            }
                        }

                        col.add(r);
                        col.add(g);
                        col.add(b);
                        col.add(1f);
                    }

                    idx.add(baseIndex + 0);
                    idx.add(baseIndex + 1);
                    idx.add(baseIndex + 2);
                    idx.add(baseIndex + 0);
                    idx.add(baseIndex + 2);
                    idx.add(baseIndex + 3);
                }
            }
        }

        if (pos.isEmpty())
            return null;

        float[] positions = new float[pos.size()];
        for (int i = 0; i < positions.length; i++)
            positions[i] = pos.get(i);

        float[] normals = new float[norm.size()];
        for (int i = 0; i < normals.length; i++)
            normals[i] = norm.get(i);

        float[] colors = new float[col.size()];
        for (int i = 0; i < colors.length; i++)
            colors[i] = col.get(i);

        int[] indices = new int[idx.size()];
        for (int i = 0; i < indices.length; i++)
            indices[i] = idx.get(i);

        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(positions));
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, BufferUtils.createFloatBuffer(normals));
        mesh.setBuffer(VertexBuffer.Type.Color, 4, BufferUtils.createFloatBuffer(colors));
        mesh.setBuffer(VertexBuffer.Type.Index, 3, BufferUtils.createIntBuffer(indices));
        mesh.updateBound();

        Geometry geom = new Geometry("layer-" + layerY + "-" + minX + "-" + minZ, mesh);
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

    /**
     * Heatmap ramp: 0.0 = blue 0.5 = green 1.0 = red
     */
    private static ColorRGBA colorForNormalized(float t) {
        if (t <= 0.5f) {
            float u = t / 0.5f;
            float r = (1 - u) * 0f + u * 0f;
            float g = (1 - u) * 0f + u * 1f;
            float b = (1 - u) * 1f + u * 0f;
            return new ColorRGBA(r, g, b, 1f);
        } else {
            float u = (t - 0.5f) / 0.5f;
            float r = (1 - u) * 0f + u * 1f;
            float g = (1 - u) * 1f + u * 0f;
            float b = 0f;
            return new ColorRGBA(r, g, b, 1f);
        }
    }
}
