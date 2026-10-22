/*
 * dwarfhustle-gamemap-tester-gui-javafx - Game map.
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
package org.dwarfhustle.gamemap.tester.gui.javafx.model;

import org.dwarfhustle.gamemap.tester.gui.javafx.model.ObservableTesterGameSettings.TesterGameSettings;

import com.anrisoftware.dwarfhustle.gamemap.model.resources.ObservableSettings;

import javafx.beans.property.IntegerProperty;
import javafx.beans.property.adapter.JavaBeanIntegerPropertyBuilder;
import lombok.Data;
import lombok.SneakyThrows;

/**
 * Settings that apply to all games and can be changed in the game settings
 * menu.
 *
 * @author Erwin Müller
 */
public class ObservableTesterGameSettings implements ObservableSettings<TesterGameSettings> {

    /**
     *
     * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
     */
    @Data
    public static class TesterGameSettings {

        public int materialListCellSelectedIndex = 0;

        public int brushListCellSelectedIndex = 0;
    }

    public final IntegerProperty materialListCellSelectedIndex;

    public final IntegerProperty brushListCellSelectedIndex;

    @SneakyThrows
    public ObservableTesterGameSettings(TesterGameSettings p) {
        this.materialListCellSelectedIndex = JavaBeanIntegerPropertyBuilder.create().bean(p)
                .name("materialListCellSelectedIndex").build();
        this.brushListCellSelectedIndex = JavaBeanIntegerPropertyBuilder.create().bean(p)
                .name("brushListCellSelectedIndex").build();
    }

    @Override
    public void copy(TesterGameSettings other) {
        materialListCellSelectedIndex.set(other.materialListCellSelectedIndex);
        brushListCellSelectedIndex.set(other.brushListCellSelectedIndex);
    }
}
