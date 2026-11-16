package org.flowengine.dataquery.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.dataquery.domain.ports.DataQueryUsageRepository;
import org.flowengine.dataquery.infrastructure.mapper.DataQueryUsageMapper;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryUsagePO;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 次数计数仓储实现。
 * 20261116-chenweihua：ensureRow 采用「查 → 插 → 撞唯一索引就重查」，
 * 而不是 PG 的 ON CONFLICT —— ON CONFLICT 子句会被全局租户拦截器的 SQL 重写影响，
 * 这里用最朴素、行为可预期的写法。
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class DataQueryUsageRepositoryImpl implements DataQueryUsageRepository {

    private final DataQueryUsageMapper mapper;

    @Override
    public void ensureRow(Long queryId, String subjectType, String subjectKey) {
        if (selectPO(queryId, subjectType, subjectKey) != null) {
            return;
        }
        DataQueryUsagePO po = new DataQueryUsagePO()
                .setQueryId(queryId)
                .setSubjectType(subjectType)
                .setSubjectKey(subjectKey)
                .setUsedCount(0)
                .setCreateTime(LocalDateTime.now())
                .setUpdateTime(LocalDateTime.now());
        try {
            mapper.insert(po);
        } catch (DuplicateKeyException e) {
            // 并发下另一个请求先插入了同一主体的计数行，属正常竞争，忽略即可
            log.debug("计数行已存在，跳过插入：queryId={}, subject={}/{}", queryId, subjectType, subjectKey);
        }
    }

    @Override
    public boolean tryIncrease(Long queryId, String subjectType, String subjectKey, int limit) {
        if (limit <= 0) {
            // 不限次数：不计数也放行（保持「已用次数」为空语义，前端显示不限制）
            return true;
        }
        return mapper.increaseWithinLimit(queryId, subjectType, subjectKey, limit) > 0;
    }

    @Override
    public int getUsedCount(Long queryId, String subjectType, String subjectKey) {
        DataQueryUsagePO po = selectPO(queryId, subjectType, subjectKey);
        return po == null || po.getUsedCount() == null ? 0 : po.getUsedCount();
    }

    @Override
    public int deleteByQueryId(Long queryId) {
        LambdaQueryWrapper<DataQueryUsagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryUsagePO::getQueryId, queryId);
        return mapper.delete(wrapper);
    }

    private DataQueryUsagePO selectPO(Long queryId, String subjectType, String subjectKey) {
        LambdaQueryWrapper<DataQueryUsagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryUsagePO::getQueryId, queryId)
                .eq(DataQueryUsagePO::getSubjectType, subjectType)
                .eq(DataQueryUsagePO::getSubjectKey, subjectKey)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }
}
