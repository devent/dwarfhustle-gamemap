/*
 * dwarfhustle-gamemap-jme - Game map.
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
package com.anrisoftware.dwarfhustle.gamemap.jme.testapp;

import com.jme3.math.ColorRGBA;

/**
 * Properties attached to a logical 64x64 indexed block (0..4095). Created
 * lazily and deterministic by number.
 */
public class BlockProperty {
    public final int number;
    public final int terrainType; // red channel mapping
    public final ColorRGBA color;
    public boolean marked;
    public String label;

    public BlockProperty(int number, int terrainType) {
        this.number = number;
        this.terrainType = terrainType;
        this.color = Block.fromTerrainType(terrainType).getColor();
        this.marked = false;
        this.label = "B#" + number + ":" + terrainType;
    }

    public Block getBlock() {
        return Block.fromTerrainType(terrainType);
    }
}
