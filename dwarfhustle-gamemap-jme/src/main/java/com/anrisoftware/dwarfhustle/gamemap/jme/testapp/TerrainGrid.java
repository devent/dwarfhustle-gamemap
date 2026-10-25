package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.asset.AssetManager;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;

public class TerrainGrid {
    public static final int GRID_SIZE = 64;
    public static final int MAX_MAP_SIZE = 512;

    private final TerrainCell[] cells = new TerrainCell[GRID_SIZE * GRID_SIZE];
    private final Node terrainNode = new Node("terrainGrid");

    private int mapWidth;
    private int mapHeight;

    public TerrainGrid(AssetManager as) {
        buildGrid(as);
    }

    private void buildGrid(AssetManager as) {
        for (int z = 0; z < GRID_SIZE; z++) {
            for (int x = 0; x < GRID_SIZE; x++) {
                int idx = z * GRID_SIZE + x;

                Box box = new Box(0.5f, 0.5f, 0.5f); // single layer block
                Geometry g = new Geometry("cell_" + x + "_" + z, box);

                TerrainCell cell = new TerrainCell();
                cell.mapX = x;
                cell.mapY = z;
                cell.block = g;
                cell.visible = true;

                // default material
                Material mat = new Material(as, "Common/MatDefs/Misc/Unshaded.j3md");
                mat.setColor("Color", ColorRGBA.White);
                cell.material = mat;

                g.setMaterial(mat);
                g.setLocalTranslation(
                    (x - GRID_SIZE / 2f),
                    0f,
                    (z - GRID_SIZE / 2f)
                );

                terrainNode.attachChild(g);
                cells[idx] = cell;
            }
        }
    }

    public Node getNode() {
        return terrainNode;
    }

    public TerrainCell getCell(int localX, int localZ) {
        if (localX < 0 || localX >= GRID_SIZE || localZ < 0 || localZ >= GRID_SIZE) {
            return null;
        }
        return cells[localZ * GRID_SIZE + localX];
    }
}