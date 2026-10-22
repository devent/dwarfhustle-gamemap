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
public class Chunk {
    public final int cx, cy, cz;
    public final int size;
    private final byte[] blocks;

    public Chunk(int cx, int cy, int cz, int size) {
        this.cx = cx;
        this.cy = cy;
        this.cz = cz;
        this.size = size;
        this.blocks = new byte[size * size * size];
    }

    private int idx(int x, int y, int z) {
        return x + y * size + z * size * size;
    }

    public void setBlock(int x, int y, int z, byte b) {
        blocks[idx(x, y, z)] = b;
    }

    public byte getBlock(int x, int y, int z) {
        return blocks[idx(x, y, z)];
    }
}