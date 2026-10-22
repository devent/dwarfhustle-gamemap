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

import java.io.File;
import java.io.IOException;
import java.util.function.Function;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.inject.Inject;
import jakarta.inject.Provider;
import lombok.extern.slf4j.Slf4j;

/**
 * Provides the settings and saves/loads the settings from/to file.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Slf4j
public class AbstractFileLoadProvider<T, L extends ObservableSettings<T>> implements Provider<L> {

    private final T gs;

    private final L ogs;

    private final File file;

    @Inject
    private ObjectMapper mapper;

    public AbstractFileLoadProvider(String settingsFileProperty, String defaultSettingsFile, T settings,
            Function<T, L> observableSettings) {
        this.gs = settings;
        this.ogs = observableSettings.apply(settings);
        this.file = getFile(settingsFileProperty, defaultSettingsFile);
    }

    private static File getFile(String settingsFileProperty, String defaultSettingsFile) {
        var argsFile = System.getProperty(settingsFileProperty);
        if (argsFile != null) {
            return new File(argsFile);
        }
        return new File(defaultSettingsFile);
    }

    public void setMapper(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @Override
    public L get() {
        return ogs;
    }

    public void save() throws IOException {
        save(file);
    }

    public void save(File file) throws IOException {
        log.trace("Save settings to {}", file);
        mapper.writeValue(file, gs);
    }

    public String saveAsString() throws IOException {
        return mapper.writeValueAsString(gs);
    }

    public void load() throws IOException {
        load(file);
    }

    @SuppressWarnings("unchecked")
    public void load(File file) throws IOException {
        if (file.exists()) {
            log.trace("Load settings from {}", file);
            var p = mapper.readValue(file, gs.getClass());
            ogs.copy((T) p);
        }
    }

    @SuppressWarnings("unchecked")
    public void loadFromString(String s) throws IOException {
        var p = mapper.readValue(s, gs.getClass());
        ogs.copy((T) p);
    }

}
