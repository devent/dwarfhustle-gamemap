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

    private static final float BLOCK_SIDE_WORLD_UNITS = 1.0f; // 0.5 half-size * 2
    private static final float TARGET_BLOCK_SIZE_PX = 48.0f;
    private static final float SCREEN_HEIGHT_PX = 1080.0f;
    private static final float FOV_Y_DEG = 45.0f;
    private static final int BORDER_BLOCKS = 1;

    public static void main(String[] args) throws IOException {
        Main app = new Main();
        String parent = "/home/devent/Projects/dwarf-hustle/docu-1/terrainimage";
        // load_terrain_32_32_32_8(parent, app);
        load_terrain_128_128_128_8(parent, app);
        // load_terrain_512_512_128_16(parent, app);

        app.start();
    }

    private static void load_terrain_32_32_32_8(String parent, Main app) throws IOException {
        Path path = Path.of(parent, "terrain-32-32-32-8.png");
        int tileSize = 32;
        int columns = 8;
        app.setPreloadedImage(ImageIO.read(path.toFile()), tileSize, columns);
    }

    private static void load_terrain_128_128_128_8(String parent, Main app) throws IOException {
        Path path = Path.of(parent, "terrain-128-128-128-8.png");
        int tileSize = 128;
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
        loadMapFromImage(preloadedImage, tileSize, columns);
        centerMapOnStart();
        refreshVisibleChunks();
        initInput();
        positionCameraForMap();
    }

    public void paintTerrain(int x, int z, int layer, int terrainType) {
        if (x < 0 || x >= mapData.width || z < 0 || z >= mapData.height || layer < 0 || layer >= mapData.depth) {
            return;
        }

        mapData.setTerrainType(x, z, layer, terrainType);
        int visibleWidth = Math.max(1, Math.min(mapData.width, computeVisibleBlocksX()));
        int visibleHeight = Math.max(1, Math.min(mapData.height, computeVisibleBlocksZ()));

        int chunkWidth = visibleWidth + (BORDER_BLOCKS * 2);
        int chunkHeight = visibleHeight + (BORDER_BLOCKS * 2);

        terrainGrid.invalidateChunkAt(x, z, layer, chunkWidth, chunkHeight);
        refreshVisibleChunks();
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

    private int computeVisibleBlocksX() {
        float cameraHeight = computeTopDownCameraHeight();
        float halfFov = (float) Math.toRadians(FOV_Y_DEG / 2f);
        float visibleWorldWidth = 2f * cameraHeight * (float) Math.tan(halfFov)
                * ((float) cam.getWidth() / cam.getHeight());

        // add 1 block border left + right
        return Math.max(1, (int) Math.ceil(visibleWorldWidth) + (BORDER_BLOCKS * 2));
    }

    private int computeVisibleBlocksZ() {
        float cameraHeight = computeTopDownCameraHeight();
        float halfFov = (float) Math.toRadians(FOV_Y_DEG / 2f);
        float visibleWorldHeight = 2f * cameraHeight * (float) Math.tan(halfFov);

        // add 1 block border top + bottom
        return Math.max(1, (int) Math.ceil(visibleWorldHeight) + (BORDER_BLOCKS * 2));
    }

    private void refreshVisibleChunks() {
        if (mapData == null || terrainGrid == null) {
            return;
        }

        int viewportWidth = Math.max(1, Math.min(mapData.width, computeVisibleBlocksX()));
        int viewportHeight = Math.max(1, Math.min(mapData.height, computeVisibleBlocksZ()));

        int visibleWidth = Math.min(mapData.width, viewportWidth + (BORDER_BLOCKS * 2));
        int visibleHeight = Math.min(mapData.height, viewportHeight + (BORDER_BLOCKS * 2));

        gridOriginX = Math.max(0, Math.min(gridOriginX, mapData.width - visibleWidth));
        gridOriginZ = Math.max(0, Math.min(gridOriginZ, mapData.height - visibleHeight));

        System.out.printf("[rebuildVisibleChunks] origin=(%d,%d) visible=(%d,%d) viewport=(%d,%d) layer=%d%n",
                gridOriginX, gridOriginZ, visibleWidth, visibleHeight, viewportWidth, viewportHeight, layerY);

        terrainGrid.rebuildVisibleChunks(layerY, mapData, gridOriginX, gridOriginZ, visibleWidth, visibleHeight);
    }

    private void changeLayer(int delta) {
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
        int viewportWidth = Math.max(1, Math.min(mapData.width, computeVisibleBlocksX()));
        int viewportHeight = Math.max(1, Math.min(mapData.height, computeVisibleBlocksZ()));

        int visibleWidth = Math.min(mapData.width, viewportWidth + (BORDER_BLOCKS * 2));
        int visibleHeight = Math.min(mapData.height, viewportHeight + (BORDER_BLOCKS * 2));

        gridOriginX += dx;
        gridOriginZ += dz;

        gridOriginX = Math.max(0, Math.min(gridOriginX, mapData.width - visibleWidth));
        gridOriginZ = Math.max(0, Math.min(gridOriginZ, mapData.height - visibleHeight));

        refreshVisibleChunks();
    }

    private void centerMapOnStart() {
        if (mapData == null) {
            return;
        }

        int viewportWidth = Math.max(1, computeVisibleBlocksX());
        int viewportHeight = Math.max(1, computeVisibleBlocksZ());

        int visibleWidth = Math.min(mapData.width, viewportWidth + (BORDER_BLOCKS * 2));
        int visibleHeight = Math.min(mapData.height, viewportHeight + (BORDER_BLOCKS * 2));

        gridOriginX = Math.max(0, (mapData.width - visibleWidth) / 2);
        gridOriginZ = Math.max(0, (mapData.height - visibleHeight) / 2);
    }

    private void positionCameraForMap() {
        float cameraHeight = computeTopDownCameraHeight();

        cam.setFrustumPerspective(FOV_Y_DEG, 1920f / 1080f, 0.1f, 10000f);
        cam.setLocation(new Vector3f(0f, cameraHeight, 0f));
        cam.lookAt(new Vector3f(0f, 0f, 0f), Vector3f.UNIT_Y);
    }

    /**
     * For a perspective camera: worldSizeOnScreenPx = imageHeightPx * (objectSize /
     * (2 * distance * tan(fov/2))) Solve for distance so a 1-unit cube is exactly
     * 48px tall.
     */
    private static float computeTopDownCameraHeight() {
        double halfFov = Math.toRadians(FOV_Y_DEG / 2.0);
        return (float) ((BLOCK_SIDE_WORLD_UNITS * SCREEN_HEIGHT_PX) / (2.0 * TARGET_BLOCK_SIZE_PX * Math.tan(halfFov)));
    }
}
