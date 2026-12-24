package org.flowengine.notice.domain.repository.sys.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.notice.domain.repository.sys.SysUserQueryRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 员工账号只读查询实现：直接查 sys_user（租户 + 未逻辑删除）。
 */
@Repository
@RequiredArgsConstructor
public class SysUserQueryRepositoryImpl implements SysUserQueryRepository {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public boolean existsActiveUser(String tenantId, Long userId) {
        if (tenantId == null || tenantId.isBlank() || userId == null) {
            return false;
        }
        Long count = jdbcTemplate.queryForObject(
                "SELECT count(*) FROM sys_user WHERE user_id = ? AND del_flag = '0' AND tenant_id = ?",
                Long.class, userId, tenantId);
        return count != null && count > 0;
    }
}
