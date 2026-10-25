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

import static com.anrisoftware.dwarfhustle.gamemap.jme.testapp.MapImageLoader.AIR;
import static com.anrisoftware.dwarfhustle.gamemap.jme.testapp.MapImageLoader.DIRT;
import static com.anrisoftware.dwarfhustle.gamemap.jme.testapp.MapImageLoader.MAGMA;
import static com.anrisoftware.dwarfhustle.gamemap.jme.testapp.MapImageLoader.SAND;
import static com.anrisoftware.dwarfhustle.gamemap.jme.testapp.MapImageLoader.STONE;
import static com.anrisoftware.dwarfhustle.gamemap.jme.testapp.MapImageLoader.VACUUM;
import static com.anrisoftware.dwarfhustle.gamemap.jme.testapp.MapImageLoader.WATER;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import javax.imageio.ImageIO;

import com.jme3.app.SimpleApplication;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Box;
import com.jme3.system.AppSettings;

public class Main extends SimpleApplication {

    private int gridSize;
    private int tileSize;
    private int columns;

    private TileCell[] cells;
    private final Material[] terrainMaterials = new Material[7];

    private Node layerNode;
    private MapImageLoader.MapData mapData;
    private BufferedImage preloadedImage;

    private int gridOriginX;
    private int gridOriginZ;
    private int visibleSize;

    private int layerY = 0;

    public static void main(String[] args) throws IOException {
        Main app = new Main();

        String parent = "/home/devent/Projects/dwarf-hustle/docu-1/terrainimage";
        Path path = Path.of(parent, "terrain-32-32-32-8.png");
        path = Path.of(parent, "terrain-512-512-128-16.png");
        int tileSize = 512;
        int columns = 16;
        if (Files.exists(path)) {
            app.setPreloadedImage(ImageIO.read(path.toFile()), tileSize, columns);
        }

        app.start();
    }

    public Main() {
        setShowSettings(false);
        AppSettings settings = new AppSettings(true);
        settings.setResizable(true);
        // settings.setWidth(1920);
        // settings.setHeight(1080);
        settings.setWidth(1680);
        settings.setHeight(1050);
        settings.setVSync(false);
        settings.setOpenCLSupport(false);
        setSettings(settings);
    }

    public void setPreloadedImage(BufferedImage image, int tileSize, int columns) {
        this.preloadedImage = image;
        this.tileSize = tileSize;
        this.columns = columns;
    }

    @Override
    public void simpleInitApp() {
        if (preloadedImage == null) {
            System.out.println("Need to set an image");
            return;
        }

        flyCam.setEnabled(false);

        layerNode = new Node("layerNode");
        rootNode.attachChild(layerNode);

        initTerrainMaterials();
        loadMapFromImage(preloadedImage, tileSize, columns);
        createCellGrid();
        initInput();
        clampOrigin();
        positionCameraForVisibleSize();
        refreshVisibleWindow();
    }

    private void initInput() {
        inputManager.addMapping("PanLeft", new KeyTrigger(KeyInput.KEY_LEFT));
        inputManager.addMapping("PanRight", new KeyTrigger(KeyInput.KEY_RIGHT));
        inputManager.addMapping("PanUp", new KeyTrigger(KeyInput.KEY_UP));
        inputManager.addMapping("PanDown", new KeyTrigger(KeyInput.KEY_DOWN));
        inputManager.addMapping("ZoomIn", new KeyTrigger(KeyInput.KEY_Z));
        inputManager.addMapping("ZoomOut", new KeyTrigger(KeyInput.KEY_X));
        inputManager.addMapping("WheelUp", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        inputManager.addMapping("WheelDown", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));

        ActionListener listener = (name, pressed, tpf) -> {
            if (!pressed) {
                return;
            }

            switch (name) {
            case "PanLeft":
                pan(-1, 0);
                break;
            case "PanRight":
                pan(1, 0);
                break;
            case "PanUp":
                pan(0, -1);
                break;
            case "PanDown":
                pan(0, 1);
                break;
            case "ZoomIn":
                setVisibleSize(visibleSize - 1);
                break;
            case "ZoomOut":
                setVisibleSize(visibleSize + 1);
                break;
            default:
                break;
            }
        };

        inputManager.addListener(listener, "PanLeft", "PanRight", "PanUp", "PanDown", "ZoomIn", "ZoomOut");

        AnalogListener wheelListener = (name, value, tpf) -> {
            if ("WheelUp".equals(name)) {
                changeLayer(1);
            } else if ("WheelDown".equals(name)) {
                changeLayer(-1);
            }
        };
        inputManager.addListener(wheelListener, "WheelUp", "WheelDown");
    }

