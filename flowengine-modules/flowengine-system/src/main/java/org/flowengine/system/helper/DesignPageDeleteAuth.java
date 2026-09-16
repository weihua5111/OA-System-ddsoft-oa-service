package org.flowengine.system.helper;

import org.flowengine.system.domain.SysDesignPage;

/**
 * 设计页删除权限（创建人 / 以后角色）
 *
 * <p>2026-09-16 chenweihua：当前规则——仅新建人本人可删除；其他人暂不可删。
 * 以后若按角色/权限码放行（如 {@code design:page:delete}），在本类扩展 {@link #canDelete}，
 * 并与前端 {@code designPageAuth.ts} 保持一致，勿只改一端。</p>
 *
 * @author chenweihua
 */
public final class DesignPageDeleteAuth {

    private DesignPageDeleteAuth() {
    }

    /** 页面创建人：优先 createBy，旧数据兜底 userId */
    public static Long resolveCreatorId(SysDesignPage page) {
        if (page == null) {
            return null;
        }
        return page.getCreateBy() != null ? page.getCreateBy() : page.getUserId();
    }

    /**
     * 当前操作者是否可删除该页。
     * <ul>
     *   <li>无创建人字段的旧页：暂允许删（避免历史数据全员删不掉）</li>
     *   <li>有创建人：必须本人</li>
     * </ul>
     */
    public static boolean canDelete(SysDesignPage page, Long operatorUserId) {
        if (page == null || operatorUserId == null) {
            return false;
        }
        Long creator = resolveCreatorId(page);
        if (creator == null) {
            return true;
        }
        return operatorUserId.equals(creator);
    }
}
