package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.user.SysUser;

/**
 * 系统用户仓储接口（DDD 端口 / 防腐层）
 * <p>
 * workflow 域通过此端口查询 sys_user 表，避免 application 层直接依赖
 * infrastructure 的 SysUserMapper/SysUserPO。
 *
 * @author Devin
 * @date 2026-09-04
 */
public interface SysUserRepository {

    /**
     * 根据用户 ID 查询用户信息
     *
     * @param userId 用户 ID
     * @return 用户领域模型；不存在返回 null
     */
    SysUser findByUserId(Long userId);
}
