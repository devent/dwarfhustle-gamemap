package org.dwarfhustle.gamemap.tester.gui.javafx.controllers;

import static java.lang.String.format;

import java.util.Locale;
import java.util.MissingResourceException;

import org.dwarfhustle.gamemap.tester.gui.javafx.controllers.TextImageListItem.TextImageListItemSeperator;

import com.anrisoftware.dwarfhustle.gui.javafx.utils.JavaFxUtil;
import com.anrisoftware.resources.images.external.IconSize;
import com.anrisoftware.resources.images.external.Images;
import com.anrisoftware.resources.texts.external.Texts;

import javafx.scene.control.ListCell;
import lombok.RequiredArgsConstructor;
import lombok.val;

/**
 *
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@RequiredArgsConstructor
public class AbstractTextImageListCell extends ListCell<TextImageListItem> {

    private final String prefix;
    private final Locale locale;
    private final Texts texts;
    private final Images images;
    private final IconSize iconSize;

    @Override
    protected void updateItem(TextImageListItem item, boolean empty) {
        super.updateItem(item, empty);
        if (item != null) {
            if (item instanceof TextImageListItemSeperator) {
                getStyleClass().add("materialListSeperator");
            } else {
                getStyleClass().remove("materialListSeperator");
            }
            try {
                updateImage(item);
            } catch (MissingResourceException e) {
                setGraphic(null);
            }
            try {
                updateText(item);
            } catch (MissingResourceException e) {
                setText(item.name);
            }
        } else {
            setGraphic(null);
            setText(null);
        }
    }

    private void updateImage(TextImageListItem item) {
        val res = images.getResource(format("%s_%s", prefix, item.name), locale, iconSize);
        setGraphic(JavaFxUtil.toGraphicFromResource(res));
    }

    private void updateText(TextImageListItem item) {
        setText(texts.getResource(format("%s_%s", prefix, item.name), locale).getText());
    }
}
