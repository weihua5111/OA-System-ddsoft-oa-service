package org.flowengine.application.form.service;

import org.flowengine.domain.model.form.repository.FormDesignContentRepository;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.application.form.dto.FormDesignContentSaveDTO;
import org.flowengine.form.application.formdata.FormSchema;
import org.flowengine.form.application.formdata.FormSchemaParser;
import org.flowengine.form.application.formdata.FormTableManagerService;
import org.flowengine.form.application.formdata.FormTableSyncStatusService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.lang.reflect.Field;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 建表钩子的投递时机必须晚于主事务提交。
 *
 * <p>原实现在 {@code @Transactional} 方法体内直接把钩子丢进线程池，
 * 异步任务跑在另一个线程、另一个事务里：主事务回滚后表单内容并未落库，
 * 钩子却已经把物理表建好、并把状态推到 markSuccessWithMeasuredStats ——
 * 库里显示「建表成功」而表单定义不存在。
 *
 * <p>本测试只锁投递时机，不锁建表逻辑本身：
 * 钩子体（PENDING / SYNCING / SUCCESS / FAILED / NOT_REQUIRED 状态机）一字未改。
 *
 * <p>不起 Spring、不连库（ADR-0006 §5）。手工激活
 * {@link TransactionSynchronizationManager} 来模拟事务同步上下文，
 * 比引入 TestTransaction 更轻，且不依赖真实事务管理器。
 *
 * <p>{@code @Tag("local")} 是必须的：根 pom 用 {@code <groups>${test.groups}</groups>}
 * 做标签过滤，无标签的测试任何 profile 下都不跑，绿灯会是假的。
 */
@Tag("local")
class FormDesignSaveContentHookTimingTest {

    private FormDesignRepository repository;
    private FormDesignContentRepository contentRepository;
    private FormSchemaParser formSchemaParser;
    private FormTableManagerService formTableManagerService;
    private FormTableSyncStatusService tableSyncStatusService;
    private FormDesignApplicationService service;

    @BeforeEach
    void setUp() throws Exception {
        repository = mock(FormDesignRepository.class);
        contentRepository = mock(FormDesignContentRepository.class);
        when(contentRepository.countByFormIdAndVersion(anyInt(), anyInt())).thenReturn(0);
        when(repository.findById(any())).thenReturn(Optional.empty());

        formSchemaParser = mock(FormSchemaParser.class);
        FormSchema schema = new FormSchema();
        schema.setFormKey("fd_1");
        schema.setFields(List.of(new FormSchema.FieldSchema()));
        when(formSchemaParser.parseFromFormContentJson(any(), any(), anyString())).thenReturn(schema);

        formTableManagerService = mock(FormTableManagerService.class);
        when(formTableManagerService.ensurePhysicalTable(any())).thenReturn("fe_frm_fd_1_v1");

        tableSyncStatusService = mock(FormTableSyncStatusService.class);
        when(tableSyncStatusService.countBusinessColumns(any())).thenReturn(3);

        service = new FormDesignApplicationService(repository, contentRepository);
        // 三个协作者是 @Autowired(required = false) 的字段注入，单测里反射塞进去
        inject("formSchemaParser", formSchemaParser);
        inject("formTableManagerService", formTableManagerService);
        inject("tableSyncStatusService", tableSyncStatusService);
    }

    @AfterEach
    void tearDown() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.clearSynchronization();
        }
    }

    private void inject(String fieldName, Object value) throws Exception {
        Field f = FormDesignApplicationService.class.getDeclaredField(fieldName);
        f.setAccessible(true);
        f.set(service, value);
    }

    private FormDesignContentSaveDTO dto() {
        FormDesignContentSaveDTO dto = new FormDesignContentSaveDTO();
        dto.setFormId(1);
        dto.setFormVersion(1);
        dto.setFormContent("{\"rule\":[{\"field\":\"f_a\"}]}");
        return dto;
    }

    @Test
    void saveContent_whenSynchronizationActive_shouldDeferHookUntilAfterCommit() {
        TransactionSynchronizationManager.initSynchronization();

        service.saveContent(dto(), "tester");

        // PENDING 是同步写的，必须在事务内就落（前端保存后立即轮询要能看到记录）
        verify(tableSyncStatusService).markPending("fd_1", 1);

        // 钩子只能登记成 afterCommit 回调，不得立刻投递
        List<TransactionSynchronization> registered = TransactionSynchronizationManager.getSynchronizations();
        assertEquals(1, registered.size(), "应恰好登记一个 afterCommit 回调来延后投递建表钩子");

        // SYNCING 只在钩子体内写：此处必须还没发生，否则说明事务没提交就开始建表
        verify(tableSyncStatusService, never()).markSyncing(any(), any(), any());
        verify(formTableManagerService, never()).ensurePhysicalTable(any());

        // 模拟提交
        registered.forEach(TransactionSynchronization::afterCommit);

        // 提交后异步任务才跑起来
        verify(tableSyncStatusService, timeout(3000)).markSyncing(any(), any(), any());
        verify(formTableManagerService, timeout(3000)).ensurePhysicalTable(any());
    }

    @Test
    void saveContent_whenNoSynchronizationActive_shouldSubmitImmediately() {
        // 被非事务方法调用时不能静默丢掉建表，保持既有「立即投递」行为。
        // 注意不能调 getSynchronizations()：Spring 在无同步上下文时直接抛
        // IllegalStateException("Transaction synchronization is not active")。
        service.saveContent(dto(), "tester");

        verify(tableSyncStatusService).markPending("fd_1", 1);
        assertFalse(TransactionSynchronizationManager.isSynchronizationActive(),
                "本用例前提是没有事务同步上下文");
        verify(formTableManagerService, timeout(3000)).ensurePhysicalTable(any());
    }
}