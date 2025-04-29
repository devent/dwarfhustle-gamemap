package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import static com.jme3.input.MouseInput.BUTTON_LEFT;
import static org.apache.commons.math3.util.FastMath.ceil;

import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;
import com.jme3.input.InputManager;
import com.jme3.input.RawInputListener;
import com.jme3.input.controls.ActionListener;
import com.jme3.input.controls.MouseButtonTrigger;
import com.jme3.input.event.JoyAxisEvent;
import com.jme3.input.event.JoyButtonEvent;
import com.jme3.input.event.KeyInputEvent;
import com.jme3.input.event.MouseButtonEvent;
import com.jme3.input.event.MouseMotionEvent;
import com.jme3.input.event.TouchEvent;
import com.jme3.math.Vector2f;
import com.jme3.math.Vector3f;
import com.jme3.renderer.Camera;
import com.jme3.scene.Node;

import jakarta.inject.Inject;
import jakarta.inject.Named;
import lombok.extern.slf4j.Slf4j;

/**
 * Selects the map block under the mouse cursor using a fix grid.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class TerrainSelectBlockGridState extends BaseAppState implements ActionListener, RawInputListener {

    private static final String LEFT_MOUSE_BUTTON_MAPPING = "SelectBlockGridState_LEFT_MOUSE_BUTTON_MAPPING";

    private static final String[] MAPPINGS = new String[] { LEFT_MOUSE_BUTTON_MAPPING };

    private final Vector2f mouse = new Vector2f();

    @Inject
    private InputManager inputManager;

    @Inject
    private Camera camera;

    @Inject
    @Named("sceneNode")
    private Node sceneNode;

    private final Vector3f oldCameraLoc = new Vector3f();

    private final Vector2f screenTopLeftLeftTop = new Vector2f();

    private final Vector3f sceneTopLeftLeftTop = new Vector3f();

    private final Vector2f screenTopLeftRightBottom = new Vector2f();

    private final Vector3f sceneTopLeftRightBottom = new Vector3f();

    private final Vector2f screenCenterLeftTop = new Vector2f();

    private final Vector3f sceneCenterLeftTop = new Vector3f();

    private final Vector2f screenCenterRightBottom = new Vector2f();

    private final Vector3f sceneCenterRightBottom = new Vector3f();

    private final Vector2f screenSize = new Vector2f();

    private final Vector3f worldMouse = new Vector3f();

    private final Vector2f screenMouse = new Vector2f();

    private final Vector3f sceneTopLeftWidthHeight = new Vector3f();

    private final Vector3f sceneCenterWidthHeight = new Vector3f();

    private final Vector3f worldCameraLocDiff = new Vector3f();

    private final Vector3f screenCameraLocDiff = new Vector3f();

    private boolean oldCamaraSet = false;

    @Override
    protected void initialize(Application app) {
    }

    @Override
    protected void cleanup(Application app) {
    }

    @Override
    protected void onEnable() {
        initKeys();
    }

    @Override
    protected void onDisable() {
        deleteKeys();
    }

    private void initKeys() {
        inputManager.addRawInputListener(this);
        inputManager.addListener(this, MAPPINGS);
        inputManager.addMapping(LEFT_MOUSE_BUTTON_MAPPING, new MouseButtonTrigger(BUTTON_LEFT));
    }

    private void deleteKeys() {
        inputManager.removeListener(this);
        for (final String element : MAPPINGS) {
            inputManager.deleteMapping(element);
        }
    }

    @Override
    public void onAction(String name, boolean isPressed, float tpf) {
    }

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
        if (!oldCamaraSet) {
            this.oldCamaraSet = true;
            oldCameraLoc.set(camera.getLocation());
        }
        camera.getLocation().subtract(oldCameraLoc, worldCameraLocDiff);
        int mx = evt.getX(), my = evt.getY();
        System.out.printf("%d/%d\n", mx, my); // TODO
        int w = 32, h = 32;
        screenTopLeftLeftTop.set(0f, 0f);
        screenSize.set(35f, 35f);
        screenTopLeftLeftTop.add(screenSize, screenTopLeftRightBottom);
        float projectionZPos = 0f;
        camera.getWorldCoordinates(screenTopLeftLeftTop, projectionZPos, sceneTopLeftLeftTop);
        camera.getWorldCoordinates(screenTopLeftRightBottom, projectionZPos, sceneTopLeftRightBottom);
        sceneTopLeftRightBottom.subtract(sceneTopLeftLeftTop, sceneTopLeftWidthHeight);
        screenCenterLeftTop.set(camera.getWidth() / 2f - screenSize.x / 2f,
                camera.getHeight() / 2f - screenSize.x / 2f);
        screenCenterLeftTop.add(screenSize, screenCenterRightBottom);
        camera.getWorldCoordinates(screenCenterLeftTop, projectionZPos, sceneCenterLeftTop);
        camera.getWorldCoordinates(screenCenterRightBottom, projectionZPos, sceneCenterRightBottom);
        sceneCenterRightBottom.subtract(sceneCenterLeftTop, sceneCenterWidthHeight);
        sceneCenterWidthHeight.set(2f, 2f, 2f);
        System.out.printf("sceneCenterWidthHeight %s\n", sceneCenterWidthHeight); // TODO
        screenMouse.set(mx, my);
        camera.getWorldCoordinates(screenMouse, 0.981555f, worldMouse);
        System.out.printf("worldMouse %s\n", worldMouse); // TODO
        System.out.printf("worldCameraLocDiff %s\n", worldCameraLocDiff); // TODO
        System.out.printf("screenCameraLocDiff %s\n", screenCameraLocDiff); // TODO
        // System.out.printf("worldMouse %s\n", worldMouse); // TODO
        // worldMouse.subtractLocal(worldCameraLocDiff.x, worldCameraLocDiff.y * 1.0f,
        // 0f);
        final int x = (int) ceil(worldMouse.x / sceneCenterWidthHeight.x + w / 2f - 1f);
        final int y = (int) ceil(-worldMouse.y / sceneCenterWidthHeight.y + h / 2f - 1f);
        System.out.printf("x/y %d/%d\n", x, y); // TODO
    }

    @Override
    public void onMouseButtonEvent(MouseButtonEvent evt) {
    }

    @Override
    public void onKeyEvent(KeyInputEvent evt) {
    }

    @Override
    public void onTouchEvent(TouchEvent evt) {
    }

}
