package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.asset.AssetManager;
import com.jme3.input.InputManager;
import com.jme3.input.KeyInput;
import com.jme3.input.MouseInput;
import com.jme3.input.RawInputListener;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.AnalogListener;
import com.jme3.input.controls.KeyTrigger;
import com.jme3.input.controls.MouseAxisTrigger;
import com.jme3.input.event.JoyAxisEvent;
import com.jme3.input.event.JoyButtonEvent;
import com.jme3.input.event.KeyInputEvent;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.input.event.TouchEvent;
import com.jme3.math.Quaternion;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;

import jakarta.inject.Inject;
import jakarta.inject.Named;

/**
 * Renders the terrain.
 */
public class TerrainState extends BaseAppState {

    private GameMap gameMap;
    private TerrainMapData mapData;
    private TerrainGrid terrainGrid;

    private int layerY = 0;
    private int gridOriginX = 0;
    private int gridOriginZ = 0;

    private static final float BLOCK_SIDE_WORLD_UNITS = 1.0f; // 0.5 half-size * 2
    private static final float DEFAULT_BLOCK_SIZE_PX = 48.0f;
    private static final float MIN_BLOCK_SIZE_PX = 16.0f;
    private static final float MAX_BLOCK_SIZE_PX = 256.0f;
    private static final float ZOOM_STEP = 1.08f;

    private static final float SCREEN_HEIGHT_PX = 1080.0f;
    private static final float FOV_Y_DEG = 45.0f;
    private static final int BORDER_BLOCKS = 1;

    private float blockSizePx = DEFAULT_BLOCK_SIZE_PX;

    private boolean shiftPressed = false;

    private boolean middleMousePressed = false;
    private static final float MIDDLE_MOUSE_DRAG_SENSITIVITY = 4.0f;

    private float dragAccumX = 0f;
    private float dragAccumZ = 0f;

    private static final float CAMERA_DRAG_SENSITIVITY_DEG = 0.25f;

    private boolean shiftLeftMousePressed = false;
    private float cameraRotationZDeg = 0.0f;
    private float cameraRotationXDeg = 0.0f;

    @Inject
    @Named("sceneNode")
    private Node rootNode;

    @Inject
    private AssetManager assetManager;

    @Inject
    private ViewPort viewPort;

    @Inject
    private InputManager inputManager;

    @Inject
    private Camera camera;

