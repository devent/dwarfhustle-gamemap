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

public enum Block {
    AIR(1, false, new ColorRGBA(0f, 0f, 0f, 0f)),

    WATER(2, true, new ColorRGBA(0.05f, 0.35f, 0.9f, 1f)),

    GRASS(3, true, new ColorRGBA(0.15f, 0.8f, 0.15f, 1f)),

    DIRT(4, true, new ColorRGBA(0.5f, 0.35f, 0.2f, 1f)),

    STONE(5, true, new ColorRGBA(0.6f, 0.6f, 0.6f, 1f));

    private final int terrainTypeId;
    private final boolean solid;
    private final ColorRGBA color;

    Block(int terrainTypeId, boolean solid, ColorRGBA color) {
        this.terrainTypeId = terrainTypeId;
        this.solid = solid;
        this.color = color;
    }

    public int getTerrainTypeId() {
        return terrainTypeId;
    }

    public boolean isSolid() {
        return solid;
    }

    public ColorRGBA getColor() {
        return color;
    }

    public static Block fromTerrainType(int terrainTypeId) {
        switch (terrainTypeId) {
        case 1:
            return AIR;
        case 2:
            return WATER;
        case 3:
            return GRASS;
        case 4:
            return DIRT;
        case 5:
            return STONE;
        default:
            return AIR;
        }
    }
}
