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
package com.anrisoftware.dwarfhustle.gamemap.jme.app;

import org.dwarfhustle.gamemap.tester.gui.javafx.actor.DwarfhustleGamemapTesterGuiJavafxActorModule;

import com.anrisoftware.dwarfhustle.gamemap.jme.lights.DwarfhustleGamemapJmeLightsModule;
import com.anrisoftware.dwarfhustle.gamemap.jme.terrain.DwarfhustleGamemapJmeTerrainModule;
import com.anrisoftware.dwarfhustle.gui.javafx.actor.DwarfhustleGamemapGuiJavafxUtilsModule;
import com.google.inject.AbstractModule;
import com.google.inject.Provides;
import com.jme3.app.Application;
import com.jme3.app.SimpleApplication;
import com.jme3.asset.AssetManager;
import com.jme3.input.InputManager;
import com.jme3.renderer.Camera;
import com.jme3.renderer.ViewPort;
import com.jme3.scene.Node;

import jakarta.inject.Named;

/**
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
public class GamemapJmeModule extends AbstractModule {

    private final SimpleApplication owner;

    private final Node sceneNode;

    public GamemapJmeModule(SimpleApplication owner) {
        this.owner = owner;
        this.sceneNode = new Node("sceneNode");
        owner.getRootNode().attachChild(sceneNode);
    }

    @Override
    protected void configure() {
        install(new DwarfhustleGamemapJmeAppModule());
        install(new DwarfhustleGamemapJmeTerrainModule());
        install(new DwarfhustleGamemapJmeLightsModule());
        // Gui
        install(new DwarfhustleGamemapTesterGuiJavafxActorModule());
        install(new DwarfhustleGamemapGuiJavafxUtilsModule());
    }

    @Provides
    public Application getApp() {
        return owner;
    }

    @Provides
    @Named("rootNode")
    public Node getRootNode() {
        return owner.getRootNode();
    }

    @Provides
    @Named("sceneNode")
    public Node getSceneNode() {
        return sceneNode;
    }

    @Provides
    public InputManager getInputManager() {
        return owner.getInputManager();
    }

    @Provides
    public AssetManager getAssetManager() {
        return owner.getAssetManager();
    }

    @Provides
    public Camera getCamera() {
        return owner.getCamera();
    }

    @Provides
    public ViewPort getViewPort() {
        return owner.getViewPort();
    }

}
