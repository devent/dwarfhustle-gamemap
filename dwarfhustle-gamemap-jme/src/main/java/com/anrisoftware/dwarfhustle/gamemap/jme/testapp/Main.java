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
import java.nio.file.Paths;

import javax.imageio.ImageIO;

import com.jme3.app.DebugKeysAppState;
import com.jme3.app.FlyCamAppState;
import com.jme3.app.LostFocusBehavior;
import com.jme3.app.SimpleApplication;
import com.jme3.app.StatsAppState;
import com.jme3.app.state.ConstantVerifierState;
import com.jme3.collision.CollisionResult;
import com.jme3.collision.CollisionResults;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.light.AmbientLight;
import com.jme3.light.DirectionalLight;
import com.jme3.material.Material;
import com.jme3.math.ColorRGBA;
import com.jme3.math.Vector3f;
import com.jme3.renderer.queue.RenderQueue;
import com.jme3.scene.Geometry;
import com.jme3.scene.Node;
import com.jme3.scene.shape.Sphere;
import com.jme3.system.AppSettings;

/**
 * Top-down zoomable and pannable layer viewer with persistent 64x64 block
 * properties, interactive layer selection (+ / - keys, mouse wheel).
 *
 * Heightmap import is now programmatic via
 * loadHeightmapFromStream(InputStream).
 */
public class Main extends SimpleApplication {

    // world (at least 512x512x512)
    private static final int WORLD_SIZE = 512;
    private static final int CHUNK_SIZE = 16;

    // default layer (Y) we will render and interact with
    private int layerY = 64;

    // visible square size limits (blocks)
    private static final int MAX_SIZE = 64;
    private static final int MIN_SIZE = 24;

    // runtime visible size (starts at MAX_SIZE)
    private int visibleSize = MAX_SIZE;

    private BlockWorld world;
    private Node layerNode;

    // top-left of the 64x64 logical numbering grid (world coords)
    private int gridOriginX, gridOriginZ;

    // heatmap toggle
    private boolean heatmap = false;

    private BufferedImage preloadedImage;

    private static final int WORLD_HEIGHT = 512;

    private int mapSizeX = 512;
    private int mapSizeZ = 512;

    public static void main(String[] args) throws IOException {
        Main app = new Main();

        // load BufferedImage before starting the app
        BufferedImage img;
        try (InputStream in = Files
                .newInputStream(Paths.get("/home/devent/Downloads/heightmaps_20261020_101759_1762m-64-64.png"))) {
            img = ImageIO.read(in);
        }
        app.setPreloadedImage(img);

        app.start();
    }

    public Main() {
        super(new StatsAppState(), new ConstantVerifierState(), new DebugKeysAppState(), new FlyCamAppState());
        setShowSettings(false);
        var s = new AppSettings(true);
        s.setResizable(true);
        s.setWidth(1920);
        s.setHeight(1080);
        s.setVSync(false);
        s.setOpenCLSupport(false);
        setLostFocusBehavior(LostFocusBehavior.PauseOnLostFocus);
        setSettings(s);
    }

    @Override
    public void simpleInitApp() {
        flyCam.setEnabled(false);
        // map size is derived from preloaded image if provided, otherwise default
        // 512x512
        if (preloadedImage != null) {
            mapSizeX = preloadedImage.getWidth();
            mapSizeZ = preloadedImage.getHeight();

            // minimum accepted image size is 64x64
            if (mapSizeX < 64 || mapSizeZ < 64) {
                throw new IllegalArgumentException("Image too small: minimum accepted size is 64x64");
            }
        }

        world = new BlockWorld(mapSizeX, WORLD_HEIGHT, mapSizeZ, CHUNK_SIZE);
        layerNode = new Node("layer");
        rootNode.attachChild(layerNode);

        if (preloadedImage != null) {
            try {
                world.loadHeightMap(preloadedImage);
                System.out.println("Loaded heightmap: " + mapSizeX + "x" + mapSizeZ);
            } catch (IOException e) {
                e.printStackTrace();
            }
        }

        // visible size is 64x64 for all valid maps (minimum accepted size is 64x64)
        visibleSize = Math.min(64, Math.min(mapSizeX, mapSizeZ));

        gridOriginX = 0;
        gridOriginZ = 0;
        clampGridOrigin();

        viewPort.setBackgroundColor(new ColorRGBA(0.02f, 0.03f, 0.08f, 1f));

        AmbientLight ambient = new AmbientLight();
        ambient.setColor(new ColorRGBA(0.8f, 0.8f, 0.85f, 1f));
        rootNode.addLight(ambient);

        DirectionalLight sun = new DirectionalLight();
        sun.setDirection(new Vector3f(-0.7f, -1f, -0.5f).normalizeLocal());
        sun.setColor(new ColorRGBA(1f, 0.95f, 0.85f, 1f));
        rootNode.addLight(sun);

        positionCameraForVisibleSize();
        rebuildLayerMesh();

        // input: left click to place an object on the clicked block on the layer
        inputManager.addMapping("Place", new MouseButtonTrigger(MouseInput.BUTTON_LEFT));
        inputManager.addListener(placeListener, "Place");

        // zoom keys: Z = zoom in (smaller visible area), X = zoom out (larger)
        inputManager.addMapping("ZoomIn", new KeyTrigger(KeyInput.KEY_Z));
        inputManager.addMapping("ZoomOut", new KeyTrigger(KeyInput.KEY_X));
        inputManager.addListener(zoomListener, "ZoomIn", "ZoomOut");

        // pan with arrow keys (one block per press)
        inputManager.addMapping("PanLeft", new KeyTrigger(KeyInput.KEY_LEFT));
        inputManager.addMapping("PanRight", new KeyTrigger(KeyInput.KEY_RIGHT));
        inputManager.addMapping("PanUp", new KeyTrigger(KeyInput.KEY_UP)); // north
        inputManager.addMapping("PanDown", new KeyTrigger(KeyInput.KEY_DOWN)); // south
        inputManager.addListener(panListener, "PanLeft", "PanRight", "PanUp", "PanDown");

        // heatmap toggle H
        inputManager.addMapping("ToggleHeatmap", new KeyTrigger(KeyInput.KEY_H));
        inputManager.addListener(heatmapListener, "ToggleHeatmap");

        // layer up/down keys (equals/+ and minus/- including numpad)
        inputManager.addMapping("LayerUp", new KeyTrigger(KeyInput.KEY_EQUALS), // '=' (often requires shift to get '+')
                new KeyTrigger(KeyInput.KEY_ADD)); // numpad '+'
        inputManager.addMapping("LayerDown", new KeyTrigger(KeyInput.KEY_MINUS), // '-'
                new KeyTrigger(KeyInput.KEY_SUBTRACT));// numpad '-'
        inputManager.addListener(layerKeyListener, "LayerUp", "LayerDown");

        // mouse wheel (axis) for layer changes
        inputManager.addMapping("WheelUp", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        inputManager.addMapping("WheelDown", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));
        inputManager.addListener(wheelListener, "WheelUp", "WheelDown");
    }

