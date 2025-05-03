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
public class MaterialListCell extends AbstractTextImageListCell {

    public static class MaterialListItem extends TextImageListItem {

        public MaterialListItem(String name) {
            super(name);
        }

    }

    public static class MaterialListItemSeperator extends TextImageListItemSeperator {
        public MaterialListItemSeperator(String name) {
            super(name);
        }
    }

    public MaterialListCell(Locale locale, Texts texts, Images images, IconSize iconSize) {
        super("material_list_item", locale, texts, images, iconSize);
    }

    @Override
    protected void updateItem(TextImageListItem item, boolean empty) {
        super.updateItem(item, empty);
    }

}
