package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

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
import com.jme3.math.Vector3f;
import com.jme3.system.AppSettings;

public class Main extends SimpleApplication {

    private BufferedImage preloadedImage;

    private int tileSize;
    private int columns;

    private MapImageLoader.MapData mapData;
    private TerrainGrid terrainGrid;

    private int layerY = 0;
    private int gridOriginX = 0;
    private int gridOriginZ = 0;

    public static void main(String[] args) throws IOException {
        Main app = new Main();
        String parent = "/home/devent/Projects/dwarf-hustle/docu-1/terrainimage";
        load_terrain_32_32_32_8(parent,app);
        //load_terrain_512_512_128_16(parent,app);

        app.start();
    }

    private static void load_terrain_32_32_32_8(String parent, Main app) throws IOException {
        Path path = Path.of(parent, "terrain-32-32-32-8.png");
        int tileSize = 32;
        int columns = 8;
        app.setPreloadedImage(ImageIO.read(path.toFile()), tileSize, columns);
    }

    private static void load_terrain_512_512_128_16(String parent, Main app) throws IOException {
        Path path = Path.of(parent, "terrain-512-512-128-16.png");
        int tileSize = 512;
        int columns = 16;
        app.setPreloadedImage(ImageIO.read(path.toFile()), tileSize, columns);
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

    public void setPreloadedImage(BufferedImage image, int tileSize, int columns) {
        this.preloadedImage = image;
        this.tileSize = tileSize;
        this.columns = columns;
    }

    @Override
    public void simpleInitApp() {
        flyCam.setEnabled(false);

        if (preloadedImage != null) {
            loadMapFromImage(preloadedImage, tileSize, columns);
        }

        initInput();
        positionCameraForMap();
    }

    private void initInput() {
        inputManager.addMapping("PanLeft", new KeyTrigger(KeyInput.KEY_LEFT));
        inputManager.addMapping("PanRight", new KeyTrigger(KeyInput.KEY_RIGHT));
        inputManager.addMapping("PanUp", new KeyTrigger(KeyInput.KEY_UP));
        inputManager.addMapping("PanDown", new KeyTrigger(KeyInput.KEY_DOWN));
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
            default:
                break;
            }
        };

        inputManager.addListener(listener, "PanLeft", "PanRight", "PanUp", "PanDown");

        inputManager.addListener(new AnalogListener() {
            @Override
            public void onAnalog(String name, float value, float tpf) {
                if ("WheelUp".equals(name)) {
                    changeLayer(1);
                } else if ("WheelDown".equals(name)) {
                    changeLayer(-1);
                }
            }
        }, "WheelUp", "WheelDown");
    }

    private void loadMapFromImage(BufferedImage image, int tileSize, int columns) {
        this.mapData = MapImageLoader.load(image, tileSize, columns);

        if (terrainGrid != null) {
            rootNode.detachChild(terrainGrid.getNode());
        }

        terrainGrid = new TerrainGrid(assetManager, mapData.width, mapData.height, mapData.depth);
        rootNode.attachChild(terrainGrid.getNode());

        gridOriginX = 0;
        gridOriginZ = 0;

        refreshVisibleChunks();
        positionCameraForMap();
    }

    private void refreshVisibleChunks() {
        if (mapData == null || terrainGrid == null) {
            return;
        }

        int visibleWidth = Math.min(mapData.width, TerrainGrid.CHUNK_SIZE);
        int visibleHeight = Math.min(mapData.height, TerrainGrid.CHUNK_SIZE);

        System.out.printf("[rebuildVisibleChunks] %d/%d/%d w: %d h: %d\n", gridOriginX, gridOriginZ, layerY,
                visibleWidth, visibleHeight);
        terrainGrid.rebuildVisibleChunks(layerY, mapData, gridOriginX, gridOriginZ, visibleWidth, visibleHeight);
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
        refreshVisibleChunks();
    }

    private void pan(int dx, int dz) {
        if (mapData == null || terrainGrid == null) {
            return;
        }

        gridOriginX += dx;
        gridOriginZ += dz;

        if (gridOriginX < 0) {
            gridOriginX = 0;
        }
        if (gridOriginZ < 0) {
            gridOriginZ = 0;
        }

        if (gridOriginX >= mapData.width) {
            gridOriginX = mapData.width - 1;
        }
        if (gridOriginZ >= mapData.height) {
            gridOriginZ = mapData.height - 1;
        }

        refreshVisibleChunks();
    }

    private void positionCameraForMap() {
        if (mapData == null) {
            return;
        }

        float centerX = mapData.width / 2f;
        float centerZ = mapData.height / 2f;

        cam.setLocation(new Vector3f(centerX, 60f, centerZ + 25f));
        cam.lookAt(new Vector3f(centerX, 0f, centerZ), Vector3f.UNIT_Y);
    }
}
