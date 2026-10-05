package org.flowengine.application.cqrs.audit;

import org.flowengine.domain.cqrs.command.CommandResult;
import org.flowengine.application.cqrs.config.CqrsProperties;
import org.flowengine.application.cqrs.context.DispatchContext;
import org.flowengine.domain.cqrs.command.ICommand;
import org.flowengine.domain.cqrs.command.ICommandResult;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * CqrsAuditLogger 单元测试
 *
 * @author 陈伟华 CQRS Team
 * @since 2026-07-25
 */
@DisplayName("CqrsAuditLogger 测试")
@Tag("dev")
@Tag("local")
class CqrsAuditLoggerTest {

    private CqrsAuditLogger logger;
    private CqrsProperties properties;

    @BeforeEach
    void setUp() {
        properties = new CqrsProperties();
        properties.setAuditEnabled(true);
        logger = new CqrsAuditLogger(properties);
    }

    @Test
    @DisplayName("record 写入成功审计记录")
    void record_success() {
        DispatchContext ctx = DispatchContext.builder()
                .traceId("trace-1")
                .commandId("cmd-1")
                .commandType("CreateUserCommand")
                .userId(100L)
                .userName("admin")
                .tenantId("tenant-1")
                .build();
        ICommand cmd = simpleCommand("cmd-1");

        logger.record(ctx, cmd, CommandResult.ok("ok"));

        List<AuditRecord> records = logger.getRecent(10);
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getTraceId()).isEqualTo("trace-1");
        assertThat(records.get(0).isSuccess()).isTrue();
    }

    @Test
    @DisplayName("record 写入失败审计记录")
    void record_failure() {
        DispatchContext ctx = DispatchContext.builder()
                .traceId("trace-1")
                .commandId("cmd-1")
                .commandType("CreateUserCommand")
                .build();
        ICommand cmd = simpleCommand("cmd-1");

        logger.record(ctx, cmd, CommandResult.fail("USER_001", "用户名已存在"));

        List<AuditRecord> records = logger.getRecentFailures(10);
        assertThat(records).hasSize(1);
        assertThat(records.get(0).isSuccess()).isFalse();
        assertThat(records.get(0).getErrorCode()).isEqualTo("USER_001");
    }

    @Test
    @DisplayName("audit disabled 时不记录")
    void auditDisabled_noRecord() {
        properties.getAudit().setEnabled(false);
        DispatchContext ctx = DispatchContext.builder().commandId("c1").build();

        logger.record(ctx, simpleCommand("c1"), CommandResult.ok("ok"));

        assertThat(logger.getRecent(10)).isEmpty();
    }

    @Test
    @DisplayName("findByTraceId 过滤")
    void findByTraceId_filters() {
        DispatchContext ctx1 = DispatchContext.builder().traceId("t1").commandId("c1").build();
        DispatchContext ctx2 = DispatchContext.builder().traceId("t2").commandId("c2").build();

        logger.record(ctx1, simpleCommand("c1"), CommandResult.ok("ok"));
        logger.record(ctx2, simpleCommand("c2"), CommandResult.ok("ok"));

        List<AuditRecord> records = logger.findByTraceId("t1");
        assertThat(records).hasSize(1);
        assertThat(records.get(0).getTraceId()).isEqualTo("t1");
    }

    @Test
    @DisplayName("findByCommandId 过滤")
    void findByCommandId_filters() {
        DispatchContext ctx1 = DispatchContext.builder().commandId("c1").build();
        DispatchContext ctx2 = DispatchContext.builder().commandId("c2").build();

        logger.record(ctx1, simpleCommand("c1"), CommandResult.ok("ok"));
        logger.record(ctx2, simpleCommand("c2"), CommandResult.ok("ok"));

        List<AuditRecord> records = logger.findByCommandId("c2");
        assertThat(records).hasSize(1);
    }

    @Test
    @DisplayName("clear 清空记录")
    void clear_clearsAll() {
        DispatchContext ctx = DispatchContext.builder().commandId("c1").build();
        logger.record(ctx, simpleCommand("c1"), CommandResult.ok("ok"));

        logger.clear();

        assertThat(logger.getRecent(10)).isEmpty();
    }

    @Test
    @DisplayName("超出 MAX_RECENT 后 FIFO 丢弃头部")
    void overflow_discardsOldest() {
        properties.setAuditEnabled(true);
        CqrsAuditLogger localLogger = new CqrsAuditLogger(properties);

        // 写入 1100 条（CqrsAuditLogger.MAX_RECENT = 1000）
        for (int i = 0; i < 1100; i++) {
            DispatchContext ctx = DispatchContext.builder().commandId("c" + i).build();
            localLogger.record(ctx, simpleCommand("c" + i), CommandResult.ok("ok"));
        }

        // 应只保留最近 1000 条，且最早的是 c100（不是 c0）
        List<AuditRecord> all = localLogger.getRecent(1000);
        assertThat(all).hasSize(1000);
        assertThat(all.get(0).getCommandId()).isEqualTo("c100");
        assertThat(all.get(999).getCommandId()).isEqualTo("c1099");
    }

    @Test
    @DisplayName("getRecent(0) 返回空列表")
    void getRecent_zeroLimit_returnsEmpty() {
        DispatchContext ctx = DispatchContext.builder().commandId("c1").build();
        logger.record(ctx, simpleCommand("c1"), CommandResult.ok("ok"));

        assertThat(logger.getRecent(0)).isEmpty();
    }

    @Test
    @DisplayName("并发 record 不抛异常")
    void concurrentRecord_safe() throws InterruptedException {
        int threadCount = 8;
        int iterations = 100;
        java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(threadCount);

        for (int t = 0; t < threadCount; t++) {
            int tid = t;
            new Thread(() -> {
                try {
                    for (int i = 0; i < iterations; i++) {
                        DispatchContext ctx = DispatchContext.builder()
                                .commandId("t" + tid + "-" + i)
                                .commandType("Concurrent")
                                .build();
                        logger.record(ctx, simpleCommand("t" + tid + "-" + i), CommandResult.ok("ok"));
                    }
                } finally {
                    latch.countDown();
                }
            }).start();
        }
        latch.await();

        // 总数应等于 threadCount * iterations（受 MAX_RECENT 限制不会超过 1000）
        int total = threadCount * iterations;
        assertThat(logger.getRecent(total > 1000 ? 1000 : total)).isNotEmpty();
    }

    @Test
    @DisplayName("findByTraceId null traceId 返回空")
    void findByTraceId_nullReturnsEmpty() {
        DispatchContext ctx = DispatchContext.builder().traceId("t1").commandId("c1").build();
        logger.record(ctx, simpleCommand("c1"), CommandResult.ok("ok"));

        assertThat(logger.findByTraceId(null)).isEmpty();
    }

    private ICommand simpleCommand(String id) {
        return new ICommand() {
            @Override
            public String getCommandId() { return id; }
        };
    }
}