    /** Set a preloaded heightmap image before calling start(). */
    public void setPreloadedImage(BufferedImage img) {
        this.preloadedImage = img;
    }

    /**
     * Programmatic heightmap loader. Accepts an InputStream (PNG image), enqueues
     * work on the jME thread, installs the heightmap, recenters/clamps the grid
     * origin to the top-left, and rebuilds the mesh.
     *
     * The world size now follows the image size, while the visible window remains
     * capped at 64x64 and will shrink for smaller images.
     */
    public void loadHeightmapFromStream(InputStream in) {
        enqueue(() -> {
            try {
                boolean ok = world.loadHeightMap(in);
                if (ok) {
                    System.out.println("Heightmap loaded from stream: " + world.worldSizeX + "x" + world.worldSizeZ);

                    // world size follows image size
                    gridOriginX = 0;
                    gridOriginZ = 0;

                    // visible size is 64x64 at max, but can shrink for smaller maps
                    visibleSize = Math.min(64, Math.min(world.worldSizeX, world.worldSizeZ));
                    if (visibleSize < 1) {
                        visibleSize = 1;
                    }

                    clampGridOrigin();
                    positionCameraForVisibleSize();
                    rebuildLayerMesh();
                } else {
                    System.out.println("Heightmap could not be loaded into the world.");
                }
            } catch (IOException e) {
                e.printStackTrace();
                System.out.println("Failed to load heightmap from stream: " + e.getMessage());
            }
        });
    }

    private final ActionListener placeListener = new ActionListener() {
        @Override
        public void onAction(String name, boolean isPressed, float tpf) {
            if (!isPressed)
                return;

            Vector3f click3d = cam.getWorldCoordinates(inputManager.getCursorPosition(), 0f);
            Vector3f dir = cam.getWorldCoordinates(inputManager.getCursorPosition(), 1f).subtractLocal(click3d)
                    .normalizeLocal();
            com.jme3.math.Ray ray = new com.jme3.math.Ray(click3d, dir);

            CollisionResults results = new CollisionResults();
            layerNode.collideWith(ray, results);
            if (results.size() > 0) {
                CollisionResult cr = results.getClosestCollision();
                Vector3f pt = cr.getContactPoint();

                int bx = (int) Math.floor(pt.x);
                int by = layerY;
                int bz = (int) Math.floor(pt.z);

                float objX = bx + 0.5f;
                float objZ = bz + 0.5f;
                float objY = by + 1.0f + 0.25f;

                Sphere sph = new Sphere(16, 16, 0.25f);
                Geometry g = new Geometry("placed", sph);
                Material mat = new Material(assetManager, "Common/MatDefs/Misc/Unshaded.j3md");
                mat.setColor("Color", ColorRGBA.randomColor());
                g.setMaterial(mat);
                g.setLocalTranslation(objX, objY, objZ);
                rootNode.attachChild(g);
            }
        }
    };

