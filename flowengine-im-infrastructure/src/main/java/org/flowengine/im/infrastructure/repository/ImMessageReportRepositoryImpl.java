package org.flowengine.im.infrastructure.repository;

import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.entity.ImMessageReport;
import org.flowengine.im.domain.repository.ImMessageReportRepository;
import org.flowengine.im.infrastructure.mapper.ImMessageReportMapper;
import org.springframework.stereotype.Repository;

import java.util.UUID;

/**
 * IM 消息举报Repository实现。
 * 20261206-chenweihua
 */
@Repository
@RequiredArgsConstructor
public class ImMessageReportRepositoryImpl implements ImMessageReportRepository {

    private final ImMessageReportMapper mapper;

    @Override
    public boolean save(ImMessageReport report) {
        // 主键在这里生成；返回 0 表示 (msg_id, reporter_id) 唯一约束命中，即重复举报
        return mapper.insertIgnore(
                UUID.randomUUID().toString().replace("-", ""),
                report.getMsgId(),
                report.getSessionId(),
                report.getReporterId(),
                report.getTargetUserId(),
                report.getReason(),
                report.getDescription(),
                report.getStatus(),
                report.getTenantId()) > 0;
    }
}
