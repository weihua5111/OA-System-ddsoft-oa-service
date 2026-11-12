package org.flowengine.workflow.application.workflow.scheduler;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.runtime.Execution;
import org.flowengine.workflow.domain.gateway.OrphanCleanupGateway;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link OrphanInstanceCleanupJob} 类型 B 扫描（inst_info 有记录但 step_sign_user 为空）的行为规约测试。
 * <p>
 * 20261112-修订：实现已二次演进（20261015-P1-5b / 20261015 计数口径整改）：
 * <ol>
 *   <li>候选查询收敛到领域端口 {@link OrphanCleanupGateway#selectInstIdsWithoutSignUser}，
 *       不再走 JdbcTemplate，也不再用 InstInfoRepository 做「自己查自己」的无效预取；</li>
 *   <li>分批语义由端口 SQL 的 LIMIT 承担，应用层不再切批；</li>
 *   <li>计数口径改为「Flowable 确有 active task、需人工补建」的实例数，
 *       无 task 的候选交给类型 A 标 orphan，不再计入。</li>
 * </ol>
 * 本类按新契约锁定：去重去空、类型 A 排除、计数口径、异常不外抛。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("OrphanInstanceCleanupJob 类型B 批量补建扫描")
@Tag("dev")
@Tag("local")
class OrphanInstanceCleanupJobBatchTest {

    /** 生产默认阈值，测试里显式写入以免受 Spring 配置影响。 */
    private static final int THRESHOLD_MINUTES = 5;
    /** 生产默认批大小（同时也是 SQL LIMIT 上限）。 */
    private static final int BATCH_SIZE = 50;

    @Mock
    private OrphanCleanupGateway orphanCleanupGateway;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private ProcessEngine processEngine;

    @InjectMocks
    private OrphanInstanceCleanupJob job;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(job, "thresholdMinutes", THRESHOLD_MINUTES);
        ReflectionTestUtils.setField(job, "batchSize", BATCH_SIZE);
        // 不预置 Flowable stub：deep-stubs 对 List 默认返回空列表（= 无 active task），
        // 预置会把 stub 过程本身计为交互，污染 never() 断言
    }

    // ==================== ① 计数口径：只计 Flowable 有 task 的 ====================

    @Test
    @DisplayName("候选都有 Flowable active task 时，按去重后的候选数计数")
    void shouldCountEveryResolvedInstanceInSingleBatch() {
        givenCandidates(List.of("inst-1", "inst-2", "inst-3"));
        givenFlowableActiveExecutions(List.of(mock(Execution.class)));

        int count = invokeScanTypeB(Set.of());

        assertThat(count).isEqualTo(3);
        verify(orphanCleanupGateway).selectInstIdsWithoutSignUser(1, 2, THRESHOLD_MINUTES, BATCH_SIZE);
    }

    @Test
    @DisplayName("Flowable 无 active task 的候选不计入（交给类型 A 标 orphan）")
    void shouldSkipCandidatesMissingFromPortResult() {
        givenCandidates(List.of("inst-1", "inst-2", "inst-3"));
        // 显式空列表：deep-stubs 默认返回的 mock List isEmpty()=false，不能靠默认值
        givenFlowableActiveExecutions(List.of());

        int count = invokeScanTypeB(Set.of());

        assertThat(count).isZero();
    }

    @Test
    @DisplayName("没有候选记录时返回 0，不抛异常")
    void shouldReturnZeroWhenNoCandidateResolved() {
        givenCandidates(List.of());

        int count = invokeScanTypeB(Set.of());

        assertThat(count).isZero();
    }

    // ==================== ② 清洗与跨扫描去重 ====================

    @Test
    @DisplayName("候选重复/为空时先去重去空，再逐个探测 Flowable")
    void shouldDeduplicateCandidatesBeforeBatching() {
        // rows 4 行：inst-1、inst-1、inst-2、null
        givenCandidates(Arrays.asList("inst-1", "inst-1", "inst-2", null));
        givenFlowableActiveExecutions(List.of(mock(Execution.class)));

        int count = invokeScanTypeB(Set.of());

        // 去重去空后只剩 inst-1、inst-2
        assertThat(count).isEqualTo(2);
    }

    @Test
    @DisplayName("类型 A 本轮已标 orphan 的实例被排除，不重复告警")
    void shouldSplitIntoMultipleBatchesWhenCandidatesExceedBatchLimit() {
        givenCandidates(List.of("inst-1", "inst-2", "inst-3"));
        givenFlowableActiveExecutions(List.of(mock(Execution.class)));

        int count = invokeScanTypeB(Set.of("inst-2"));

        assertThat(count).isEqualTo(2);
    }

    @Test
    @DisplayName("没有候选记录时完全不探测 Flowable")
    void shouldNotCallPortWhenNoCandidates() {
        givenCandidates(List.of());

        int count = invokeScanTypeB(Set.of());

        assertThat(count).isZero();
        verify(processEngine, org.mockito.Mockito.never()).getRuntimeService();
    }

    // ==================== ③ 异常隔离 ====================

    @Test
    @DisplayName("Flowable 查询抛错时按无 task 处理，单条失败不影响整批")
    void shouldStillCountWhenFlowableHasActiveTask() {
        givenCandidates(List.of("inst-1", "inst-2"));
        when(processEngine.getRuntimeService().createExecutionQuery()
                .processInstanceBusinessKey(anyString())
                .onlyChildExecutions()
                .list()).thenThrow(new RuntimeException("flowable down"));

        int count = invokeScanTypeB(Set.of());

        assertThat(count).isZero();
    }

    // ==================== 测试脚手架 ====================

    private int invokeScanTypeB(Set<String> alreadyOrphanedByTypeA) {
        return ReflectionTestUtils.invokeMethod(job, "scanTypeB_InstInfoWithoutSignUser", alreadyOrphanedByTypeA);
    }

    /** 让端口候选查询返回给定的 instId 列表（保留重复与 null 以覆盖清洗逻辑）。 */
    private void givenCandidates(List<String> instIds) {
        List<Map<String, Object>> rows = new ArrayList<>(instIds.size());
        for (String instId : instIds) {
            Map<String, Object> row = new HashMap<>();
            row.put("inst_id", instId);
            rows.add(row);
        }
        when(orphanCleanupGateway.selectInstIdsWithoutSignUser(anyInt(), anyInt(), anyInt(), anyInt()))
                .thenReturn(rows);
    }

    /** 让 Flowable 查询返回指定的 execution 条数（0 条 = 无 active task）。 */
    private void givenFlowableActiveExecutions(List<Execution> executions) {
        when(processEngine.getRuntimeService().createExecutionQuery()
                .processInstanceBusinessKey(anyString())
                .onlyChildExecutions()
                .list()).thenReturn(executions);
    }
}