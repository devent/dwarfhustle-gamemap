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

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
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

    public static final int MAX_MAP_SIZE = 512;
    public static final int GRID_SIZE = 64;
    public static final int MAX_VISIBLE_SIZE = 64;
    public static final int MIN_VISIBLE_SIZE = 1;

    private final TileCell[] cells = new TileCell[GRID_SIZE * GRID_SIZE];
    private final Material[] terrainMaterials = new Material[6];

    private Node layerNode;

    private MapImageLoader.MapData mapData;

    private BufferedImage preloadedImage;

    private int gridOriginX;
    private int gridOriginZ;
    private int visibleSize = MAX_VISIBLE_SIZE;

    private int layerY = 0;

    public static void main(String[] args) throws IOException {
        Main app = new Main();

        Path path = Path.of("/home/devent/Downloads/heightmaps_20261020_101759_1762m-64-64.png");
        if (Files.exists(path)) {
            app.setPreloadedImage(ImageIO.read(path.toFile()));
        }

        app.start();
    }

    public Main() {
        setShowSettings(false);
        AppSettings settings = new AppSettings(true);
        settings.setResizable(true);
        settings.setWidth(1920);
        settings.setHeight(1080);
        settings.setVSync(false);
        settings.setOpenCLSupport(false);
        setSettings(settings);
    }

    public void setPreloadedImage(BufferedImage image) {
        this.preloadedImage = image;
    }

    public void loadHeightmapFromStream(InputStream in) throws IOException {
        BufferedImage image = ImageIO.read(in);
        loadMapFromImage(image);
    }

    @Override
    public void simpleInitApp() {
        flyCam.setEnabled(false);

        layerNode = new Node("layerNode");
        rootNode.attachChild(layerNode);

        initTerrainMaterials();
        createCellGrid();

        if (preloadedImage != null) {
            loadMapFromImage(preloadedImage);
        }

        initInput();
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
        terrainMaterials[0] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[0].setColor("Color", ColorRGBA.Black); // air

        terrainMaterials[1] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[1].setColor("Color", ColorRGBA.Blue); // water

        terrainMaterials[2] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[2].setColor("Color", ColorRGBA.Yellow); // sand

        terrainMaterials[3] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[3].setColor("Color", new ColorRGBA(0.55f, 0.33f, 0.12f, 1f)); // dirt

        terrainMaterials[4] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[4].setColor("Color", ColorRGBA.Gray); // stone

        terrainMaterials[5] = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
        terrainMaterials[5].setColor("Color", ColorRGBA.White); // fallback
    }

    private void createCellGrid() {
        for (int z = 0; z < GRID_SIZE; z++) {
            for (int x = 0; x < GRID_SIZE; x++) {
                int idx = z * GRID_SIZE + x;

                Box box = new Box(0.5f, 0.5f, 0.5f);
                Geometry geometry = new Geometry("cell_" + x + "_" + z, box);

                TileCell cell = new TileCell();
                cell.x = x;
                cell.z = z;
                cell.geometry = geometry;

                geometry.setMaterial(terrainMaterials[0]);
                geometry.setLocalTranslation((x - GRID_SIZE / 2f), 0f, (z - GRID_SIZE / 2f));
                geometry.setShadowMode(RenderQueue.ShadowMode.Off);

                layerNode.attachChild(geometry);
                cells[idx] = cell;
            }
        }
    }

    private void loadMapFromImage(BufferedImage image) {
        this.mapData = MapImageLoader.load(image);

        gridOriginX = 0;
        gridOriginZ = 0;

        visibleSize = Math.min(MAX_VISIBLE_SIZE, Math.min(mapData.width, mapData.height));
        if (visibleSize < MIN_VISIBLE_SIZE) {
            visibleSize = MIN_VISIBLE_SIZE;
        }

        clampOrigin();
        positionCameraForVisibleSize();
        refreshVisibleWindow();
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
        int newLayer = layerY + delta;
        if (newLayer < 0) {
            newLayer = 0;
        }
        if (newLayer > MapImageLoader.MAX_DEPTH - 1) {
            newLayer = MapImageLoader.MAX_DEPTH - 1;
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

        int clamped = Math.max(MIN_VISIBLE_SIZE, Math.min(MAX_VISIBLE_SIZE, newSize));
        if (clamped == visibleSize) {
            return;
        }

        visibleSize = clamped;
        clampOrigin();
        positionCameraForVisibleSize();
        refreshVisibleWindow();
    }

    private void positionCameraForVisibleSize() {
        if (mapData == null) {
            return;
        }

        float centerX = gridOriginX + visibleSize * 0.5f;
        float centerZ = gridOriginZ + visibleSize * 0.5f;

        cam.setLocation(new Vector3f(centerX, 80f, centerZ + 20f));
        cam.lookAt(new Vector3f(centerX, 0f, centerZ), Vector3f.UNIT_Y);
    }

    private void refreshVisibleWindow() {
        if (mapData == null) {
            return;
        }

        for (int z = 0; z < GRID_SIZE; z++) {
            for (int x = 0; x < GRID_SIZE; x++) {
                TileCell cell = cells[z * GRID_SIZE + x];

                int worldX = gridOriginX + x;
                int worldZ = gridOriginZ + z;

                boolean inView = worldX < mapData.width && worldZ < mapData.height && x < visibleSize
                        && z < visibleSize;

                if (!inView) {
                    cell.geometry.setCullHint(Geometry.CullHint.Always);
                    continue;
                }

                int terrainType = mapData.getTerrainType(worldX, worldZ, layerY);

                System.out.printf("%d/%d/%d type: %d\n",worldX,worldZ,layerY,terrainType);
                
                cell.geometry.setMaterial(terrainMaterials[terrainType]);
                cell.geometry.setLocalTranslation((x - GRID_SIZE / 2f), 0f, (z - GRID_SIZE / 2f));

                if (terrainType == MapImageLoader.AIR) {
                    cell.geometry.setCullHint(Geometry.CullHint.Always);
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
