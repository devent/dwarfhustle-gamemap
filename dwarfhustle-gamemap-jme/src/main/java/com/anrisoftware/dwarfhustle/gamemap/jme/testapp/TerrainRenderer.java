package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.material.Material;
import com.jme3.scene.Geometry;

public class TerrainRenderer {
    private final TerrainGrid grid;
    private final TerrainMaterialCache materialCache;
    private HeightMapData mapData;

    private int offsetX = 0;
    private int offsetY = 0;

    public TerrainRenderer(TerrainGrid grid, TerrainMaterialCache materialCache) {
        this.grid = grid;
        this.materialCache = materialCache;
    }

    public void setMapData(HeightMapData mapData) {
        this.mapData = mapData;
        refreshVisibleWindow();
    }

    public void pan(int dx, int dy) {
        offsetX += dx;
        offsetY += dy;

        // clamp to map bounds
        offsetX = Math.max(0, Math.min(offsetX, mapData.width - 64));
        offsetY = Math.max(0, Math.min(offsetY, mapData.height - 64));

        refreshVisibleWindow();
    }

    public void refreshVisibleWindow() {
        if (mapData == null) {
            return;
        }

        // visible 64x64 window
        int windowW = Math.min(64, mapData.width);
        int windowH = Math.min(64, mapData.height);

        for (int localY = 0; localY < TerrainGrid.GRID_SIZE; localY++) {
            for (int localX = 0; localX < TerrainGrid.GRID_SIZE; localX++) {
                TerrainCell cell = grid.getCell(localX, localY);

                if (cell == null) {
                    continue;
                }

                int mapX = offsetX + localX;
                int mapY = offsetY + localY;

                boolean inBounds = mapX < mapData.width && mapY < mapData.height;

                if (!inBounds || localX >= windowW || localY >= windowH) {
                    cell.visible = false;
                    cell.block.setCullHint(Geometry.CullHint.Always);
                    continue;
                }

                int red = mapData.red[mapY * mapData.width + mapX];
                short alpha = mapData.alpha[mapY * mapData.width + mapX];

                TerrainType type = TerrainType.fromRed(red);

                cell.mapX = mapX;
                cell.mapY = mapY;
                cell.terrainTypeRed = red;
                cell.alpha = alpha;

                Material mat = materialCache.get(red);
                cell.block.setMaterial(mat);

                // One layer only. We do not generate height stacks.
                // We can use alpha to affect vertical position if you want a top surface offset.
                float heightOffset = ((65535f - alpha) / 65535f) * 0.5f; // example
                cell.block.setLocalTranslation(
                    (localX - TerrainGrid.GRID_SIZE / 2f),
                    heightOffset,
                    (localY - TerrainGrid.GRID_SIZE / 2f)
                );

                if (type == TerrainType.AIR) {
                    cell.block.setCullHint(Geometry.CullHint.Always);
                } else {
                    cell.block.setCullHint(Geometry.CullHint.Inherit);
                }

                cell.visible = true;
            }
        }
    }
}