    private final ActionListener zoomListener = new ActionListener() {
        @Override
        public void onAction(String name, boolean isPressed, float tpf) {
            if (!isPressed)
                return;
            if ("ZoomIn".equals(name)) {
                setVisibleSize(visibleSize - 1);
            } else if ("ZoomOut".equals(name)) {
                setVisibleSize(visibleSize + 1);
            }
        }
    };

    private final ActionListener panListener = new ActionListener() {
        @Override
        public void onAction(String name, boolean isPressed, float tpf) {
            if (!isPressed)
                return;
            if ("PanLeft".equals(name)) {
                pan(-1, 0);
            } else if ("PanRight".equals(name)) {
                pan(1, 0);
            } else if ("PanUp".equals(name)) {
                pan(0, -1); // north/decrease Z
            } else if ("PanDown".equals(name)) {
                pan(0, 1); // south/increase Z
            }
        }
    };

    private final ActionListener heatmapListener = new ActionListener() {
        @Override
        public void onAction(String name, boolean isPressed, float tpf) {
            if (!isPressed)
                return;
            heatmap = !heatmap;
            System.out.println("Heatmap: " + (heatmap ? "ON" : "OFF"));
            rebuildLayerMesh();
        }
    };

    private final ActionListener layerKeyListener = new ActionListener() {
        @Override
        public void onAction(String name, boolean isPressed, float tpf) {
            if (!isPressed)
                return;
            if ("LayerUp".equals(name)) {
                changeLayer(1);
            } else if ("LayerDown".equals(name)) {
                changeLayer(-1);
            }
        }
    };

    private final AnalogListener wheelListener = new AnalogListener() {
        @Override
        public void onAnalog(String name, float value, float tpf) {
            if ("WheelUp".equals(name)) {
                changeLayer(1);
            } else if ("WheelDown".equals(name)) {
                changeLayer(-1);
            }
        }
    };

    private void changeLayer(int delta) {
        int newLayer = layerY + delta;
        setLayerY(newLayer);
    }

    private void setLayerY(int newLayer) {
        int clamped = Math.max(0, Math.min(WORLD_SIZE - 1, newLayer));
        if (clamped == layerY)
            return;
        layerY = clamped;
        System.out.println("Layer Y = " + layerY);
        positionCameraForVisibleSize(); // keep camera height appropriate for the layer
        rebuildLayerMesh();
    }

    private void pan(int dx, int dz) {
        gridOriginX += dx;
        gridOriginZ += dz;
        clampGridOrigin();
        positionCameraForVisibleSize();
        rebuildLayerMesh();
    }

    private void setVisibleSize(int newSize) {
        int clamped = Math.max(MIN_SIZE, Math.min(MAX_SIZE, newSize));
        if (clamped == visibleSize)
            return;
        visibleSize = clamped;
        positionCameraForVisibleSize();
        rebuildLayerMesh();
        System.out.println("Visible size set to: " + visibleSize + "x" + visibleSize);
    }

    private void clampGridOrigin() {
        if (gridOriginX < 0)
            gridOriginX = 0;
        if (gridOriginZ < 0)
            gridOriginZ = 0;

        if (gridOriginX + visibleSize > world.worldSizeX) {
            gridOriginX = world.worldSizeX - visibleSize;
        }
        if (gridOriginZ + visibleSize > world.worldSizeZ) {
            gridOriginZ = world.worldSizeZ - visibleSize;
        }

        if (gridOriginX < 0)
            gridOriginX = 0;
        if (gridOriginZ < 0)
            gridOriginZ = 0;
    }

    private void positionCameraForVisibleSize() {
        float centerX = gridOriginX + visibleSize * 0.5f;
        float centerZ = gridOriginZ + visibleSize * 0.5f;
        cam.setLocation(new Vector3f(centerX, 280f, centerZ));
        cam.lookAt(new Vector3f(centerX, 200f, centerZ), Vector3f.UNIT_Y);    }

    private void rebuildLayerMesh() {
        layerNode.detachAllChildren();

        int minX = gridOriginX;
        int minZ = gridOriginZ;

        if (minX + visibleSize > world.worldSizeX) {
            minX = world.worldSizeX - visibleSize;
        }
        if (minZ + visibleSize > world.worldSizeZ) {
            minZ = world.worldSizeZ - visibleSize;
        }

        if (minX < 0) minX = 0;
        if (minZ < 0) minZ = 0;

        Geometry layer = TopDownTerrainMeshGenerator.buildTopDownTerrain(
                world,
                minX,
                minZ,
                visibleSize,
                visibleSize,
                assetManager
        );

        if (layer != null) {
            layer.setShadowMode(RenderQueue.ShadowMode.CastAndReceive);
            layerNode.attachChild(layer);
        }
}

    @Override
    public void simpleUpdate(float tpf) {
        // nothing else per-frame; camera is controlled by pan/zoom keys and layer
        // changes
    }

    @Override
    public void destroy() {
        inputManager.removeListener(placeListener);
        inputManager.removeListener(zoomListener);
        inputManager.removeListener(panListener);
        inputManager.removeListener(heatmapListener);
        inputManager.removeListener(layerKeyListener);
        inputManager.removeListener(wheelListener);
        super.destroy();
    }
}
