package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.scene.instancing.InstancedNode;

public class TerrainChunk {

    public final int chunkX;
    public final int chunkZ;
    public final InstancedNode node;
    public final int startX;
    public final int startZ;
    public final int size;

    public TerrainChunk(int chunkX, int chunkZ, int startX, int startZ, int size) {
        this.chunkX = chunkX;
        this.chunkZ = chunkZ;
        this.startX = startX;
        this.startZ = startZ;
        this.size = size;
        this.node = new InstancedNode("chunk_" + chunkX + "_" + chunkZ);
    }
}
