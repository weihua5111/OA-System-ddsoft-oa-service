package org.flowengine.asset.domain.service;

import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.common.core.exception.ServiceException;

/**
 * 分类规则。20261219-chenweihua：末级建卡与引用校验是硬约束，
 * 否则一张卡挂在有子节点的分类上，后续子树查询会漏数据。
 */
public final class CategoryPolicy {

    private CategoryPolicy() {
    }

    public static void assertLeaf(AssetCategory category) {
        if (!"1".equals(category.getIsLeaf())) {
            throw new ServiceException("[ASSET_008] 分类【" + category.getCategoryName() + "】不是末级，不能建卡");
        }
    }

    public static void assertCanDisable(AssetCategory category, long assetCount) {
        if (assetCount > 0) {
            throw new ServiceException("[ASSET_008] 分类【" + category.getCategoryName()
                    + "】下仍有 " + assetCount + " 项资产，禁止停用");
        }
    }

    public static void assertCanRemove(int childCount, long assetCount) {
        if (childCount > 0) {
            throw new ServiceException("[ASSET_008] 存在子分类，禁止删除");
        }
        if (assetCount > 0) {
            throw new ServiceException("[ASSET_008] 分类下仍有 " + assetCount + " 项资产，禁止删除");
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

    public static int childLevel(int parentLevel) {
        if (parentLevel < 1) {
            throw new ServiceException("[ASSET_001] 父节点层级非法");
        }
        return parentLevel + 1;
    }
}
