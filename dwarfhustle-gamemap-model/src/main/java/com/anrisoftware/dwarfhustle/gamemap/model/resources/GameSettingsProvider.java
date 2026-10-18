/*
 * dwarfhustle-gamemap-model - Game map.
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
package com.anrisoftware.dwarfhustle.gamemap.model.resources;

import com.anrisoftware.dwarfhustle.gamemap.model.resources.ObservableGameSettings.GameSettings;

import lombok.extern.slf4j.Slf4j;

/**
 * Provides the {@link GameSettings} and saves/loads the properties from/to
 * file.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class GameSettingsProvider extends AbstractFileLoadProvider<GameSettings, ObservableGameSettings> {

    private final static String GAME_SETTINGS_FILE = GameSettingsProvider.class.getPackageName()
            + ".game_settings_file";

    private static final String DEFAULT_GAME_SETTINGS_FILE = System.getProperty("user.home")
            + "/.dwarfhustle-gamemap-settings.yaml";

    public GameSettingsProvider() {
        super(GAME_SETTINGS_FILE, DEFAULT_GAME_SETTINGS_FILE, new GameSettings(), ObservableGameSettings::new);
    }

    public GameSettingsProvider(GameSettings gs) {
        super(GAME_SETTINGS_FILE, DEFAULT_GAME_SETTINGS_FILE, gs, ObservableGameSettings::new);
    }

}
