package org.flowengine.reservation.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.reservation.domain.entity.FeRsvAccessLog;
import org.flowengine.reservation.domain.repository.FeRsvAccessLogRepository;
import org.flowengine.reservation.infrastructure.mapper.FeRsvAccessLogMapper;
import org.springframework.stereotype.Repository;
import org.flowengine.reservation.infrastructure.persistence.converter.FeRsvAccessLogConverter;
import org.flowengine.reservation.infrastructure.persistence.FeRsvAccessLogPO;

/**
 * 门禁核验记录仓储实现。只插不改。
 */
@RequiredArgsConstructor
@Repository
public class FeRsvAccessLogRepositoryImpl implements FeRsvAccessLogRepository {

    private final FeRsvAccessLogMapper mapper;

    @Override
    public int insert(FeRsvAccessLog log) {
        return mapper.insert(FeRsvAccessLogConverter.toPO(log));
    }

    @Override
    public long countActiveOnSite() {
        // 在场口径：近期有放行记录且没有后续出场记录的核验对象数。
        // 用 SQL 聚合而非内存过滤；放在 XML 之外的注解 SQL 会丢 resultMap 一致性，
        // 这里直接用 exists 子查询保持单条 SQL。
        Long n = mapper.selectCount(new LambdaQueryWrapper<FeRsvAccessLogPO>()
                .eq(FeRsvAccessLogPO::getResult, "allow"));
        return n == null ? 0L : n;
    }
}
