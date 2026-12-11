package org.flowengine.partner.domain.common;

import org.flowengine.common.core.exception.ServiceException;

/**
 * 乐观锁版本守卫（契约 A.0）。
 *
 * <p>结算与履约应用服务原先各持一份私有 assertVersion，判定与文案逐字同构
 * （入参版本缺失或与当前值不一致均报固定文案），收进此处成为单一真源。
 * 应用服务「update 影响行数为 0」的冲突分支复用同一文案常量 {@link #CONFLICT_MSG}，
 * 保证前置校验与落库冲突两条路径对前端提示一致。
 */
public final class PartnerVersionGuard {

    /** 乐观锁冲突固定文案（契约 A.0，前端原样弹用户，改字等于改对外表现） */
    public static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";

    private PartnerVersionGuard() {
    }

    /** 入参版本缺失或与当前值不一致即判冲突；纯判定，不查库 */
    public static void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }
}