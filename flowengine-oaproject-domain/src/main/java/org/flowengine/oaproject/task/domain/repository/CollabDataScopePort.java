package org.flowengine.oaproject.task.domain.repository;

import java.util.List;

/**
 * CollabDataScopeMapper 仓储端口。
 *
 * <p>方法签名与 Mapper 等价，application 只换依赖类型、不改查询逻辑。
 * 方法集为 application 实际调用到的子集，按需扩展。
 */
public interface CollabDataScopePort {

    List<Long> selectDeptAndChildIds(Long deptId);

    List<Long> selectRoleCustomDeptIds(Long roleId);
}
