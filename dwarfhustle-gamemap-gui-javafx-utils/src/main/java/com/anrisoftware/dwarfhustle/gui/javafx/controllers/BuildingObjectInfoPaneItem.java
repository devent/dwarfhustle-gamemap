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
package com.anrisoftware.dwarfhustle.gui.javafx.controllers;

import static com.anrisoftware.dwarfhustle.model.api.objects.StringObject.getStringObject;

import com.anrisoftware.dwarfhustle.model.api.buildings.Building;
import com.anrisoftware.dwarfhustle.model.api.buildings.KnowledgeBuilding;
import com.anrisoftware.dwarfhustle.model.api.objects.KnowledgeGetter;
import com.anrisoftware.dwarfhustle.model.api.objects.ObjectsGetter;
import com.google.auto.service.AutoService;

import lombok.NoArgsConstructor;
import lombok.ToString;
import lombok.val;

/**
 * @see Building
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@ToString
@NoArgsConstructor
@AutoService(GameMapObjectInfoPaneItem.class)
public class BuildingObjectInfoPaneItem extends AbstractGameMapObjectInfoPaneItem {

    public BuildingObjectInfoPaneItem(int type, long id, ObjectsGetter og, ObjectsGetter sg, KnowledgeGetter kg,
            boolean selected) {
        super(type, id, og, sg, kg, selected);
    }

    @Override
    public void update(MapBlockItemWidgetController controller) {
        super.update(controller);
        final val klo = kg.get(KnowledgeBuilding.TYPE.hashCode()).orElseThrow();
        final var go = (Building) og.get(type, id).orElseThrow();
        final var ko = klo.objects.detect(it -> it.getKid() == go.getKid());
        controller.objectInfoTitle.setText(getStringObject(sg, go.getName()).orElseThrow().getS());
    }

    @Override
    public AbstractGameMapObjectInfoPaneItem create(int type, long id, ObjectsGetter og, ObjectsGetter sg,
            KnowledgeGetter kg, boolean selected) {
        return new BuildingObjectInfoPaneItem(type, id, og, sg, kg, selected);
    }

    @Override
    public int getType() {
        return KnowledgeBuilding.TYPE.hashCode();
    }
}
