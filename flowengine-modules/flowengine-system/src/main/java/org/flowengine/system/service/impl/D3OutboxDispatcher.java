package org.flowengine.system.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.system.domain.SysEventOutbox;
import org.flowengine.system.mapper.SysEventOutboxMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Outbox 投递器：以 FOR UPDATE SKIP LOCKED 抢占待投递事件，
 * 投递成功后置 PUBLISHED，失败记录 lastError 并退避重试，超限进 DEAD。
 * 投递端多态由 D3OutboxSink 提供，默认仅审计落库，不吞异常。
 */
@Component
@RequiredArgsConstructor
public class D3OutboxDispatcher {

    private static final int MAX_RETRY = 5;

    private final SysEventOutboxMapper mapper;
    private final D3OutboxSink sink;

    public interface D3OutboxSink {
        void deliver(SysEventOutbox event);
    }

    /** 默认 sink：事件已在 outbox 表持久化，审计即完成，避免无消费者时阻塞。 */
    @Component
    public static class NoopD3OutboxSink implements D3OutboxSink {
        @Override
        public void deliver(SysEventOutbox event) {
            // 事件已事务内落库，外部消费者可订阅 sys_event_outbox
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public int dispatchBatch(int limit) {
        int cap = Math.max(1, Math.min(limit, 100));
        List<SysEventOutbox> batch = mapper.selectDueForDispatch(cap, MAX_RETRY);
        int done = 0;
        for (SysEventOutbox e : batch) {
            try {
                sink.deliver(e);
                mapper.markPublished(e.getOutboxId(), LocalDateTime.now());
                done++;
            } catch (RuntimeException ex) {
                mapper.markFailed(e.getOutboxId(), ex.getMessage() == null ? "unknown" : ex.getMessage(), MAX_RETRY);
            }
        }
        return done;
    }
}
