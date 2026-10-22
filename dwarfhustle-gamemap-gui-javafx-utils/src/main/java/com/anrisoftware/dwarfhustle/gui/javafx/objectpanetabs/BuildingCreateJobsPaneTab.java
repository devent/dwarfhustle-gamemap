/*
 * dwarfhustle-gamemap-gui-javafx-utils - Game map.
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
package com.anrisoftware.dwarfhustle.gui.javafx.objectpanetabs;

import static java.time.Duration.ofSeconds;

import com.anrisoftware.dwarfhustle.gui.javafx.actor.CreateJobsPanelActor;
import com.anrisoftware.dwarfhustle.gui.javafx.controllers.ObjectPaneController;
import com.anrisoftware.dwarfhustle.gui.javafx.messages.AttachGuiMessage;
import com.anrisoftware.dwarfhustle.gui.javafx.messages.ObjectPaneAttachToTabMessage;
import com.anrisoftware.dwarfhustle.gui.javafx.messages.ObjectPaneUpdateMessage;
import com.anrisoftware.dwarfhustle.gui.javafx.utils.JavaFxUtil;
import com.anrisoftware.dwarfhustle.model.actor.MessageActor.Message;
import com.anrisoftware.dwarfhustle.model.api.objects.KnowledgeGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.google.inject.Injector;

import akka.actor.typed.ActorRef;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import lombok.Data;
import lombok.SneakyThrows;
import lombok.val;
import lombok.extern.slf4j.Slf4j;

/**
 * Building create jobs pane tab.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Data
@Slf4j
public class BuildingCreateJobsPaneTab implements ObjectPaneTab {

    protected final int type;

    protected final long id;

    protected final ObjectsGetter og;

    protected final KnowledgeGetter kg;

    protected ActorRef<Message> actor;

    @Override
    @SneakyThrows
    public void create(Injector injector, TabPane tabPane) {
        CreateJobsPanelActor.create(injector, ofSeconds(1)).whenComplete((res, ex) -> {
            if (ex == null) {
                res.tell(new AttachGuiMessage(null));
                JavaFxUtil.runFxThread(() -> {
                    val tab = new Tab();
                    tab.setText("Create Jobs");
                    res.tell(new ObjectPaneAttachToTabMessage(tab));
                    tabPane.getTabs().add(0, tab);
                    tabPane.getSelectionModel().select(0);
                });
                this.actor = res;
            } else {
                log.error("CreateJobsPanelActor", ex);
            }
        }).toCompletableFuture().get();
    }

    @Override
    public void updateOnFxThread(long id, ObjectPaneController c) {
        actor.tell(new ObjectPaneUpdateMessage(type, id, c));
    }

}
