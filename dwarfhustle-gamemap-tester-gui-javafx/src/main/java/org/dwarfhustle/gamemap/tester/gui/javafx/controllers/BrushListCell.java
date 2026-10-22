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
package org.dwarfhustle.gamemap.tester.gui.javafx.controllers;

import java.util.Locale;

import org.dwarfhustle.gamemap.tester.gui.javafx.controllers.TextImageListItem.TextImageListItemSeperator;

import com.anrisoftware.resources.images.external.IconSize;
import com.anrisoftware.resources.images.external.Images;
import com.anrisoftware.resources.texts.external.Texts;

/**
 *
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
public class BrushListCell extends AbstractTextImageListCell {

    public static class BrushListItem extends TextImageListItem {

        public BrushListItem(String name) {
            super(name);
        }

    }

    public static class BrushListItemSeperator extends TextImageListItemSeperator {
        public BrushListItemSeperator(String name) {
            super(name);
        }
    }

    public BrushListCell(Locale locale, Texts texts, Images images, IconSize iconSize) {
        super("brush_list_item", locale, texts, images, iconSize);
    }

    @Override
    protected void updateItem(TextImageListItem item, boolean empty) {
        super.updateItem(item, empty);
    }

}
