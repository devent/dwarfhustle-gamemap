package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import java.util.ArrayList;
import java.util.List;

import com.jme3.scene.Mesh;
import com.jme3.scene.VertexBuffer;
import com.jme3.util.BufferUtils;

public class OpaqueMeshData {

    public final List<Float> positions = new ArrayList<>();
    public final List<Float> normals = new ArrayList<>();
    public final List<Integer> indices = new ArrayList<>();

    public void addFace(float x0, float y0, float z0, float x1, float y1, float z1, float x2, float y2, float z2,
            float x3, float y3, float z3, float nx, float ny, float nz) {
        int base = positions.size() / 3;

        addVertex(x0, y0, z0, nx, ny, nz);
        addVertex(x1, y1, z1, nx, ny, nz);
        addVertex(x2, y2, z2, nx, ny, nz);
        addVertex(x3, y3, z3, nx, ny, nz);

        indices.add(base);
        indices.add(base + 1);
        indices.add(base + 2);
        indices.add(base);
        indices.add(base + 2);
        indices.add(base + 3);
    }

    public void addVertex(float x, float y, float z, float nx, float ny, float nz) {
        positions.add(x);
        positions.add(y);
        positions.add(z);
        normals.add(nx);
        normals.add(ny);
        normals.add(nz);
    }

    public Mesh toMesh() {
        float[] positionArray = new float[positions.size()];
        float[] normalArray = new float[normals.size()];
        int[] indexArray = new int[indices.size()];

        for (int i = 0; i < positions.size(); i++) {
            positionArray[i] = positions.get(i);
        }
        for (int i = 0; i < normals.size(); i++) {
            normalArray[i] = normals.get(i);
        }
        for (int i = 0; i < indices.size(); i++) {
            indexArray[i] = indices.get(i);
        }

        Mesh mesh = new Mesh();
        mesh.setBuffer(VertexBuffer.Type.Position, 3, BufferUtils.createFloatBuffer(positionArray));
        mesh.setBuffer(VertexBuffer.Type.Normal, 3, BufferUtils.createFloatBuffer(normalArray));
        mesh.setBuffer(VertexBuffer.Type.Index, 1, BufferUtils.createIntBuffer(indexArray));
        mesh.updateBound();
        return mesh;
    }
}
