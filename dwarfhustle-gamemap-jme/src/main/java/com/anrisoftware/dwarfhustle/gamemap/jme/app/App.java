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

import static akka.actor.typed.javadsl.AskPattern.ask;
import static com.anrisoftware.dwarfhustle.model.api.objects.GameMap.getGameMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.WorldMap.getWorldMap;
import static java.nio.charset.StandardCharsets.UTF_8;
import static java.time.Duration.ofMinutes;
import static java.time.Duration.ofSeconds;
import static org.apache.commons.io.filefilter.FileFilterUtils.and;
import static org.apache.commons.io.filefilter.FileFilterUtils.directoryFileFilter;
import static org.apache.commons.io.filefilter.FileFilterUtils.prefixFileFilter;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileFilter;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CompletionStage;

import javax.imageio.ImageIO;

import org.apache.commons.io.IOUtils;
import org.apache.commons.jcs3.JCS;

import com.anrisoftware.dwarfhustle.gamemap.jme.terrain.DebugCoordinateAxesState;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.AppCommand;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.AppErrorMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.resources.GameSettingsProvider;
import com.anrisoftware.dwarfhustle.gui.javafx.messages.AttachGuiMessage;
import com.anrisoftware.dwarfhustle.gui.javafx.messages.AttachGuiMessage.AttachGuiFinishedMessage;
import com.anrisoftware.dwarfhustle.model.actor.ActorSystemProvider;
import com.anrisoftware.dwarfhustle.model.actor.MessageActor.Message;
import com.anrisoftware.dwarfhustle.model.actor.ShutdownMessage;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.WorldMap;
import com.anrisoftware.dwarfhustle.model.db.rocksdb.RocksDbObjectsStore;
import com.anrisoftware.dwarfhustle.model.db.rocksdb.RocksDbObjectsStore.RocksDbObjectsStoreFactory;
import com.anrisoftware.dwarfhustle.model.db.strings.StringsLuceneStorage;
import com.anrisoftware.dwarfhustle.model.db.strings.StringsLuceneStorage.StringsLuceneStorageFactory;
import com.badlogic.ashley.core.Engine;
import com.google.inject.Guice;
import com.google.inject.Injector;
import com.jme3.app.DebugKeysAppState;
import com.jme3.app.LostFocusBehavior;
import com.jme3.app.SimpleApplication;
import com.jme3.app.StatsAppState;
import com.jme3.app.state.ConstantVerifierState;
import com.jme3.system.AppSettings;

