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
