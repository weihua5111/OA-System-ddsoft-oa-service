package org.flowengine.dataquery.infrastructure.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.dataquery.domain.common.PageResult;
import org.flowengine.dataquery.domain.entity.DataQueryLog;
import org.flowengine.dataquery.domain.ports.DataQueryLogRepository;
import org.flowengine.dataquery.infrastructure.mapper.DataQueryLogMapper;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryLogPO;
import org.flowengine.dataquery.infrastructure.persistence.support.JsonCodec;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;

/**
 * 查询日志仓储实现。
 */
@RequiredArgsConstructor
@Repository
public class DataQueryLogRepositoryImpl implements DataQueryLogRepository {

    private final DataQueryLogMapper mapper;

    private static final String NOT_DELETED = "0";

    @Override
    public void insert(DataQueryLog log) {
        DataQueryLogPO po = new DataQueryLogPO()
                .setQueryId(log.getQueryId())
                .setSubjectType(log.getSubjectType())
                .setSubjectKey(log.getSubjectKey())
                .setConditions(JsonCodec.writeConditions(log.getConditions()))
                .setResultCount(log.getResultCount() == null ? 0 : log.getResultCount())
                .setDeducted(log.getDeducted() == null ? "0" : log.getDeducted())
                .setOutcome(log.getOutcome())
                .setElapsedMs(log.getElapsedMs())
                .setIp(log.getIp())
                .setCreateTime(log.getCreateTime() == null ? LocalDateTime.now() : log.getCreateTime())
                .setDelFlag(NOT_DELETED);
        mapper.insert(po);
        log.setId(po.getId());
    }

    @Override
    public PageResult<DataQueryLog> selectPage(Long queryId, int pageNum, int pageSize) {
        LambdaQueryWrapper<DataQueryLogPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(DataQueryLogPO::getQueryId, queryId)
                .eq(DataQueryLogPO::getDelFlag, NOT_DELETED)
                .orderByDesc(DataQueryLogPO::getCreateTime)
                .orderByDesc(DataQueryLogPO::getId);
        Page<DataQueryLogPO> poPage = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(poPage.getRecords().stream().map(this::toDomain).toList(),
                poPage.getTotal(), pageNum, pageSize);
    }

    private DataQueryLog toDomain(DataQueryLogPO po) {
        return new DataQueryLog()
                .setId(po.getId())
                .setQueryId(po.getQueryId())
                .setSubjectType(po.getSubjectType())
                .setSubjectKey(po.getSubjectKey())
                .setConditions(JsonCodec.readConditions(po.getConditions()))
                .setResultCount(po.getResultCount())
                .setDeducted(po.getDeducted())
                .setOutcome(po.getOutcome())
                .setElapsedMs(po.getElapsedMs())
                .setIp(po.getIp())
                .setCreateTime(po.getCreateTime());
    }
}
