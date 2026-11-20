package org.flowengine.oaproject.task.infrastructure.ct.gateway;

import lombok.RequiredArgsConstructor;
import org.flowengine.oaproject.task.domain.ct.repository.JobLockGateway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * 20261116-chenweihua：PG 事务级咨询锁实现（ct 重构 T0-07）
 *
 * <p>pg_try_advisory_xact_lock 绑定当前事务连接（JdbcTemplate 参与 Spring 事务），
 * 事务结束自动释放——无需手动 unlock，也不会因异常泄漏锁。
 * 调用方必须在 @Transactional 方法内使用。
 */
@Component
@RequiredArgsConstructor
public class JobLockGatewayImpl implements JobLockGateway {

    private final JdbcTemplate jdbcTemplate;

    @Override
    public boolean tryLock(String lockKey) {
        Boolean locked = jdbcTemplate.queryForObject(
                "select pg_try_advisory_xact_lock(hashtext(?))", Boolean.class, lockKey);
        return Boolean.TRUE.equals(locked);
    }
}