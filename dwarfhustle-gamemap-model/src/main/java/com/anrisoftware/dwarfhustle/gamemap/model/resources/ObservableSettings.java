package com.anrisoftware.dwarfhustle.gamemap.model.resources;

/**
 * Observable settings with a copy.
 *
 * @param <T> the settings.
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
public interface ObservableSettings<T> {

    void copy(T other);

}
