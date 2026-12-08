package org.flowengine.oaproject.task.infrastructure.repository;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.repository.CollabDataScopePort;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabDataScopeMapper;
import org.springframework.stereotype.Repository;

/**
 * CollabDataScopeMapper 持久化适配器，向应用层只暴露 domain 端口。
 */
@Repository
@RequiredArgsConstructor
public class CollabDataScopePortImpl implements CollabDataScopePort {

    private final CollabDataScopeMapper mapper;

    @Override
    public List<Long> selectDeptAndChildIds(Long deptId) {
        return mapper.selectDeptAndChildIds(deptId);
    }

    @Override
    public List<Long> selectRoleCustomDeptIds(Long roleId) {
        return mapper.selectRoleCustomDeptIds(roleId);
    }
}
