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

import static com.anrisoftware.dwarfhustle.model.actor.CreateActorMessage.createNamedActor;
import static com.anrisoftware.dwarfhustle.model.api.objects.GameMap.getGameMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.StringObject.getStringObject;
import static com.anrisoftware.dwarfhustle.model.api.objects.WorldMap.getWorldMap;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeGetMessage.askKnowledgeObjects;
import static java.time.Duration.ofSeconds;
import static java.util.concurrent.CompletableFuture.supplyAsync;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

import org.dwarfhustle.gamemap.tester.gui.javafx.actor.TesterMainPanelActor;

import com.anrisoftware.dwarfhustle.gamemap.console.actor.ConsoleActor;
import com.anrisoftware.dwarfhustle.gamemap.console.actor.SetTimeWorldMessage;
import com.anrisoftware.dwarfhustle.gamemap.console.actor.SetVisibleDepthLayersMessage;
import com.anrisoftware.dwarfhustle.gamemap.jme.lights.SunActor;
import com.anrisoftware.dwarfhustle.gamemap.jme.terrain.TerrainActor;
import com.anrisoftware.dwarfhustle.gamemap.model.cache.AppCachesConfig;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.AppCommand;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.AppErrorMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.AssetsResponseMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.LoadModelsMessage.LoadModelsErrorMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.LoadModelsMessage.LoadModelsSuccessMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.LoadTexturesMessage.LoadTexturesErrorMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.LoadTexturesMessage.LoadTexturesSuccessMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.LoadedGameMapMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.SetGameMapMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.StartTerrainForGameMapMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.resources.GameSettingsProvider;
import com.anrisoftware.dwarfhustle.gui.javafx.messages.AttachGuiMessage;
import com.anrisoftware.dwarfhustle.gui.javafx.messages.AttachGuiMessage.AttachGuiFinishedMessage;
import com.anrisoftware.dwarfhustle.model.actor.ActorSystemProvider;
import com.anrisoftware.dwarfhustle.model.actor.MessageActor.Message;
import com.anrisoftware.dwarfhustle.model.actor.ShutdownMessage;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.MapChunk;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsSetter;
import com.anrisoftware.dwarfhustle.model.db.cache.CacheResponseMessage;
import com.anrisoftware.dwarfhustle.model.db.cache.CacheResponseMessage.CacheErrorMessage;
import com.anrisoftware.dwarfhustle.model.db.cache.MapObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.db.cache.StoredObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.db.cache.StringObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.db.rocksdb.RocksDbObjectsStore;
import com.anrisoftware.dwarfhustle.model.db.strings.StringsLuceneStorage;
import com.anrisoftware.dwarfhustle.model.knowledge.evrete.TerrainKnowledge;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.DefaultLoadKnowledges;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeResponseMessage;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeResponseMessage.KnowledgeResponseErrorMessage;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeResponseMessage.KnowledgeResponseSuccessMessage;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.PowerLoomKnowledgeActor;
import com.google.inject.Injector;
import com.google.inject.assistedinject.Assisted;
import com.jme3.app.Application;

import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.BehaviorBuilder;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.StashBuffer;
import akka.actor.typed.javadsl.TimerScheduler;
import akka.actor.typed.receptionist.ServiceKey;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;

