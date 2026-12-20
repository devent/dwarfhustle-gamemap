/*
 * dwarfhustle-gamemap-model - Game map.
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
package com.anrisoftware.dwarfhustle.gamemap.model.resources;

import com.anrisoftware.dwarfhustle.model.api.objects.GameObject;

import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.ToString;

/**
 * Game asset cached object.
 *
 * @author Erwin Müller, {@code <erwin@muellerpublic.de>}
 */
@NoArgsConstructor
@ToString(callSuper = true)
@EqualsAndHashCode(callSuper = true)
@Data
public abstract class AssetCacheObject extends GameObject {

    /**
     * Placeholder if no asset was found.
     */
    public static class PlaceholderAssetCacheObject extends AssetCacheObject {

        /**
         * Reserved object type for the placeholder sentinel.
         */
        public static final int OBJECT_TYPE = "dwarfhustle_PlaceholderAssetCacheObject".hashCode();

        /**
         * The canonical placeholder instance.
         */
        public static final AssetCacheObject INSTANCE = new PlaceholderAssetCacheObject();

        @Override
        public int getObjectType() {
            return OBJECT_TYPE;
        }

    }

    public AssetCacheObject(byte[] idbuf) {
        super(idbuf);
    }

    public AssetCacheObject(long id) {
        super(id);
    }
}