import akka.actor.typed.ActorRef;
import jakarta.inject.Inject;
import lombok.Getter;
import lombok.SneakyThrows;
import lombok.extern.slf4j.Slf4j;
import picocli.CommandLine;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/**
 *
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class App extends SimpleApplication {

    @Command(name = "dwarf-hustle game-map", mixinStandardHelpOptions = true)
    @Getter
    static class AppCommandImpl implements AppCommand, Runnable {

        @Option(names = { "-dir" }, paramLabel = "GAME-DIR", description = "the game directory", required = true)
        private File gamedir;

        @Option(names = { "-skip" }, paramLabel = "SKIP-LOAD", description = "skip loading of the world")
        private boolean skipLoad = false;

        @Override
        public void run() {
            var injector = Guice.createInjector(new AppModule());
            var app = injector.getInstance(App.class);
            app.start(injector, this);
        }

    }

    public static void main(String[] args) {
        new CommandLine(new AppCommandImpl()).execute(args);
    }

    @Inject
    private Engine engine;

    @Inject
    private ActorSystemProvider actor;

    @Inject
    private GameSettingsProvider gsp;

    @Inject
    private RocksDbObjectsStoreFactory dbStoreFactory;

    @Inject
    private StringsLuceneStorageFactory stringsStorageFactory;

    private Injector parent;

    private AppCommandImpl command;

    private Injector injector;

    private StringsLuceneStorage soStorage;

    private RocksDbObjectsStore goStorage;

    private WorldMap wm;

    private GameMap gm;

    private AppState appState;

    private RocksDbObjectsStore moStorage;

    private Map<Long, RocksDbObjectsStore> gmStorages;

    public App() {
        super(new StatsAppState(), new ConstantVerifierState(), new DebugKeysAppState());
    }

    private void start(Injector parent, AppCommandImpl command) {
        this.parent = parent;
        this.command = command;
        setupApp();
        super.start();
    }

    @SneakyThrows
    private void setupApp() {
        this.injector = parent.createChildInjector(new GamemapJmeModule(this));
        getStateManager().attach(injector.getInstance(DebugCoordinateAxesState.class));
        this.appState = injector.getInstance(AppState.class);
        getStateManager().attach(appState);
        gsp.load();
        setShowSettings(false);
        var s = new AppSettings(true);
        loadAppIcon(s);
        s.setResizable(true);
        s.setWidth(gsp.get().windowWidth.get());
        s.setHeight(gsp.get().windowHeight.get());
        s.setVSync(false);
        s.setUseJoysticks(false);
        setLostFocusBehavior(LostFocusBehavior.PauseOnLostFocus);
        setSettings(s);
    }

    private void loadAppIcon(AppSettings s) throws IOException {
        var logo = ImageIO.read(getClass().getResource("/app/logo.png"));
        s.setIcons(new BufferedImage[] { logo });
        s.setTitle(IOUtils.toString(getClass().getResource("/app/title.txt"), UTF_8));
    }

    @Override
    public void simpleInitApp() {
        log.debug("simpleInitApp");
        createDb();
        createApp();
    }

    private void createApp() {
        AppActor.create(injector, ofSeconds(1), appState, command, soStorage, goStorage, moStorage)
                .whenComplete((_, ex) -> {
                    if (ex != null) {
                        log.error("AppActor.create", ex);
                        actor.tell(new AppErrorMessage(ex));
                    } else {
                        log.debug("AppActor created");
                    }
                });
    }

    private void createDb() {
        var root = command.getGamedir();
        var gameObjectsPath = new File(root, "objects");
        if (!gameObjectsPath.isDirectory()) {
            gameObjectsPath.mkdir();
        }
        this.gmStorages = new HashMap<Long, RocksDbObjectsStore>();
        for (var mapdir : root.listFiles((FileFilter) and(directoryFileFilter(), prefixFileFilter("map-")))) {
            loadGameMap(mapdir, gmStorages);
        }
        var stringsPath = new File(root, "strings");
        if (!stringsPath.isDirectory()) {
            stringsPath.mkdir();
        }
        this.soStorage = stringsStorageFactory.create(stringsPath.toPath());
        this.goStorage = dbStoreFactory.create(gameObjectsPath.toPath());
        this.wm = getWorldMap(goStorage, 0).orElseThrow();
        this.gm = getGameMap(goStorage, wm.getCurrentMap()).orElseThrow();
        this.moStorage = gmStorages.get(gm.getId());
    }

    private void loadGameMap(File mapdir, Map<Long, RocksDbObjectsStore> storages) {
        var storage = dbStoreFactory.create(mapdir.toPath());
        long mapId = Long.parseLong(mapdir.getName().substring("map-".length()));
        storages.put(mapId, storage);
    }

    private void attachGui(ActorRef<Message> receiver) {
        CompletionStage<AttachGuiFinishedMessage> result = ask(receiver, AttachGuiMessage::new, ofMinutes(1),
                actor.getActorSystem().scheduler());
        result.whenComplete((ret, ex) -> {
            if (ex != null) {
                log.error("AttachGuiMessage", ex);
                actor.tell(new AppErrorMessage(ex));
            } else if (ret instanceof AttachGuiFinishedMessage rm) {
                log.debug("AttachGuiFinishedMessage {}", ret);
                inputManager.deleteMapping(INPUT_MAPPING_EXIT);
                createGameMap();
            }
        });
    }

    private void createGameMap() {
    }

    @Override
    @SneakyThrows
    public void stop(boolean waitFor) {
        updateCammera(gsp);
        gsp.get().windowFullscreen.set(context.getSettings().isFullscreen());
        gsp.save();
        actor.get().tell(new ShutdownMessage());
        actor.shutdownWait();
        JCS.shutdown();
        soStorage.close();
        goStorage.close();
        gmStorages.values().forEach((it) -> it.close());
        super.stop(waitFor);
    }

    private void updateCammera(GameSettingsProvider gsp) {
        var camera = getCamera();
        if (camera == null) {
            return;
        }
        gsp.get().windowWidth.set(camera.getWidth());
        gsp.get().windowHeight.set(camera.getHeight());
    }

    @Override
    public void simpleUpdate(float tpf) {
        engine.update(tpf);
    }
}
