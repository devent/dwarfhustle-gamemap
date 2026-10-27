package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.scene.instancing.InstancedNode;

public class TerrainChunk {
    public final int chunkX;
    public final int chunkZ;
    public final InstancedNode node;
    public final int startX;
    public final int startZ;
    public final int width;
    public final int height;

    public TerrainChunk(int chunkX, int chunkZ, int startX, int startZ, int width, int height) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.startX = startX;
        this.startZ = startZ;
        this.width = width;
        this.height = height;
        this.node = new InstancedNode("chunk_" + chunkX + "_" + chunkZ);
    }
}
