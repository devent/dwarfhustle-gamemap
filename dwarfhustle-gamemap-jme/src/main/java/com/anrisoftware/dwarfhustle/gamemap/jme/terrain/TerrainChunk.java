package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import static com.jme3.renderer.queue.RenderQueue.Bucket.Opaque;
import static com.jme3.renderer.queue.RenderQueue.Bucket.Transparent;

import com.jme3.scene.Node;

public class TerrainChunk {
    public final int chunkX;
    public final int chunkZ;
    public final Node node;
    public final Node opaqueNode;
    public final Node transparentNode;
    public final Node liquidNode;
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

        this.node = new Node("chunk_" + chunkX + "_" + chunkZ);
        this.opaqueNode = new Node("chunk_" + chunkX + "_" + chunkZ + "_opaque");
        this.transparentNode = new Node("chunk_" + chunkX + "_" + chunkZ + "_transparent");
        this.liquidNode = new Node("chunk_" + chunkX + "_" + chunkZ + "_water");

        this.opaqueNode.setQueueBucket(Opaque);
        this.transparentNode.setQueueBucket(Transparent);
        this.liquidNode.setQueueBucket(Transparent);

        this.node.attachChild(this.opaqueNode);
        this.node.attachChild(this.transparentNode);
        this.node.attachChild(this.liquidNode);
    }
}