    private void initTerrainMaterials() {
        terrainMaterials[VACUUM] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[VACUUM].setColor("Color", ColorRGBA.Black);

        terrainMaterials[AIR] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[AIR].setColor("Color", ColorRGBA.Cyan);

        terrainMaterials[WATER] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[WATER].setColor("Color", ColorRGBA.Blue);

        terrainMaterials[SAND] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[SAND].setColor("Color", ColorRGBA.Yellow);

        terrainMaterials[DIRT] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[DIRT].setColor("Color", new ColorRGBA(0.55f, 0.33f, 0.12f, 1f));

        terrainMaterials[STONE] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[STONE].setColor("Color", ColorRGBA.Gray);

        terrainMaterials[MAGMA] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[MAGMA].setColor("Color", ColorRGBA.Red);
    }

    private void createCellGrid() {
        int size = Math.min(mapData.width, mapData.height);
        this.cells = new TileCell[size * size];

        for (int z = 0; z < size; z++) {
            for (int x = 0; x < size; x++) {
                int idx = z * size + x;

                Box box = new Box(0.5f, 0.5f, 0.5f);
                Geometry geometry = new Geometry("cell_" + x + "_" + z, box);

                TileCell cell = new TileCell();
                cell.geometry = geometry;

                geometry.setMaterial(terrainMaterials[VACUUM]);
                geometry.setLocalTranslation((x - size / 2f), 0f, (z - size / 2f));
                geometry.setShadowMode(RenderQueue.ShadowMode.Off);

                layerNode.attachChild(geometry);
                cells[idx] = cell;
            }
        }
    }

    private void loadMapFromImage(BufferedImage image, int tileSize, int columns) {
        this.mapData = MapImageLoader.load(image, tileSize, columns);

        this.gridOriginX = 0;
        this.gridOriginZ = 0;

        this.gridSize = Math.min(mapData.width, mapData.height);
        this.visibleSize = gridSize;
    }

    private void clampOrigin() {
        if (mapData == null) {
            return;
        }

        if (gridOriginX < 0) {
            gridOriginX = 0;
        }
        if (gridOriginZ < 0) {
            gridOriginZ = 0;
        }

        int maxOriginX = Math.max(0, mapData.width - visibleSize);
        int maxOriginZ = Math.max(0, mapData.height - visibleSize);

        if (gridOriginX > maxOriginX) {
            gridOriginX = maxOriginX;
        }
        if (gridOriginZ > maxOriginZ) {
            gridOriginZ = maxOriginZ;
        }
    }

    private void pan(int dx, int dz) {
        if (mapData == null) {
            return;
        }

        gridOriginX += dx;
        gridOriginZ += dz;

        clampOrigin();
        positionCameraForVisibleSize();
        refreshVisibleWindow();
    }

    private void changeLayer(int delta) {
        if (mapData == null) {
            return;
        }

        int newLayer = layerY + delta;
        int maxLayer = mapData.depth - 1;

        if (newLayer < 0) {
            newLayer = 0;
        }
        if (newLayer > maxLayer) {
            newLayer = maxLayer;
        }

        if (newLayer == layerY) {
            return;
        }

        layerY = newLayer;
        refreshVisibleWindow();
    }

    private void setVisibleSize(int newSize) {
        if (mapData == null) {
            return;
        }

        int maxVisible = Math.max(1, Math.min(mapData.width, mapData.height));
        int clamped = Math.max(1, Math.min(maxVisible, newSize));

        if (clamped == visibleSize) {
            return;
        }

        visibleSize = clamped;
        clampOrigin();
        positionCameraForVisibleSize();
        refreshVisibleWindow();
    }

    private void positionCameraForVisibleSize() {
        float centerX = mapData.width / 2f;
        float centerZ = mapData.height / 2f;
        cam.setLocation(new Vector3f(centerX, 80f, centerZ + 20f));
        cam.lookAt(new Vector3f(centerX, 0f, centerZ), Vector3f.UNIT_Y);
    }

    private void refreshVisibleWindow() {
        if (mapData == null) {
            return;
        }

        for (int z = 0; z < gridSize; z++) {
            for (int x = 0; x < gridSize; x++) {
                TileCell cell = cells[z * gridSize + x];

                int worldX = gridOriginX + x;
                int worldZ = gridOriginZ + z;

                boolean inView = worldX < mapData.width && worldZ < mapData.height && x < visibleSize
                        && z < visibleSize;

                if (!inView) {
                    // cell.geometry.setCullHint(Geometry.CullHint.Always);
                    continue;
                }

                int terrainType = mapData.getTerrainType(worldX, worldZ, layerY);

                //System.out.printf("%d/%d/%d type: %d\n", worldX, worldZ, layerY, terrainType);

                cell.geometry.setMaterial(terrainMaterials[terrainType]);
                cell.geometry.setLocalTranslation((x - gridSize / 2f), 0f, (z - gridSize / 2f));

                if (terrainType == MapImageLoader.AIR) {
                    // cell.geometry.setCullHint(Geometry.CullHint.Always);
                } else {
                    cell.geometry.setCullHint(Geometry.CullHint.Inherit);
                }
            }
        }
    }

    private static final class TileCell {
        int x;
        int z;
        Geometry geometry;
    }
}
