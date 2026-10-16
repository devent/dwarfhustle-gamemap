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

import static com.anrisoftware.dwarfhustle.gui.javafx.utils.JavaFxUtil.getImageView;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import org.controlsfx.control.textfield.CustomTextField;
import org.dwarfhustle.gamemap.tester.gui.javafx.controllers.BrushListCell.BrushListItem;
import org.dwarfhustle.gamemap.tester.gui.javafx.controllers.MaterialListCell.MaterialListItem;
import org.dwarfhustle.gamemap.tester.gui.javafx.controllers.MaterialListCell.MaterialListItemSeperator;
import org.dwarfhustle.gamemap.tester.gui.javafx.model.ObservableTesterGameSettings;
import org.eclipse.collections.impl.factory.Lists;

import com.anrisoftware.dwarfhustle.gui.javafx.controllers.GlobalKeys;
import com.anrisoftware.dwarfhustle.gui.javafx.states.KeyMapping;
import com.anrisoftware.resources.images.external.IconSize;
import com.anrisoftware.resources.images.external.Images;
import com.anrisoftware.resources.texts.external.Texts;
import com.google.inject.Injector;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.fxml.FXML;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.ListView;
import javafx.scene.layout.Pane;
import lombok.extern.slf4j.Slf4j;

/**
 * Controller for {@code tester_materials_buttons.fxml}
 * <p>
 * {@code ^\s*<(\w+) fx:id="(\w+)".*$}
 * <p>
 * {@code @FXML public $1 $2;}
 *
 * @author Erwin Müller
 */
@Slf4j
public class MaterialsButtonsController {

    @FXML
    public Pane materialsBox;

    @FXML
    public ListView<TextImageListItem> materialList;

    private ObservableList<TextImageListItem> materialListItems;

    public FilteredList<TextImageListItem> filterMaterialListItems;

    @FXML
    public CustomTextField materialSearchText;

    @FXML
    public ListView<TextImageListItem> brushList;

    public ObservableList<TextImageListItem> brushListItems;

    public void setup(Injector injector, ObservableTesterGameSettings tgs) {
        log.debug("setup()");
        List<TextImageListItem> materialListItems = Lists.mutable.empty();
        this.materialListItems = FXCollections.observableList(materialListItems);
        this.filterMaterialListItems = new FilteredList<>(this.materialListItems, data -> true);
        materialSearchText.textProperty().addListener(((o, ov, nv) -> {
            this.filterMaterialListItems.setPredicate(data -> {
                if (nv == null || nv.isEmpty()) {
                    return true;
                }
                String search = nv.toLowerCase();
                String name = data.name.toLowerCase();
                return name.contains(search);
            });
        }));
        List<TextImageListItem> brushListItems = Lists.mutable.empty();
        this.brushListItems = FXCollections.observableList(brushListItems);
        setupMaterialList();
        setupBrushList();
        materialList.getSelectionModel().select(tgs.materialListCellSelectedIndex.get());
        materialList.getSelectionModel().selectedIndexProperty().addListener((o, ov, nv) -> {
            tgs.materialListCellSelectedIndex.set(nv.intValue());
        });
        brushList.getSelectionModel().select(tgs.brushListCellSelectedIndex.get());
        brushList.getSelectionModel().selectedIndexProperty().addListener((o, ov, nv) -> {
            tgs.brushListCellSelectedIndex.set(nv.intValue());
        });
    }

    private void setupBrushList() {
        brushList.setItems(this.brushListItems);
        brushListItems.add(new BrushListItem("SINGLE_BRUSH_MAPPING"));
        brushListItems.add(new BrushListItem("CROSS_BRUSH_MAPPING"));
        brushListItems.add(new BrushListItem("SMALL_SQUARE_BRUSH_MAPPING"));
        brushListItems.add(new BrushListItem("SMALL_ROUND_BRUSH_MAPPING"));
        brushListItems.add(new BrushListItem("BIG_ROUND_BRUSH_MAPPING"));
        brushListItems.add(new BrushListItem("BIG_SQUARE_BRUSH_MAPPING"));
    }

    private void setupMaterialList() {
        materialList.setItems(this.filterMaterialListItems);
        materialListItems.add(new MaterialListItemSeperator("CLAY_SEPERATOR"));
        materialListItems.add(new MaterialListItem("CLAY_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("CLAY_LOAM_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SANDY_CLAY_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SILTY_CLAY_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("FIRE_CLAY_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("GAS_SEPERATOR"));
        materialListItems.add(new MaterialListItem("VACUUM_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("O2_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("POLLUTED_O2_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("CO2_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SO2_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("IGNEOUS_EXTRUSIVE_SEPERATOR"));
        materialListItems.add(new MaterialListItem("ANDESITE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("BASALT_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("DACITE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("OBSIDIAN_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("RHYOLITE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("IGNEOUS_INTRUSIVE_SEPERATOR"));
        materialListItems.add(new MaterialListItem("DIORITE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("GABBRO_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("GRANITE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("METAMORPHIC_SEPERATOR"));
        materialListItems.add(new MaterialListItem("SLATE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SCHIST_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("QUARTZITE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("PHYLLITE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("MARBLE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("GNEISS_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("SAND_SEPERATOR"));
        materialListItems.add(new MaterialListItem("YELLOW_SAND_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("WHITE_SAND_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("RED_SAND_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("BLACK_SAND_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SAND_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("SEABEDS_SEPERATOR"));
        materialListItems.add(new MaterialListItem("CALCAREOUS_OOZE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SILICEOUS_OOZE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("PELAGIC_CLAY_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("SEDIMENTARY_SEPERATOR"));
        materialListItems.add(new MaterialListItem("SILTSTONE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SHALE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SANDSTONE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("ROCK_SALT_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("MUDSTONE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("LIMESTONE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("DOLOMITE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("CONGLOMERATE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("CLAYSTONE_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("CHERT_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("CHALK_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("LIQUIDS_SEPERATOR"));
        materialListItems.add(new MaterialListItem("MAGMA_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("WATER_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItemSeperator("TOPSOILS_SEPERATOR"));
        materialListItems.add(new MaterialListItem("SILT_LOAM_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SILTY_CLAY_LOAM_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SILT_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SANDY_LOAM_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("SANDY_CLAY_LOAM_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("PEAT_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("LOAMY_SAND_MATERIAL_MAPPING"));
        materialListItems.add(new MaterialListItem("LOAM_MATERIAL_MAPPING"));
    }

    public void updateLocale(Locale locale, Texts texts, Images images, IconSize iconSize) {
        materialList.setCellFactory(list -> new MaterialListCell(locale, texts, images, iconSize));
        brushList.setCellFactory(list -> new BrushListCell(locale, texts, images, iconSize));
    }

    private void setButtonImage(ButtonBase b, String name, Locale locale, Images images, IconSize iconSize) {
        b.setGraphic(getImageView(images, name, locale, iconSize));
        b.setText(null);
    }

    public void setOnMouseEnteredGui(Consumer<Boolean> consumer) {
        materialsBox.setOnMouseEntered(e -> consumer.accept(true));
        materialsBox.setOnMouseExited(e -> consumer.accept(false));
    }

    public void initListeners(GlobalKeys globalKeys, Map<String, KeyMapping> keyMappings) {
        // TODO Auto-generated method stub

    }

}