    public void setGameMap(GameMap gameMap) {
        if (gameMap == null) {
            throw new IllegalArgumentException("gameMap must not be null");
        }
        this.gameMap = gameMap;
        if (rootNode != null) {
            loadMapFromGameMap();
            centerMapOnStart();
            refreshVisibleChunks();
            positionCameraForMap();
        }
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void cleanup(Application app) {
        removeInput(app.getInputManager());
    }

    @Override
    protected void onDisable() {
    }

    @Override
    protected void initialize(Application app) {
        if (gameMap == null) {
            throw new IllegalStateException("Set the GameMap before attaching TerrainState");
        }
        loadMapFromGameMap();
        centerMapOnStart();
        refreshVisibleChunks();
        initInput();
        positionCameraForMap();
    }

    public void paintTerrain(int x, int z, int layer, int terrainType) {
        if (mapData == null || x < 0 || x >= mapData.getWidth() || z < 0 || z >= mapData.getHeight() || layer < 0
                || layer >= mapData.getDepth()) {
            return;
        }

        mapData.setTerrainType(x, z, layer, terrainType);
        int visibleWidth = Math.max(1, Math.min(mapData.getWidth(), computeVisibleBlocksX()));
        int visibleHeight = Math.max(1, Math.min(mapData.getHeight(), computeVisibleBlocksZ()));

        int chunkWidth = visibleWidth + (BORDER_BLOCKS * 2);
        int chunkHeight = visibleHeight + (BORDER_BLOCKS * 2);

        int minLayer = Math.max(0, layer - 3);
        for (int renderLayer = layer; renderLayer >= minLayer; renderLayer--) {
            terrainGrid.invalidateChunkAt(x, z, renderLayer, chunkWidth, chunkHeight);
        }

        refreshVisibleChunks();
    }

    private void removeInput(InputManager inputManager) {
    }

    private enum Inputs {

    }

    private void initInput() {
        inputManager.addMapping("PanLeft", new KeyTrigger(KeyInput.KEY_LEFT));
        inputManager.addMapping("PanRight", new KeyTrigger(KeyInput.KEY_RIGHT));
        inputManager.addMapping("PanUp", new KeyTrigger(KeyInput.KEY_UP));
        inputManager.addMapping("PanDown", new KeyTrigger(KeyInput.KEY_DOWN));
        inputManager.addMapping("ZoomIn", new KeyTrigger(KeyInput.KEY_PGUP));
        inputManager.addMapping("ZoomOut", new KeyTrigger(KeyInput.KEY_PGDN));

        inputManager.addMapping("ShiftZoomLeft", new KeyTrigger(KeyInput.KEY_LSHIFT));
        inputManager.addMapping("ShiftZoomRight", new KeyTrigger(KeyInput.KEY_RSHIFT));

        inputManager.addMapping("WheelUp", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, false));
        inputManager.addMapping("WheelDown", new MouseAxisTrigger(MouseInput.AXIS_WHEEL, true));

        inputManager.addMapping("ResetCamera", new KeyTrigger(KeyInput.KEY_R));

        ActionListener listener = (name, pressed, tpf) -> {
            if ("ShiftZoomLeft".equals(name) || "ShiftZoomRight".equals(name)) {
                shiftPressed = pressed;
                return;
            }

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
                zoomCamera(+1);
                break;
            case "ZoomOut":
                zoomCamera(-1);
                break;
            case "ResetCamera":
                resetCamera();
                break;
            default:
                break;
            }
        };

        inputManager.addListener(listener, "PanLeft", "PanRight", "PanUp", "PanDown", "ZoomIn", "ZoomOut",
                "ShiftZoomLeft", "ShiftZoomRight", "ResetCamera");

        inputManager.addListener(new AnalogListener() {
            @Override
            public void onAnalog(String name, float value, float tpf) {
                if ("WheelUp".equals(name)) {
                    if (shiftPressed) {
                        zoomCamera(+1);
                    } else {
                        changeLayer(1);
                    }
                } else if ("WheelDown".equals(name)) {
                    if (shiftPressed) {
                        zoomCamera(-1);
                    } else {
                        changeLayer(-1);
                    }
                }
            }
        }, "WheelUp", "WheelDown");

