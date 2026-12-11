package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.repository.SignalLogRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.SignalLogMapper;
import org.springframework.stereotype.Component;

/**
 * 信号日志清理仓储适配器（AD-002 第八批，ModelApplicationService 注入端口化）。
 *
 * <p>薄委托：自定义 SQL 原样转交 {@link SignalLogMapper}，不判空、不吞异常、不改返回值语义。
 */
@Component
@RequiredArgsConstructor
public class SignalLogRepositoryAdapter implements SignalLogRepository {

    private final SignalLogMapper signalLogMapper;

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int deleteByProcDefKey(String procKey) {
        return signalLogMapper.deleteByProcDefKey(procKey);
    }
}