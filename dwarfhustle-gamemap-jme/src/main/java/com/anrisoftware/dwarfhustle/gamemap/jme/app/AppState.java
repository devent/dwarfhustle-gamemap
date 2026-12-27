package com.anrisoftware.dwarfhustle.gamemap.jme.app;

import com.anrisoftware.dwarfhustle.gamemap.model.resources.GameSettingsProvider;
import com.anrisoftware.resources.texts.external.TextResource;
import com.anrisoftware.resources.texts.external.TextsFactory;
import com.jme3.app.Application;
import com.jme3.app.state.BaseAppState;

import jakarta.inject.Inject;

/**
 * Application state.
 */
public class AppState extends BaseAppState {

    @Inject
    private GameSettingsProvider gs;

    private Application app;

    private TextResource title;

    @Inject
    public void setTextsFactory(TextsFactory factory) {
        final var texts = factory.create("AppTexts");
        this.title = texts.getResource("app_title", gs.get().locale.get());
    }

    public void setTitle(String worldMap, String gameMap) {
        app.getContext().setTitle(title.getText().formatted(worldMap, gameMap));
    }

    @Override
    protected void initialize(Application app) {
        this.app = app;
    }

    @Override
    protected void cleanup(Application app) {
    }

    @Override
    protected void onEnable() {
    }

    @Override
    protected void onDisable() {
    }

}
