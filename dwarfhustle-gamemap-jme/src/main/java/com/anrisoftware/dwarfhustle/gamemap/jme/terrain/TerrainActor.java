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
package com.anrisoftware.dwarfhustle.gamemap.jme.terrain;

import static com.anrisoftware.dwarfhustle.model.actor.CreateActorMessage.createNamedActor;
import static com.anrisoftware.dwarfhustle.model.api.objects.GameMap.getGameMap;
import static com.anrisoftware.dwarfhustle.model.api.objects.KnowledgeObject.kid2Id;
import static com.anrisoftware.dwarfhustle.model.api.objects.WorldMap.getWorldMap;
import static com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.KnowledgeGetMessage.askKnowledgeIdByName;
import static java.time.Duration.ofSeconds;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;

import org.eclipse.collections.api.factory.primitive.IntLongMaps;
import org.eclipse.collections.api.factory.primitive.IntObjectMaps;
import org.eclipse.collections.api.map.primitive.IntLongMap;
import org.eclipse.collections.api.map.primitive.MutableIntObjectMap;
import org.eclipse.collections.api.map.primitive.MutableLongObjectMap;
import org.eclipse.collections.api.multimap.Multimap;

import com.anrisoftware.dwarfhustle.gamemap.jme.app.MaterialAssetsCacheActor;
import com.anrisoftware.dwarfhustle.gamemap.jme.app.ModelsAssetsCacheActor;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.MapCursorUpdateMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.MouseEnteredGuiMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.MouseExitedGuiMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.SetContinuedSelectingModeMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.SetMultiBlockSelectingModeMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.SetSingleBlockSelectingModeMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.messages.StartTerrainForGameMapMessage;
import com.anrisoftware.dwarfhustle.gamemap.model.resources.GameSettingsProvider;
import com.anrisoftware.dwarfhustle.model.actor.ActorSystemProvider;
import com.anrisoftware.dwarfhustle.model.actor.MessageActor.Message;
import com.anrisoftware.dwarfhustle.model.actor.ShutdownMessage;
import com.anrisoftware.dwarfhustle.model.api.map.KnowledgeBlock;
import com.anrisoftware.dwarfhustle.model.api.materials.Liquid;
import com.anrisoftware.dwarfhustle.model.api.objects.GameMap;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsSetter;
import com.anrisoftware.dwarfhustle.model.db.cache.MapObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.db.cache.StoredObjectsJcsCacheActor;
import com.anrisoftware.dwarfhustle.model.knowledge.powerloom.pl.PowerLoomKnowledgeActor;
import com.google.inject.Injector;
import com.google.inject.assistedinject.Assisted;
import com.jme3.app.Application;
import com.jme3.asset.AssetManager;
import com.jme3.asset.MaterialKey;

import akka.actor.typed.ActorRef;
import akka.actor.typed.Behavior;
import akka.actor.typed.javadsl.ActorContext;
import akka.actor.typed.javadsl.BehaviorBuilder;
import akka.actor.typed.javadsl.Behaviors;
import akka.actor.typed.javadsl.StashBuffer;
import akka.actor.typed.javadsl.StashOverflowException;
import akka.actor.typed.javadsl.TimerScheduler;
import akka.actor.typed.receptionist.ServiceKey;
import jakarta.inject.Inject;
import lombok.RequiredArgsConstructor;
import lombok.SneakyThrows;
import lombok.ToString;
import lombok.extern.slf4j.Slf4j;

