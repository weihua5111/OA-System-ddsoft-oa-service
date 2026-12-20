package org.flowengine.asset.domain.service;

import org.flowengine.asset.domain.model.entity.AssetLocation;
import org.flowengine.common.core.exception.ServiceException;

/**
 * 位置规则。20261219-chenweihua：有资产的分支禁止停用/删除，
 * 否则盘点时会出现「位置已关闭但资产还在」的历史断层。
 */
public final class LocationPolicy {

    private LocationPolicy() {
    }

    public static void assertLeaf(AssetLocation location) {
        if (!"1".equals(location.getIsLeaf())) {
            throw new ServiceException("[ASSET_008] 位置【" + location.getLocationName() + "】不是末级，不能挂资产");
        }
    }

    public static String assertCanDisable(AssetLocation location, long assetCount) {
        if (assetCount > 0) {
            throw new ServiceException("[ASSET_008] 位置【" + location.getLocationName()
                    + "】下仍有 " + assetCount + " 项资产，禁止停用");
        }
        return "1";
    }

    public static void assertCanRemove(int childCount, long assetCount) {
        if (childCount > 0) {
            throw new ServiceException("[ASSET_008] 存在子位置，禁止删除");
        }
        if (assetCount > 0) {
            throw new ServiceException("[ASSET_008] 位置下仍有 " + assetCount + " 项资产，禁止删除");
        }
    }

    public static String normalizeStatus(String status) {
        if (status == null) {
            return "0";
        }
        if (!"0".equals(status) && !"1".equals(status)) {
            throw new ServiceException("[ASSET_001] 状态只能是 0（正常）或 1（停用）");
        }
        return status;
    }
}
