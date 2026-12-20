package org.flowengine.asset.domain.service;

import org.flowengine.common.core.exception.ServiceException;

/**
 * BOM 版本规则。为什么业务版本号与乐观锁分开：revision_no 是给用户看的版次，
 * revision 只负责并发控制；发布时旧版转 OBSOLETE 而不是删除，保证历史可追溯。
 */
public final class BomPolicy {

    public static final String DRAFT = "DRAFT";
    public static final String PUBLISHED = "PUBLISHED";
    public static final String OBSOLETE = "OBSOLETE";

    private BomPolicy() {
    }

    public static void assertEditable(String status) {
        if (!DRAFT.equals(status)) {
            throw new ServiceException("[ASSET_007] 只有草稿 BOM 可编辑或删除：" + status);
        }
    }

    public static void assertPublishable(String status) {
        if (!DRAFT.equals(status)) {
            throw new ServiceException("[ASSET_007] 只有草稿 BOM 可发布：" + status);
        }
    }

    public static int nextRevisionNo(Integer current) {
        if (current == null || current < 1) {
            throw new ServiceException("[ASSET_007] BOM 版本号非法");
        }
        return current + 1;
    }
}