/**
 * Sets the {@link GameMap} to the {@link TerrainState} that creates and renders
 * the terrain map.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class TerrainActor {

    public static final ServiceKey<Message> KEY = ServiceKey.create(Message.class, TerrainActor.class.getSimpleName());

    public static final String NAME = TerrainActor.class.getSimpleName();

    public static final int ID = KEY.hashCode();

    private static final Duration KNOWLEDGE_GET_TIMEOUT = ofSeconds(60);

    static final int BLOCK_MATERIAL_WATER = "water".hashCode();

    static final int BLOCK_MATERIAL_MAGMA = "magma".hashCode();

    static final int BLOCK_MATERIAL_SELECTED = "selected".hashCode();

    static final int BLOCK_MATERIAL_FOCUSED = "focused".hashCode();

    static final int OBJECT_BLOCK_CEILING = "OBJECT_BLOCK_CEILING".hashCode();

    static final int OBJECT_BLOCK_FOCUS = "OBJECT_BLOCK_FOCUS".hashCode();

    static final int UNDISCOVERED_MATERIAL = "UNDISCOVERED_MATERIAL".hashCode();

    static final int UNKNOWN_MATERIAL = "UNKNOWN_MATERIAL".hashCode();

    @RequiredArgsConstructor
    @ToString(callSuper = true)
    private static class InitialStateMessage extends Message {
        public final TerrainState terrainState;
        public final ObjectsGetter materials;
        public final ObjectsGetter models;
        public final IntLongMap knowledges;
        public final ObjectsGetter og;
        public final ObjectsSetter os;
        public final ObjectsGetter mg;
        public final ObjectsSetter ms;
    }

    @RequiredArgsConstructor
    @ToString(callSuper = true)
    private static class SetupErrorMessage extends Message {
        public final Throwable cause;
    }

    /**
     * Factory to create {@link TerrainActor}.
     *
     * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
     */
    public interface TerrainActorFactory {
        TerrainActor create(ActorContext<Message> context, StashBuffer<Message> stash, TimerScheduler<Message> timer);
    }

    /**
     * Creates the {@link TerrainActor}.
     *
     * @param actor
     */
    private static Behavior<Message> create(Injector injector, ActorSystemProvider actor) {
        return Behaviors.withTimers(timer -> Behaviors.withStash(100, stash -> Behaviors.setup(context -> {
            context.pipeToSelf(CompletableFuture.supplyAsync(() -> attachState(injector, actor)), (result, cause) -> {
                if (cause == null) {
                    return result;
                } else {
                    return new SetupErrorMessage(cause);
                }
            });
            return injector.getInstance(TerrainActorFactory.class).create(context, stash, timer).start(injector);
        })));
    }

    /**
     * Creates the {@link TerrainActor}.
     */
    public static CompletionStage<ActorRef<Message>> create(Injector injector, Duration timeout) {
        final var actor = injector.getInstance(ActorSystemProvider.class);
        return createNamedActor(actor.getActorSystem(), timeout, ID, KEY, NAME, create(injector, actor));
    }

    private static Message attachState(Injector injector, ActorSystemProvider actor) {
        final var app = injector.getInstance(Application.class);
        try {
            final var terrainState = injector.getInstance(TerrainState.class);
            final var ma = actor.getObjectGetterAsyncNow(MaterialAssetsCacheActor.ID);
            final var mo = actor.getObjectGetterAsyncNow(ModelsAssetsCacheActor.ID);
            final var og = actor.getObjectGetterAsyncNow(StoredObjectsJcsCacheActor.ID);
            final var os = actor.getObjectSetterAsyncNow(StoredObjectsJcsCacheActor.ID);
            final var ko = actor.getActorAsyncNow(PowerLoomKnowledgeActor.ID);
            final var mg = actor.getObjectGetterAsyncNow(MapObjectsJcsCacheActor.ID);
            final var ms = actor.getObjectSetterAsyncNow(MapObjectsJcsCacheActor.ID);
            final var s = injector.getInstance(ActorSystemProvider.class).getActorSystem();
            final var k = IntLongMaps.mutable.ofInitialCapacity(100);
            k.put(BLOCK_MATERIAL_WATER,
                    askKnowledgeIdByName(ko, KNOWLEDGE_GET_TIMEOUT, s.scheduler(), Liquid.TYPE, "water"));
            k.put(BLOCK_MATERIAL_MAGMA,
                    askKnowledgeIdByName(ko, KNOWLEDGE_GET_TIMEOUT, s.scheduler(), Liquid.TYPE, "magma"));
            k.put(OBJECT_BLOCK_CEILING, askKnowledgeIdByName(ko, KNOWLEDGE_GET_TIMEOUT, s.scheduler(),
                    KnowledgeBlock.TYPE, "block-ceiling"));
            k.put(OBJECT_BLOCK_FOCUS,
                    askKnowledgeIdByName(ko, KNOWLEDGE_GET_TIMEOUT, s.scheduler(), KnowledgeBlock.TYPE, "block-focus"));
            k.put(UNDISCOVERED_MATERIAL, 0xfffe);
            k.put(UNKNOWN_MATERIAL, 0xffff);
            k.put(BLOCK_MATERIAL_SELECTED, 0xfffd);
            k.put(BLOCK_MATERIAL_FOCUSED, 0xfffc);
            return new InitialStateMessage(terrainState, ma, mo, k.toImmutable(), og, os, mg, ms);
        } catch (final Exception ex) {
            return new SetupErrorMessage(ex);
        }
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
    private ActorSystemProvider actor;

    @Inject
    private Application app;

    @Inject
    private GameSettingsProvider gs;

    @Inject
    private AssetManager assets;

    private InitialStateMessage is;

    private Optional<StartTerrainForGameMapMessage> previousStartTerrainForGameMapMessage = Optional.empty();

    private MutableIntObjectMap<MaterialKey> materialKeys;

    private MutableLongObjectMap<Multimap<MaterialKey, Integer>> materialBlocks;

    private MutableLongObjectMap<Multimap<MaterialKey, Integer>> materialCeilings;

    private long undiscoveredMaterialId;

    private boolean hideUndiscovered;

    private int depthLayers;

    /**
     * Stash behavior. Returns a behavior for the messages:
     *
     * <ul>
     * <li>{@link InitialStateMessage}
     * <li>{@link SetupErrorMessage}
     * <li>{@link Message}
     * </ul>
     */
    @SneakyThrows
    public Behavior<Message> start(Injector injector) {
        this.materialKeys = IntObjectMaps.mutable.empty();
        this.hideUndiscovered = gs.get().hideUndiscovered.get();
        gs.get().hideUndiscovered.addListener((_, _, newValue) -> hideUndiscovered = newValue);
        this.depthLayers = gs.get().visibleDepthLayers.get();
        gs.get().visibleDepthLayers.addListener((_, _, newValue) -> depthLayers = newValue.intValue());
        return Behaviors.receive(Message.class)//
                .onMessage(InitialStateMessage.class, this::onInitialState)//
                .onMessage(SetupErrorMessage.class, this::onSetupError)//
                .onMessage(Message.class, this::stashOtherCommand)//
                .build();
    }

    private Behavior<Message> stashOtherCommand(Message m) {
        log.trace("stashOtherCommand: {}", m);
        try {
            buffer.stash(m);
        } catch (final StashOverflowException e) {
            log.error("stashOtherCommand", e);
        }
        return Behaviors.same();
    }

    private Behavior<Message> onSetupError(SetupErrorMessage m) {
        log.trace("onSetupError: {}", m);
        return Behaviors.stopped();
    }

    /**
     * Returns a behavior for the messages from {@link #getInitialBehavior()}
     */
    private Behavior<Message> onInitialState(InitialStateMessage m) {
        log.trace("onInitialState");
        is = m;
        undiscoveredMaterialId = kid2Id(is.knowledges.get(UNDISCOVERED_MATERIAL));
        return buffer.unstashAll(getInitialBehavior()//
                .build());
    }

    /**
     * Reacts to the {@link StartTerrainForGameMapMessage} message.
     */
    private Behavior<Message> onStartTerrainForGameMap(StartTerrainForGameMapMessage m) {
        log.debug("onStartTerrainForGameMap {}", m);
        final var gm = getGameMap(is.og, m.gm).orElseThrow();
        previousStartTerrainForGameMapMessage = Optional.of(m);
        app.enqueue(() -> {
            is.terrainState.setGameMap(gm);
            app.getStateManager().attach(is.terrainState);
        });
        gs.get().mouseEnteredGui.addListener((_, _, newv) -> {
            if (newv) {
                actor.tell(new MouseEnteredGuiMessage());
            } else {
                actor.tell(new MouseExitedGuiMessage());
            }
        });
        return Behaviors.same();
    }

    /**
     * <ul>
     * <li>
     * </ul>
     */
    private Behavior<Message> onShutdown(ShutdownMessage m) {
        log.trace("onShutdown {}", m);
        timer.cancelAll();
        return Behaviors.stopped();
    }

    /**
     * <ul>
     * <li>
     * </ul>
     */
    @SneakyThrows
    private Behavior<Message> onMapCursorUpdate(MapCursorUpdateMessage m) {
        log.trace("onMapCursorUpdate {}", m);
        final var wm = getWorldMap(is.og, 0).orElseThrow();
        final var gm = getGameMap(is.og, wm.getCurrentMap()).orElseThrow();
        return Behaviors.same();
    }

    /**
     * @see SetMultiBlockSelectingModeMessage
     */
    @SneakyThrows
    private Behavior<Message> onSetMultiBlockSelectingMode(SetMultiBlockSelectingModeMessage m) {
        log.trace("onSetMultiBlockSelectingMode {}", m);
        // is.selectBlockState.setMultiSelectEnabled(m.enabled);
        return Behaviors.same();
    }

    /**
     * @see SetSingleBlockSelectingModeMessage
     */
    @SneakyThrows
    private Behavior<Message> onSetSingleBlockSelectingMode(SetSingleBlockSelectingModeMessage m) {
        log.trace("onSetSingleBlockSelectingMode {}", m);
        // is.selectBlockState.setSingleSelectEnabled(m.enabled);
        return Behaviors.same();
    }

    /**
     * @see SetContinuedSelectingModeMessage
     */
    @SneakyThrows
    private Behavior<Message> onSetContinuedSelectingMode(SetContinuedSelectingModeMessage m) {
        log.trace("onSetContinuedSelectingMode {}", m);
        // is.selectBlockState.setContinuedSelectEnabled(m.enabled);
        return Behaviors.same();
    }

    /**
     * Returns a behavior for the messages:
     *
     * <ul>
     * <li>{@link ShutdownMessage}
     * </ul>
     */
    private BehaviorBuilder<Message> getInitialBehavior() {
        return Behaviors.receive(Message.class)//
                .onMessage(ShutdownMessage.class, this::onShutdown)//
                .onMessage(StartTerrainForGameMapMessage.class, this::onStartTerrainForGameMap)//
                .onMessage(MapCursorUpdateMessage.class, this::onMapCursorUpdate)//
                .onMessage(SetMultiBlockSelectingModeMessage.class, this::onSetMultiBlockSelectingMode)//
                .onMessage(SetSingleBlockSelectingModeMessage.class, this::onSetSingleBlockSelectingMode)//
                .onMessage(SetContinuedSelectingModeMessage.class, this::onSetContinuedSelectingMode)//
        ;
    }
}
