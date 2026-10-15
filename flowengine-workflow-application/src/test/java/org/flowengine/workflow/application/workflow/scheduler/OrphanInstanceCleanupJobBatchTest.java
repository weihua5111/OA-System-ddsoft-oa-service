package org.flowengine.workflow.application.workflow.scheduler;

import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.runtime.Execution;
import org.flowable.engine.runtime.ExecutionQuery;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Answers;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link OrphanInstanceCleanupJob} 类型 B 扫描（inst_info 有记录但 step_sign_user 为空）的行为规约测试。
 * <p>
 * 本类是 A0-2「定时任务应用层 Mapper 穿透」整改的行为基线：整改前该方法直接注入
 * {@code InstInfoMapper} 并调用 {@code selectByInstIds}，整改后改为注入领域端口
 * {@link InstInfoRepository}。三条核心约束由本类守护：
 * <ol>
 *   <li>只以「实例是否存在」为判据，查得到就计数，查不到就跳过（与整改前一致）；</li>
 *   <li><b>分批语义不得丢失</b> —— 入参超过 {@link BatchQueryUtil#DEFAULT_BATCH_SIZE}
 *       时必须切成多批下发，防止大 IN 打爆 PG 的绑定变量上限；</li>
 *   <li>Flowable 有无 active task 只影响日志分支，不影响计数口径。</li>
 * </ol>
 * 不启动 Spring 容器，{@code JdbcTemplate} 与 Flowable 引擎均以 mock 注入。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("OrphanInstanceCleanupJob 类型B 批量补建扫描")
@Tag("dev")
class OrphanInstanceCleanupJobBatchTest {

    /** 生产默认阈值，测试里显式写入以免受 Spring 配置影响。 */
    private static final int THRESHOLD_MINUTES = 5;
    /** 生产默认批大小（同时也是 SQL LIMIT 上限）。 */
    private static final int BATCH_SIZE = 50;

    @Mock
    private JdbcTemplate jdbcTemplate;

    @Mock
    private InstInfoRepository instInfoRepository;

    @Mock(answer = Answers.RETURNS_DEEP_STUBS)
    private ProcessEngine processEngine;

    @InjectMocks
    private OrphanInstanceCleanupJob job;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(job, "thresholdMinutes", THRESHOLD_MINUTES);
        ReflectionTestUtils.setField(job, "batchSize", BATCH_SIZE);
    }

    // ==================== ① 正常分批查询拿到数据 ====================

    @Test
    @DisplayName("全部候选实例都能查到时，按查到的条数计数，并把整批 instId 一次性交给端口")
    void shouldCountEveryResolvedInstanceInSingleBatch() {
        List<String> instIds = List.of("inst-1", "inst-2", "inst-3");
        givenCandidates(instIds);
        givenRepositoryReturnsAll();

        int count = invokeScanTypeB();

        assertThat(count).isEqualTo(3);
        ArgumentCaptor<List<String>> captor = batchCaptor();
        verify(instInfoRepository, times(1)).findByInstIds(captor.capture());
        assertThat(captor.getValue()).containsExactly("inst-1", "inst-2", "inst-3");
    }

    // ==================== ② 某批次查不到时的处理 ====================

    @Test
    @DisplayName("端口只返回部分实例时，查不到的那些被跳过，计数只含查得到的")
    void shouldSkipCandidatesMissingFromPortResult() {
        givenCandidates(List.of("inst-1", "inst-2", "inst-3"));
        // 模拟 inst-2 已被过滤掉（del_flag 非 0/非 NULL），端口不返回它
        when(instInfoRepository.findByInstIds(anyList())).thenReturn(List.of(
                InstInfo.builder().instId("inst-1").build(),
                InstInfo.builder().instId("inst-3").build()));

        int count = invokeScanTypeB();

        assertThat(count).isEqualTo(2);
    }

    @Test
    @DisplayName("端口整批查不到数据时返回 0，不抛异常")
    void shouldReturnZeroWhenNoCandidateResolved() {
        givenCandidates(List.of("inst-1", "inst-2"));
        when(instInfoRepository.findByInstIds(anyList())).thenReturn(List.of());

        int count = invokeScanTypeB();

        assertThat(count).isZero();
    }

    // ==================== ③ 分批逻辑真的还在 ====================

    @Test
    @DisplayName("候选数超过单批上限时必须切成多批下发，且批内不超限、批次之间不重不漏")
    void shouldSplitIntoMultipleBatchesWhenCandidatesExceedBatchLimit() {
        int total = BatchQueryUtil.DEFAULT_BATCH_SIZE * 2 + 200;
        List<String> instIds = new ArrayList<>(total);
        for (int i = 0; i < total; i++) {
            instIds.add("inst-" + i);
        }
        givenCandidates(instIds);
        givenRepositoryReturnsAll();

        int count = invokeScanTypeB();

        assertThat(count).isEqualTo(total);
        ArgumentCaptor<List<String>> captor = batchCaptor();
        verify(instInfoRepository, times(3)).findByInstIds(captor.capture());

        List<List<String>> batches = captor.getAllValues();
        assertThat(batches).hasSize(3);
        assertThat(batches.get(0)).hasSize(BatchQueryUtil.DEFAULT_BATCH_SIZE);
        assertThat(batches.get(1)).hasSize(BatchQueryUtil.DEFAULT_BATCH_SIZE);
        assertThat(batches.get(2)).hasSize(200);
        // 任一批次都不得超限，否则大 IN 会打爆 PG 的绑定变量上限
        assertThat(batches).allSatisfy(batch ->
                assertThat(batch.size()).isLessThanOrEqualTo(BatchQueryUtil.DEFAULT_BATCH_SIZE));
        // 三批合起来恰好覆盖全部候选，不重不漏
        LinkedHashSet<String> merged = new LinkedHashSet<>();
        batches.forEach(merged::addAll);
        assertThat(merged).containsExactlyInAnyOrderElementsOf(instIds);
    }

    @Test
    @DisplayName("候选 instId 重复/为空时，下发查询的入参先去重去空；计数仍按原始候选行数")
    void shouldDeduplicateCandidatesBeforeBatching() {
        // rows 4 行：inst-1、inst-1、inst-2、null
        givenCandidates(Arrays.asList("inst-1", "inst-1", "inst-2", null));
        givenRepositoryReturnsAll();

        int count = invokeScanTypeB();

        // 去重/去空只作用于「下发查询的入参」；计数循环遍历的是原始 rows，
        // 因此 inst-1 按两行候选计两次、null 行因查不到被跳过 —— 与整改前一致。
        assertThat(count).isEqualTo(3);
        ArgumentCaptor<List<String>> captor = batchCaptor();
        verify(instInfoRepository, times(1)).findByInstIds(captor.capture());
        assertThat(captor.getValue()).containsExactly("inst-1", "inst-2");
    }

    @Test
    @DisplayName("没有候选记录时完全不调用端口")
    void shouldNotCallPortWhenNoCandidates() {
        givenCandidates(List.of());

        int count = invokeScanTypeB();

        assertThat(count).isZero();
        verify(instInfoRepository, times(0)).findByInstIds(anyList());
    }

    // ==================== Flowable 分支：只影响日志，不影响计数 ====================

    @Test
    @DisplayName("Flowable 存在 active task 时走「需人工补建」分支，计数口径不变")
    void shouldStillCountWhenFlowableHasActiveTask() {
        givenCandidates(List.of("inst-1", "inst-2"));
        givenRepositoryReturnsAll();
        givenFlowableActiveExecutions(List.of(mock(Execution.class)));

        int count = invokeScanTypeB();

        assertThat(count).isEqualTo(2);
    }

    // ==================== 测试脚手架 ====================

    private int invokeScanTypeB() {
        // 20261015-chenweihua：scanTypeB_InstInfoWithoutSignUser 已加上「typeA 已清理过的实例集合」形参
        // （跨扫描类型去重，防止同一实例被两种孤儿判定各清一次）。
        // 本测试只单独驱动 typeB，等价于「typeA 一条都没处理」，故传空集合。
        return ReflectionTestUtils.invokeMethod(job, "scanTypeB_InstInfoWithoutSignUser", Set.of());
    }

    /** 让候选扫描 SQL 返回给定的 instId 列表（保留重复与 null 以覆盖清洗逻辑）。 */
    private void givenCandidates(List<String> instIds) {
        List<Map<String, Object>> rows = new ArrayList<>(instIds.size());
        for (String instId : instIds) {
            Map<String, Object> row = new HashMap<>();
            row.put("inst_id", instId);
            rows.add(row);
        }
        when(jdbcTemplate.queryForList(anyString(), any(Object[].class))).thenReturn(rows);
    }

    /** 端口对任意入参都原样回显为领域模型，模拟「查到即返回」。 */
    private void givenRepositoryReturnsAll() {
        when(instInfoRepository.findByInstIds(anyList())).thenAnswer(invocation -> {
            List<String> batch = invocation.getArgument(0);
            return batch.stream()
                    .map(id -> InstInfo.builder().instId(id).build())
                    .toList();
        });
    }

    /** 让 Flowable 查询返回指定的 execution 条数（0 条 = 无 active task）。 */
    private void givenFlowableActiveExecutions(List<Execution> executions) {
        ExecutionQuery executionQuery = mock(ExecutionQuery.class);
        RuntimeService runtimeService = mock(RuntimeService.class);
        when(executionQuery.processInstanceBusinessKey(anyString())).thenReturn(executionQuery);
        when(executionQuery.onlyChildExecutions()).thenReturn(executionQuery);
        when(executionQuery.list()).thenReturn(executions);
        when(runtimeService.createExecutionQuery()).thenReturn(executionQuery);
        when(processEngine.getRuntimeService()).thenReturn(runtimeService);
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private ArgumentCaptor<List<String>> batchCaptor() {
        return ArgumentCaptor.forClass(List.class);
    }
}