/**
 * Acts on the messages:
 * <ul>
 * <li>{@link LoadedGameMapMessage}</li>
 * </ul>
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class AppActor {

    private static final Duration ACTOR_TIMEOUT = ofSeconds(30);

    public static final ServiceKey<Message> KEY = ServiceKey.create(Message.class, AppActor.class.getSimpleName());

    public static final String NAME = AppActor.class.getSimpleName();

    public static final int ID = KEY.hashCode();

    @RequiredArgsConstructor
    @ToString
    private static class InitialStateMessage extends Message {
        public final AppState appState;
        public final ObjectsGetter og;
        public final ObjectsSetter os;
        public final ObjectsGetter sg;
        public final ObjectsSetter ss;
        public final ActorRef<Message> knowledgeActor;
    }

    @RequiredArgsConstructor
    @ToString
    private static class SetupErrorMessage extends Message {
        public final Throwable cause;
    }

    @RequiredArgsConstructor
    @ToString
    private static class CheckGameMapCachedMessage extends Message {
        private final ActorRef<Message> loadActor;
        private final GameMap gm;
    }

    @RequiredArgsConstructor
    @ToString
    private static class WrappedCacheResponse extends Message {
        private final CacheResponseMessage<?> response;
    }

    @RequiredArgsConstructor
    @ToString
    private static class WrappedKnowledgeResponse extends Message {
        private final KnowledgeResponseMessage response;
    }

    @RequiredArgsConstructor
    @ToString
    private static class WrappedAssetsCacheResponse extends Message {
        private final AssetsResponseMessage<?> response;
    }

    @RequiredArgsConstructor
    @ToString
    private static class SetupGameMessage extends Message {
    }

    @RequiredArgsConstructor
    @ToString
    private static class WrappedAttachGuiFinishedMessage extends Message {
        private final AttachGuiFinishedMessage response;
    }

    /**
     * Factory to create {@link AppActor}.
     *
     * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
     */
    public interface AppActorFactory {
        AppActor create(ActorContext<Message> context, StashBuffer<Message> stash, TimerScheduler<Message> timer,
                AppCommand command);
    }

    /**
     * Creates the {@link AppActor}.
     */
    public static CompletionStage<ActorRef<Message>> create(Injector injector, Duration timeout, AppState appState,
            AppCommand command, StringsLuceneStorage soStorage, RocksDbObjectsStore goStorage,
            RocksDbObjectsStore moStorage) {
        var system = injector.getInstance(ActorSystemProvider.class).getActorSystem();
        return createNamedActor(system, timeout, ID, KEY, NAME,
                create(injector, appState, command, soStorage, goStorage, moStorage));
    }

    private static Behavior<Message> create(Injector injector, AppState appState, AppCommand command,
            StringsLuceneStorage soStorage, RocksDbObjectsStore goStorage, RocksDbObjectsStore moStorage) {
        return Behaviors.withTimers(timer -> Behaviors.withStash(100, stash -> Behaviors.setup(context -> {
            context.pipeToSelf(createActors(injector, appState, command, context, soStorage, goStorage, moStorage),
                    (result, cause) -> {
                        if (cause == null) {
                            return result;
                        } else {
                            log.error("AppActor.create", cause);
                            return new SetupErrorMessage(cause);
                        }
                    });
            return injector.getInstance(AppActorFactory.class).create(context, stash, timer, command).start(injector);
        })));
    }

    private static CompletionStage<Message> createActors(Injector injector, AppState appState, AppCommand command,
            ActorContext<Message> context, StringsLuceneStorage soStorage, RocksDbObjectsStore goStorage,
            RocksDbObjectsStore moStorage) {
        return CompletableFuture.supplyAsync(
                () -> createActors0(injector, appState, command, soStorage, goStorage, moStorage),
                context.getExecutionContext());
    }

    @SneakyThrows
    private static Message createActors0(Injector injector, AppState appState, AppCommand command,
            StringsLuceneStorage soStorage, RocksDbObjectsStore goStorage, RocksDbObjectsStore moStorage) {
        injector.getInstance(AppCachesConfig.class).create(command.getGamedir());
        var actor = injector.getInstance(ActorSystemProvider.class);
        CompletableFuture.allOf( //
                createGameObjectsCache(injector, actor, goStorage, goStorage).toCompletableFuture(), //
                createMapObjectsCache(injector, actor, moStorage, moStorage).toCompletableFuture(), //
                createPowerLoom(injector, actor).toCompletableFuture(), //
                createKnowledgeCache(injector, actor).toCompletableFuture(), //
                createConsole(injector, actor).toCompletableFuture(), //
                createStringsCacheStage(injector, actor, soStorage, soStorage).toCompletableFuture(), //
                createMaterialAssetsCacheActor(injector, actor).toCompletableFuture(), //
                createModelsAssetsCacheActor(injector, actor).toCompletableFuture(), //
                createSunActor(injector, actor).toCompletableFuture(), //
                createGameTickActor(injector, actor).toCompletableFuture(), //
                createGuiActor(injector, actor).toCompletableFuture(), //
                createTerrainActor(injector, actor).toCompletableFuture() //
        ).//
                toCompletableFuture().get(30, TimeUnit.SECONDS);
        return new InitialStateMessage(appState, actor.getObjectGetterAsyncNow(StoredObjectsJcsCacheActor.ID),
                actor.getObjectSetterAsyncNow(StoredObjectsJcsCacheActor.ID),
                actor.getObjectGetterAsyncNow(StringObjectsJcsCacheActor.ID),
                actor.getObjectSetterAsyncNow(StringObjectsJcsCacheActor.ID),
                actor.getActorAsyncNow(PowerLoomKnowledgeActor.ID));
    }

    private static CompletionStage<ActorRef<Message>> createTerrainActor(Injector injector, ActorSystemProvider actor) {
        var task = TerrainActor.create(injector, ACTOR_TIMEOUT);
        return task.whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("Error create TerrainActor " + TerrainActor.ID, ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("TerrainActor created " + TerrainActor.ID);
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createGuiActor(Injector injector, ActorSystemProvider actor) {
        var task = TesterMainPanelActor.create(injector, ACTOR_TIMEOUT);
        return task.whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("Error create TesterMainPanelActor " + TesterMainPanelActor.ID, ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("TesterMainPanelActor created " + TesterMainPanelActor.ID);
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createStringsCacheStage(Injector injector,
            ActorSystemProvider actor, ObjectsGetter og, ObjectsSetter os) {
        return createStringsCache(injector, actor, supplyAsync(() -> og), supplyAsync(() -> os));
    }

    private static CompletionStage<ActorRef<Message>> createStringsCache(Injector injector, ActorSystemProvider actor,
            CompletionStage<ObjectsGetter> og, CompletionStage<ObjectsSetter> os) {
        var task = StringObjectsJcsCacheActor.create(injector, ofSeconds(1), og, os);
        return task.whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("Error create cache " + StringObjectsJcsCacheActor.ID, ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("Cache created " + StringObjectsJcsCacheActor.ID);
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createSunActor(Injector injector, ActorSystemProvider actor) {
        var task = SunActor.create(injector, ACTOR_TIMEOUT);
        return task.whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("SunActor.create", ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("SunActor created");
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createGameObjectsCache(Injector injector,
            ActorSystemProvider actor, ObjectsGetter og, ObjectsSetter os) {
        var task = StoredObjectsJcsCacheActor.create(injector, ACTOR_TIMEOUT, supplyAsync(() -> og),
                supplyAsync(() -> os));
        return task.whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("StoredObjectsJcsCacheActor create", ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("StoredObjectsJcsCacheActor created");
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createMapObjectsCache(Injector injector,
            ActorSystemProvider actor, ObjectsGetter mg, ObjectsSetter ms) {
        var task = MapObjectsJcsCacheActor.create(injector, ACTOR_TIMEOUT, supplyAsync(() -> mg),
                supplyAsync(() -> ms));
        return task.whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("MapObjectsJcsCacheActor create error", ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("MapObjectsJcsCacheActor created");
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createMaterialAssetsCacheActor(Injector injector,
            ActorSystemProvider actor) {
        var task = MaterialAssetsCacheActor.create(injector, ACTOR_TIMEOUT);
        return task.whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("MaterialAssetsCacheActor.create", ex);
            } else {
                log.debug("MaterialAssetsCacheActor created");
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createModelsAssetsCacheActor(Injector injector,
            ActorSystemProvider actor) {
        var task = ModelsAssetsCacheActor.create(injector, ACTOR_TIMEOUT);
        return task.whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("ModelsAssetsCacheActor.create", ex);
            } else {
                log.debug("ModelsAssetsCacheActor created");
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createPowerLoom(Injector injector, ActorSystemProvider actor) {
        return PowerLoomKnowledgeActor.create(injector, ofSeconds(1), actor.getActorAsync(KnowledgeJcsCacheActor.ID),
                actor.getObjectGetterAsync(KnowledgeJcsCacheActor.ID)).whenComplete((_, ex) -> {
                    if (ex != null) {
                        log.error("Error PowerLoomKnowledgeActor.create", ex);
                        actor.tell(new AppErrorMessage(ex));
                    } else {
                        log.debug("PowerLoomKnowledgeActor created");
                    }
                });
    }

    private static CompletionStage<ActorRef<Message>> createKnowledgeCache(Injector injector,
            ActorSystemProvider actor) {
        return KnowledgeJcsCacheActor.create(injector, ofSeconds(10)).whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("Error KnowledgeJcsCacheActor.create", ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("KnowledgeJcsCacheActor created");
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createConsole(Injector injector, ActorSystemProvider actor) {
        return ConsoleActor.create(injector, ACTOR_TIMEOUT).whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("ConsoleActor.create", ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("ConsoleActor created");
            }
        });
    }

    private static CompletionStage<ActorRef<Message>> createGameTickActor(Injector injector,
            ActorSystemProvider actor) {
        return GameTickActor.create(injector, ACTOR_TIMEOUT).whenComplete((_, ex) -> {
            if (ex != null) {
                log.error("GameTickActor.create", ex);
                actor.tell(new AppErrorMessage(ex));
            } else {
                log.debug("GameTickActor created");
            }
        });
    }

    @Inject
    @Assisted
    private ActorContext<Message> context;

    @Inject
    @Assisted
    private StashBuffer<Message> buffer;

    @Inject
    @Assisted
    private TimerScheduler<Message> timer;

    @Inject
    @Assisted
    private AppCommand command;

    @Inject
    private ActorSystemProvider actor;

    @Inject
    private GameSettingsProvider ogs;

    @Inject
    private Application app;

    @SuppressWarnings("rawtypes")
    private ActorRef<CacheResponseMessage> objectsAdapter;

    private ActorRef<KnowledgeResponseMessage> knowledgeAdapter;

    private Injector injector;

    @SuppressWarnings("rawtypes")
    private ActorRef<AssetsResponseMessage> assetsCacheAdapter;

    private boolean knowledgeLoaded = false;

    private boolean texturesLoaded = false;

    private boolean modelsLoaded = false;

    private final boolean mapCacheLoaded = false;

    private TerrainKnowledge terrainKnowledge;

    private InitialStateMessage im;

    private ActorRef<AttachGuiFinishedMessage> attachGuiResponseAdapter;

    /**
     * Stash behavior. Returns a behavior for the messages:
     *
     * <ul>
     * <li>{@link InitialStateMessage}
     * <li>{@link SetupErrorMessage}
     * <li>{@link Message}
     * </ul>
     */
    public Behavior<Message> start(Injector injector) {
        this.injector = injector;
        this.objectsAdapter = context.messageAdapter(CacheResponseMessage.class, WrappedCacheResponse::new);
        this.knowledgeAdapter = context.messageAdapter(KnowledgeResponseMessage.class, WrappedKnowledgeResponse::new);
        this.assetsCacheAdapter = context.messageAdapter(AssetsResponseMessage.class, WrappedAssetsCacheResponse::new);
        return Behaviors.receive(Message.class)//
                .onMessage(InitialStateMessage.class, this::onInitialState)//
                .onMessage(SetupErrorMessage.class, this::onSetupError)//
                .onMessage(Message.class, this::stashOtherCommand)//
                .build();
    }

    private Behavior<Message> stashOtherCommand(Message m) {
        log.trace("stashOtherCommand: {}", m);
        buffer.stash(m);
        return Behaviors.same();
    }

    private Behavior<Message> onSetupError(SetupErrorMessage m) {
        log.trace("onSetupError: {}", m);
        return Behaviors.stopped();
    }

    /**
     * Returns initial behavior.
     */
    private Behavior<Message> onInitialState(InitialStateMessage m) {
        log.trace("onInitialState");
        this.im = m;
        loadKnowledge(m.knowledgeActor);
        final var wm = getWorldMap(im.og, 0).orElseThrow();
        final var gm = getGameMap(im.og, wm.getCurrentMap()).orElseThrow();
        this.context.getSelf().tell(new LoadedGameMapMessage(wm, gm));
        this.attachGuiResponseAdapter = context.messageAdapter(AttachGuiFinishedMessage.class,
                WrappedAttachGuiFinishedMessage::new);
        actor.tell(new AttachGuiMessage(attachGuiResponseAdapter));
        return buffer.unstashAll(getInitialBehavior()//
                .build());
    }

    /**
     * @see LoadedGameMapMessage
     */
    @SneakyThrows
    private Behavior<Message> onLoadedGameMapMessage(LoadedGameMapMessage m) {
        log.trace("onLoadedGameMapMessage {}", m);
        final var wmname = getStringObject(im.sg, m.wm.getName()).orElseThrow();
        final var gmname = getStringObject(im.sg, m.gm.getName()).orElseThrow();
        app.enqueue(() -> im.appState.setTitle(wmname.getS(), gmname.getS()));
        return Behaviors.same();
    }

    private void loadKnowledge(ActorRef<Message> knowledgeActor) {
        var loaded = new DefaultLoadKnowledges();
        loaded.loadKnowledges(
                (timeout, type) -> askKnowledgeObjects(knowledgeActor, timeout, actor.getScheduler(), type));
        this.terrainKnowledge = new TerrainKnowledge();
        this.terrainKnowledge.setLoadedKnowledges(loaded);
    }

    /**
     * <ul>
     * <li>
     * </ul>
     */
    private Behavior<Message> onSetVisibleDepthLayers(SetVisibleDepthLayersMessage m) {
        log.trace("onSetVisibleDepthLayers {}", m);
        ogs.get().visibleDepthLayers.set(m.layers);
        return Behaviors.same();
    }

    /**
     * Starts the loading of the map blocks by first retrieving the root map block
     * from the database. On success the method
     * {@link #onWrappedObjectsResponse(WrappedObjectsResponse)} with the message
     * {@link LoadObjectSuccessMessage} with a {@link MapChunk} object should be
     * called.
     */
    private Behavior<Message> onSetGameMap(SetGameMapMessage m) {
        log.trace("onSetGameMap {}", m);
        return Behaviors.same();
    }

    /**
     * <ul>
     * <li>
     * </ul>
     */
    private Behavior<Message> onSetTimeWorld(SetTimeWorldMessage m) {
        log.trace("onSetTimeWorld {}", m);
        return Behaviors.same();
    }

    /**
     * <ul>
     * <li>
     * </ul>
     */
    private Behavior<Message> onWrappedCacheResponse(WrappedCacheResponse m) {
        // log.debug("onWrappedCacheResponse {}", m);
        var response = m.response;
        if (response instanceof CacheErrorMessage<?> rm) {
            log.error("Cache error", rm);
            actor.tell(new AppErrorMessage(rm.error));
            return Behaviors.stopped();
        }
        return Behaviors.same();
    }

    /**
     * Handles {@link WrappedKnowledgeResponse}. Returns a behavior for the messages
     * from {@link #getInitialBehavior()}.
     */
    private Behavior<Message> onWrappedKnowledgeResponse(WrappedKnowledgeResponse m) {
        log.trace("onWrappedKnowledgeBaseResponse {}", m);
        if (m.response instanceof KnowledgeResponseErrorMessage rm) {
            log.error("Error load knowledge", rm.error);
            actor.tell(new AppErrorMessage(rm.error));
            return Behaviors.stopped();
        } else if (m.response instanceof KnowledgeResponseSuccessMessage _) {
            this.knowledgeLoaded = true;
        }
        return Behaviors.same();
    }

    /**
     * Handles {@link WrappedAssetsCacheResponse}. Returns a behavior for the
     * messages from {@link #getInitialBehavior()}.
     */
    private Behavior<Message> onWrappedAssetsCacheResponse(WrappedAssetsCacheResponse m) {
        log.trace("onWrappedMaterialAssetsResponse {}", m);
        if (m.response instanceof LoadTexturesErrorMessage rm) {
            log.error("Error load textures", rm.e);
            actor.tell(new AppErrorMessage(rm.e));
            return Behaviors.stopped();
        } else if (m.response instanceof LoadModelsErrorMessage rm) {
            log.error("Error load models", rm.e);
            actor.tell(new AppErrorMessage(rm.e));
            return Behaviors.stopped();
        } else if (m.response instanceof LoadTexturesSuccessMessage _) {
            this.texturesLoaded = true;
        } else if (m.response instanceof LoadModelsSuccessMessage _) {
            this.modelsLoaded = true;
        }
        return Behaviors.same();
    }

    /**
     * Handles {@link WrappedAttachGuiFinishedMessage}. Returns a behavior for the
     * messages from {@link #getInitialBehavior()}.
     */
    private Behavior<Message> onWrappedAttachGuiFinishedMessage(WrappedAttachGuiFinishedMessage m) {
        log.trace("onWrappedAttachGuiFinishedMessage {}", m);
        final var wm = getWorldMap(im.og, 0).orElseThrow();
        actor.tell(new StartTerrainForGameMapMessage(wm.getId(), wm.getCurrentMap()));
        return Behaviors.same();
    }

    /**
     * <ul>
     * <li>
     * </ul>
     */
    private Behavior<Message> onShutdown(ShutdownMessage m) {
        log.trace("onShutdown {}", m);
        app.enqueue(() -> {
        });
        return Behaviors.stopped();
    }

    /**
     * Returns a behavior for the messages:
     *
     * <ul>
     * <li>{@link LoadedGameMapMessage}
     * <li>{@link ShutdownMessage}
     * <li>{@link SetVisibleDepthLayersMessage}
     * <li>{@link SetGameMapMessage}
     * <li>{@link SetTimeWorldMessage}
     * <li>{@link WrappedCacheResponse}
     * <li>{@link WrappedAssetsCacheResponse}
     * <li>{@link WrappedAttachGuiFinishedMessage}
     * </ul>
     */
    private BehaviorBuilder<Message> getInitialBehavior() {
        return Behaviors.receive(Message.class)//
                .onMessage(LoadedGameMapMessage.class, this::onLoadedGameMapMessage)//
                .onMessage(ShutdownMessage.class, this::onShutdown)//
                .onMessage(SetVisibleDepthLayersMessage.class, this::onSetVisibleDepthLayers)//
                .onMessage(SetGameMapMessage.class, this::onSetGameMap)//
                .onMessage(SetTimeWorldMessage.class, this::onSetTimeWorld)//
                .onMessage(WrappedCacheResponse.class, this::onWrappedCacheResponse)//
                .onMessage(WrappedKnowledgeResponse.class, this::onWrappedKnowledgeResponse)//
                .onMessage(WrappedAssetsCacheResponse.class, this::onWrappedAssetsCacheResponse)//
                .onMessage(WrappedAttachGuiFinishedMessage.class, this::onWrappedAttachGuiFinishedMessage)//
        ;
    }
}
