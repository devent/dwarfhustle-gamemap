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

import com.anrisoftware.dwarfhustle.gamemap.model.resources.AbstractFileLoadProvider;

import lombok.extern.slf4j.Slf4j;

/**
 * Provides the {@link TesterGameSettings} and saves/loads the properties
 * from/to file. The file name is set to
 * {@code .dwarfhustle-tester-gamemap-settings.yaml}
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class TesterGameSettingsProvider
        extends AbstractFileLoadProvider<TesterGameSettings, ObservableTesterGameSettings> {

    private final static String GAME_SETTINGS_FILE_PROPERTY = TesterGameSettingsProvider.class.getPackageName()
            + ".tester_game_settings_file";

    private static final String DEFAULT_GAME_SETTINGS_FILE = System.getProperty("user.home")
            + "/.dwarfhustle-tester-gamemap-settings.yaml";

    public TesterGameSettingsProvider() {
        super(GAME_SETTINGS_FILE_PROPERTY, DEFAULT_GAME_SETTINGS_FILE, new TesterGameSettings(),
                ObservableTesterGameSettings::new);
    }

}