        inputManager.addRawInputListener(new RawInputListener() {
            @Override
            public void beginInput() {
            }

            @Override
            public void endInput() {
            }

            @Override
            public void onJoyAxisEvent(JoyAxisEvent evt) {
            }

            @Override
            public void onJoyButtonEvent(JoyButtonEvent evt) {
            }

            @Override
            public void onMouseMotionEvent(MouseMotionEvent evt) {
                if (shiftLeftMousePressed) {
                    float dx = evt.getDX();
                    float dy = evt.getDY();

                    cameraRotationZDeg += dx * CAMERA_DRAG_SENSITIVITY_DEG;
                    cameraRotationXDeg += dy * CAMERA_DRAG_SENSITIVITY_DEG;

                    cameraRotationZDeg = normalizeAngle(cameraRotationZDeg);
                    cameraRotationXDeg = normalizeAngle(cameraRotationXDeg);

                    positionCameraForMap();
                    return;
                }

                if (!middleMousePressed) {
                    return;
                }

                float dx = evt.getDX() / MIDDLE_MOUSE_DRAG_SENSITIVITY;
                float dy = evt.getDY() / MIDDLE_MOUSE_DRAG_SENSITIVITY;

                dragAccumX += dx;
                dragAccumZ += dy;

                int panX = Math.round(dragAccumX);
                int panZ = Math.round(dragAccumZ);

                if (panX != 0 || panZ != 0) {
                    pan(panX, -panZ);

                    dragAccumX -= panX;
                    dragAccumZ -= panZ;
                }
            }

            @Override
            public void onMouseButtonEvent(MouseButtonEvent evt) {
                if (evt.getButtonIndex() == MouseInput.BUTTON_LEFT) {
                    shiftLeftMousePressed = evt.isPressed() && shiftPressed;

                    if (evt.isPressed() && !shiftPressed) {
                        pickBlockAtCursor();
                    }
                }
                if (evt.getButtonIndex() == MouseInput.BUTTON_MIDDLE) {
                    middleMousePressed = evt.isPressed();

                    if (middleMousePressed) {
                        dragAccumX = 0f;
                        dragAccumZ = 0f;
                    }
                }
            }

            @Override
            public void onKeyEvent(KeyInputEvent evt) {
            }

            @Override
            public void onTouchEvent(TouchEvent evt) {
            }
        });
    }

    private void loadMapFromGameMap() {
        this.mapData = new GameMapTerrainData(gameMap);

        if (terrainGrid != null) {
            terrainGrid.clearWaterProcessors();
            rootNode.detachChild(terrainGrid.getNode());
        }

        terrainGrid = new TerrainGrid(assetManager, mapData.getWidth(), mapData.getHeight(), mapData.getDepth());
        terrainGrid.configureWater(viewPort, rootNode);
        rootNode.attachChild(terrainGrid.getNode());

        gridOriginX = 0;
        gridOriginZ = 0;

    }

    private void zoomCamera(int direction) {
        if (mapData == null) {
            return;
        }

        Vector2f cursor = inputManager.getCursorPosition();
        float mouseScreenX = cursor.x;
        float mouseScreenY = cursor.y;

        int prevVisibleWidth = Math.max(1, Math.min(mapData.getWidth(), computeVisibleBlocksX()));
        int prevVisibleHeight = Math.max(1, Math.min(mapData.getHeight(), computeVisibleBlocksZ()));

        float viewportWidth = Math.max(1f, camera.getWidth());
        float viewportHeight = Math.max(1f, camera.getHeight());

        float xRatio = clamp(mouseScreenX / viewportWidth, 0f, 1f);
        float zRatio = clamp(mouseScreenY / viewportHeight, 0f, 1f);

        float anchorMapX = gridOriginX + (xRatio * prevVisibleWidth);
        float anchorMapZ = gridOriginZ + (zRatio * prevVisibleHeight);

        float nextZoom = blockSizePx;
        if (direction > 0) {
            nextZoom *= ZOOM_STEP;
        } else {
            nextZoom /= ZOOM_STEP;
        }
        blockSizePx = clamp(nextZoom, MIN_BLOCK_SIZE_PX, MAX_BLOCK_SIZE_PX);

        positionCameraForMap();
        refreshVisibleChunks();

        int newVisibleWidth = Math.max(1, Math.min(mapData.getWidth(), computeVisibleBlocksX()));
        int newVisibleHeight = Math.max(1, Math.min(mapData.getHeight(), computeVisibleBlocksZ()));

        int newOriginX = Math.round(anchorMapX - (xRatio * newVisibleWidth));
        int newOriginZ = Math.round(anchorMapZ - (zRatio * newVisibleHeight));

        gridOriginX = clamp(newOriginX, 0, Math.max(0, mapData.getWidth() - newVisibleWidth));
        gridOriginZ = clamp(newOriginZ, 0, Math.max(0, mapData.getHeight() - newVisibleHeight));

        System.out.printf("[zoomCamera] originX/originY: %d/%d size: %f\n", gridOriginX, gridOriginZ, blockSizePx);

        refreshVisibleChunks();
    }

    private void rotateCameraX(float deltaDegrees) {
        cameraRotationXDeg += deltaDegrees;
        positionCameraForMap();
    }

    private void resetCamera() {
        blockSizePx = DEFAULT_BLOCK_SIZE_PX;
        cameraRotationXDeg = 0f;
        cameraRotationZDeg = 0f;

        centerMapOnStart();
        positionCameraForMap();
        refreshVisibleChunks();
    }

    private int screenToMapCellX(float mouseScreenX, int visibleWidth, int originX) {
        float viewportWidth = Math.max(1f, camera.getWidth());
        float ratioX = clamp(mouseScreenX / viewportWidth, 0f, 1f);
        return Math.max(0, Math.min(mapData.getWidth() - 1, originX + Math.round(ratioX * visibleWidth)));
    }

    private int screenToMapCellZ(float mouseScreenY, int visibleHeight, int originZ) {
        float viewportHeight = Math.max(1f, camera.getHeight());
        float ratioY = clamp(mouseScreenY / viewportHeight, 0f, 1f);
        return Math.max(0, Math.min(mapData.getHeight() - 1, originZ + Math.round(ratioY * visibleHeight)));
    }

    private static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private float getBlockSizePx() {
        return blockSizePx;
    }

    private int computeVisibleBlocksX() {
        float viewWidthPx = camera.getWidth() > 0 ? camera.getWidth() : 1920f;
        float visibleWorldWidth = viewWidthPx / getBlockSizePx();
        return Math.max(1, (int) Math.ceil(visibleWorldWidth) + (BORDER_BLOCKS * 2));
    }

    private int computeVisibleBlocksZ() {
        float viewHeightPx = camera.getHeight() > 0 ? camera.getHeight() : 1080f;
        float visibleWorldHeight = viewHeightPx / getBlockSizePx();
        return Math.max(1, (int) Math.ceil(visibleWorldHeight) + (BORDER_BLOCKS * 2));
    }

    private void refreshVisibleChunks() {
        if (mapData == null || terrainGrid == null) {
            return;
        }

        int viewportWidth = Math.max(1, Math.min(mapData.getWidth(), computeVisibleBlocksX()));
        int viewportHeight = Math.max(1, Math.min(mapData.getHeight(), computeVisibleBlocksZ()));

        int visibleWidth = Math.min(mapData.getWidth(), viewportWidth + (BORDER_BLOCKS * 2));
        int visibleHeight = Math.min(mapData.getHeight(), viewportHeight + (BORDER_BLOCKS * 2));

        gridOriginX = Math.max(0, Math.min(gridOriginX, mapData.getWidth() - visibleWidth));
        gridOriginZ = Math.max(0, Math.min(gridOriginZ, mapData.getHeight() - visibleHeight));

        // System.out.printf("[rebuildVisibleChunks] o=(%d,%d) v=(%d,%d)
        // viewport=(%d,%d) blockSizePx=%.1f layer=%d%n",
        // gridOriginX, gridOriginZ, visibleWidth, visibleHeight, viewportWidth,
        // viewportHeight, blockSizePx,
        // layerY);

        terrainGrid.rebuildVisibleChunks(layerY, mapData, gridOriginX, gridOriginZ, visibleWidth, visibleHeight,
                computeTopDownCameraHeight());
    }

    private void changeLayer(int delta) {
        int newLayer = layerY + delta;
        int maxLayer = mapData.getDepth() - 1;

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
        int viewportWidth = Math.max(1, Math.min(mapData.getWidth(), computeVisibleBlocksX()));
        int viewportHeight = Math.max(1, Math.min(mapData.getHeight(), computeVisibleBlocksZ()));

        int visibleWidth = Math.min(mapData.getWidth(), viewportWidth + (BORDER_BLOCKS * 2));
        int visibleHeight = Math.min(mapData.getHeight(), viewportHeight + (BORDER_BLOCKS * 2));

        gridOriginX += dx;
        gridOriginZ += dz;

        gridOriginX = Math.max(0, Math.min(gridOriginX, mapData.getWidth() - visibleWidth));
        gridOriginZ = Math.max(0, Math.min(gridOriginZ, mapData.getHeight() - visibleHeight));

        refreshVisibleChunks();
    }

    private void centerMapOnStart() {
        if (mapData == null) {
            return;
        }

        int viewportWidth = Math.max(1, computeVisibleBlocksX());
        int viewportHeight = Math.max(1, computeVisibleBlocksZ());

        int visibleWidth = Math.min(mapData.getWidth(), viewportWidth + (BORDER_BLOCKS * 2));
        int visibleHeight = Math.min(mapData.getHeight(), viewportHeight + (BORDER_BLOCKS * 2));

        gridOriginX = Math.max(0, (mapData.getWidth() - visibleWidth) / 2);
        gridOriginZ = Math.max(0, (mapData.getHeight() - visibleHeight) / 2);
    }

    private void positionCameraForMap() {
        positionCameraForMapPer();
    }

    private void positionCameraForMapPer() {
        float cameraHeight = computeTopDownCameraHeight();

        float pitch = (float) Math.toRadians(cameraRotationXDeg);
        float yaw = (float) Math.toRadians(cameraRotationZDeg);

        Quaternion pitchRotation = new Quaternion().fromAngleAxis(pitch, Vector3f.UNIT_X);

        Quaternion yawRotation = new Quaternion().fromAngleAxis(yaw, Vector3f.UNIT_Z);

        Vector3f cameraOffset = yawRotation.mult(pitchRotation.mult(new Vector3f(0f, cameraHeight, 0f)));

        camera.setFrustumPerspective(FOV_Y_DEG, 1920f / 1080f, 0.1f, 10000f);

        camera.setLocation(cameraOffset);
        camera.lookAt(new Vector3f(0f, 0f, 0f), Vector3f.UNIT_Y);
    }

    private void positionCameraForMapOrtho() {
        float cameraHeight = computeTopDownCameraHeight();

        float pitch = (float) Math.toRadians(cameraRotationXDeg);
        float yaw = (float) Math.toRadians(cameraRotationZDeg);

        Quaternion pitchRotation = new Quaternion().fromAngleAxis(pitch, Vector3f.UNIT_X);
        Quaternion yawRotation = new Quaternion().fromAngleAxis(yaw, Vector3f.UNIT_Z);
        Vector3f cameraOffset = yawRotation.mult(pitchRotation.mult(new Vector3f(0f, cameraHeight, 0f)));

        float viewportWidth = Math.max(1f, camera.getWidth());
        float viewportHeight = Math.max(1f, camera.getHeight());
        float halfWidth = viewportWidth / (2f * blockSizePx);
        float halfHeight = viewportHeight / (2f * blockSizePx);

        camera.setParallelProjection(true);
        camera.setFrustum(0.1f, 10000f, -halfWidth, halfWidth, halfHeight, -halfHeight);
        camera.setLocation(cameraOffset);

        // The map lies in the X-Z plane, so use Z as the camera's screen-up direction.
        camera.lookAt(new Vector3f(0f, 0f, 0f), Vector3f.UNIT_Z);
    }

    /**
     * The camera height is derived from the current target on-screen block size.
     * Smaller block sizes require the camera to move farther away. Larger block
     * sizes bring the camera closer.
     */
    private float computeTopDownCameraHeight() {
        double halfFov = Math.toRadians(FOV_Y_DEG / 2.0);
        return (float) ((BLOCK_SIDE_WORLD_UNITS * SCREEN_HEIGHT_PX) / (2.0 * getBlockSizePx() * Math.tan(halfFov)));
    }

    private static float normalizeAngle(float angle) {
        angle %= 360.0f;

        if (angle > 180.0f) {
            angle -= 360.0f;
        } else if (angle < -180.0f) {
            angle += 360.0f;
        }

        return angle;
    }

    private void pickBlockAtCursor() {
        if (mapData == null) {
            return;
        }

        Vector2f cursor = inputManager.getCursorPosition();
        Vector3f near = camera.getWorldCoordinates(cursor, 0f);
        Vector3f far = camera.getWorldCoordinates(cursor, 1f);
        Vector3f direction = far.subtract(near).normalizeLocal();

        if (Math.abs(direction.y) < 1e-6f) {
            return;
        }

        int viewportWidth = Math.max(1, Math.min(mapData.getWidth(), computeVisibleBlocksX()));
        int viewportHeight = Math.max(1, Math.min(mapData.getHeight(), computeVisibleBlocksZ()));
        int visibleWidth = Math.min(mapData.getWidth(), viewportWidth + BORDER_BLOCKS * 2);
        int visibleHeight = Math.min(mapData.getHeight(), viewportHeight + BORDER_BLOCKS * 2);

        float nearestHit = Float.POSITIVE_INFINITY;
        int pickedX = -1;
        int pickedZ = -1;

        for (int z = gridOriginZ; z < gridOriginZ + visibleHeight; z++) {
            for (int x = gridOriginX; x < gridOriginX + visibleWidth; x++) {
                int terrainType = mapData.getTerrainType(x, z, layerY);
                if (terrainType == MapImageLoader.VACUUM) {
                    continue;
                }

                float worldX = x - gridOriginX - visibleWidth / 2f;
                float worldZ = z - gridOriginZ - visibleHeight / 2f;
                float hitDistance;

                if (isTransparentPickTerrain(terrainType)) {
                    hitDistance = intersectRayWithTopFace(near, direction, worldX, worldZ);
                } else {
                    hitDistance = intersectRayWithBox(near, direction, worldX, -0.5f, worldZ, worldX + 1f, 0.5f,
                            worldZ + 1f);
                }

                if (hitDistance >= 0f && hitDistance < nearestHit) {
                    nearestHit = hitDistance;
                    pickedX = x;
                    pickedZ = z;
                }
            }
        }

        if (pickedX >= 0) {
            System.out.printf("Picked block: (%d, %d, %d)%n", pickedX, layerY, pickedZ);
        }
    }

    private static boolean isTransparentPickTerrain(int terrainType) {
        return terrainType == MapImageLoader.AIR || terrainType == MapImageLoader.WATER
                || terrainType == MapImageLoader.MAGMA;
    }

    private static float intersectRayWithTopFace(Vector3f origin, Vector3f direction, float x, float z) {
        if (Math.abs(direction.y) < 1e-6f) {
            return -1f;
        }

        float distance = (0.5f - origin.y) / direction.y;
        if (distance < 0f) {
            return -1f;
        }

        float hitX = origin.x + direction.x * distance;
        float hitZ = origin.z + direction.z * distance;

        return hitX >= x && hitX < x + 1f && hitZ >= z && hitZ < z + 1f ? distance : -1f;
    }

    private static float intersectRayWithBox(Vector3f origin, Vector3f direction, float minX, float minY, float minZ,
            float maxX, float maxY, float maxZ) {

        float tMin = Float.NEGATIVE_INFINITY;
        float tMax = Float.POSITIVE_INFINITY;

        float[] origins = { origin.x, origin.y, origin.z };
        float[] directions = { direction.x, direction.y, direction.z };
        float[] mins = { minX, minY, minZ };
        float[] maxs = { maxX, maxY, maxZ };

        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(directions[axis]) < 1e-6f) {
                if (origins[axis] < mins[axis] || origins[axis] > maxs[axis]) {
                    return -1f;
                }
                continue;
            }

            float t1 = (mins[axis] - origins[axis]) / directions[axis];
            float t2 = (maxs[axis] - origins[axis]) / directions[axis];

            tMin = Math.max(tMin, Math.min(t1, t2));
            tMax = Math.min(tMax, Math.max(t1, t2));

            if (tMax < tMin) {
                return -1f;
            }
        }

        if (tMax < 0f) {
            return -1f;
        }

        return tMin >= 0f ? tMin : tMax;
    }
}
