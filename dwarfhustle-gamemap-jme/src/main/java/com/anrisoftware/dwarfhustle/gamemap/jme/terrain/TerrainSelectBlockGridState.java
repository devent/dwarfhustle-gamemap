package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import static com.jme3.input.MouseInput.BUTTON_LEFT;

import org.apache.commons.math3.util.FastMath;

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
        camera.setLocation(new Vector3f(-2.0f, 0f, 50.821163f));
        System.out.printf("camera.getLocation() %s\n", camera.getLocation()); // TODO
        camera.getLocation().subtract(oldCameraLoc, worldCameraLocDiff);
        System.out.printf("worldCameraLocDiff %s\n", worldCameraLocDiff); // TODO
        sceneCenterLeftTop.set(FastMath.abs(worldCameraLocDiff.x), FastMath.abs(worldCameraLocDiff.y),
                FastMath.abs(worldCameraLocDiff.z));
        camera.getScreenCoordinates(sceneCenterLeftTop, sceneCenterLeftTop);
        Vector3f screenCameraLocDiff = sceneCenterLeftTop
                .subtractLocal(camera.getWidth() / 2f, camera.getHeight() / 2f, 0f).divideLocal(2f);
        System.out.printf("screenCameraLocDiff %s\n", screenCameraLocDiff); // TODO
        float mx = evt.getX() - screenCameraLocDiff.x, my = evt.getY();
        System.out.printf("%f/%f\n", mx, my); // TODO
        int w = 32, h = 32;
        float sw = 35f, sh = 35f;
        int x = FastMath.round((mx + sw * 2f) / sw);
        int y = FastMath.round((camera.getWidth() - my - sh * 2f) / sh);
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
