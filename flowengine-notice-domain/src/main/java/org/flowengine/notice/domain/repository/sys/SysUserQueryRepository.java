package org.flowengine.notice.domain.repository.sys;

/**
 * 员工账号只读查询端口（notice 域向 AI 能力发送站内通知前校验接收人）。
 */
public interface SysUserQueryRepository {

    /** 指定租户内是否存在未逻辑删除的员工账号。 */
    boolean existsActiveUser(String tenantId, Long userId);
}
