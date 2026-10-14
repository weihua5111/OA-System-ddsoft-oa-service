package org.flowengine.workflow.domain.repository;

import org.flowengine.workflow.domain.model.user.SysUser;

import java.util.List;

/**
 * 系统用户仓储接口（DDD 端口 / 防腐层）
 * <p>
 * workflow 域通过此端口查询 sys_user 表，避免 application 层直接依赖
 * infrastructure 的 SysUserMapper/SysUserPO。
 *
 * @author 陈伟华
 * @date 2026-09-04
 * @update 20261014-A0-2 第 6 批 新增 findByUserIds：供 ProcessInstanceQueryService
 *         批量回填发起人姓名/部门（替代其直连 SysUserMapper.selectByUserIds），避免 N+1
 */
public interface SysUserRepository {

    /**
     * 根据用户 ID 查询用户信息
     *
     * @param userId 用户 ID
     * @return 用户领域模型；不存在返回 null
     */
    SysUser findByUserId(Long userId);

    /**
     * 根据一组用户 ID 批量查询用户信息。
     * <p>
     * 20261014-A0-2 第 6 批：等价替换原 ProcessInstanceQueryService 里的
     * {@code sysUserMapper.selectByUserIds} 直连——自定义 SQL 原样转发，
     * 不过滤、不去重、不排序，重复 key 的合并由调用方决定。
     *
     * @param userIds 用户 ID 列表，允许为 null 或空（此时返回空列表，不下发 SQL）
     * @return 用户领域模型列表；未命中返回空列表
     */
    List<SysUser> findByUserIds(List<String> userIds);
}
