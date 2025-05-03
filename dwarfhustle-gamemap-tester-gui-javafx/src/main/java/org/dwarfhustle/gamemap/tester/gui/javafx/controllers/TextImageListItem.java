package org.dwarfhustle.gamemap.tester.gui.javafx.controllers;

import lombok.Data;

/**
 *
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@Data
public class TextImageListItem {

    public static class TextImageListItemSeperator extends TextImageListItem {
        public TextImageListItemSeperator(String name) {
            super(name);
        }
    }

    public final String name;
}
