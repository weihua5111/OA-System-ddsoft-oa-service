package org.flowengine.workflow.application.workflow.service.stepsetting;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.workflow.dto.StepSettingBatchGetResponse;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.application.workflow.vo.StepSettingVO;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * StepSettingQueryApplicationService 单元测试。
 *
 * <p>覆盖审计报告 §9.3 C4 的读路径断言：
 * <ul>
 *   <li>三元组隔离：{@code getOne} 必须按 (modelId, procVersion, stepId) 精确查库，参数非法时不查库</li>
 *   <li>未命中语义：抛 STEP_SETTING_NOT_FOUND（HTTP 404）</li>
 *   <li>Tab 投影：只保留目标 Tab 大字段，标量字段恒保留；未知/空 Tab 保留全部；basic 清空全部大字段</li>
 *   <li>批量语义：未配置 step 落 emptyStepIds、latestUpdatedAt 取整版本最大（与 lastUpdated 同口径）、procVersion 缺省取最大版本</li>
 *   <li>etag 派生：同输入稳定、任一输入变化即变化</li>
 * </ul>
 *
 * <p>不使用 Spring 容器：{@code ObjectMapper} 与 {@code StepSettingEtagCalculator} 为纯函数组件，直接 new；
 * 只有仓储是 mock。这样断言的是"服务层行为"，不依赖 DB 与序列化器。
 *
 * @author chenweihua
 * @since 2026-10-05
 */
@DisplayName("步骤配置查询服务（读路径）")
@Tag("dev")
@Tag("local")
class StepSettingQueryApplicationServiceTest {

    private static final String MODEL = "2082744405316296706";
    private static final Integer VER = 8;
    private static final String STEP = "Activity_1tjbncb";

    private StepSettingRepository repository;
    private StepSettingCacheService cacheService;
    private StepSettingQueryApplicationService service;
    private StepSettingEtagCalculator etagCalculator;

    @BeforeEach
    void setUp() {
        repository = mock(StepSettingRepository.class);
        // 默认不 stub：Mockito 返回 null = 缓存未命中 → 全部走回源路径（与 C1 引入前的行为一致）
        cacheService = mock(StepSettingCacheService.class);
        etagCalculator = new StepSettingEtagCalculator();
        service = new StepSettingQueryApplicationService(repository, new ObjectMapper(), etagCalculator, cacheService);
    }

    // ==================== 三元组隔离 ====================

    @Test
    @DisplayName("getOne：严格按 (modelId, procVersion, stepId) 三元组查库，不跨版本聚合")
    void getOne_queriesExactTriple() {
        when(repository.findOne(MODEL, VER, STEP)).thenReturn(Optional.of(po(1L, VER, STEP)));

        StepSettingVO vo = service.getOne(MODEL, VER, STEP);

        assertEquals(MODEL, vo.getModelId());
        assertEquals(VER, vo.getVersion());
        assertEquals(STEP, vo.getStepId());
        verify(repository, times(1)).findOne(MODEL, VER, STEP);
        // 不得退化为 findLatest（会跨版本读错）
        verify(repository, never()).findLatest(anyString(), anyString());
    }

    @Test
    @DisplayName("getOne：未命中返回空 VO（20261105 起不再抛 404，未配置是正常空态）")
    void getOne_missThrowsNotFound() {
        when(repository.findOne(MODEL, VER, STEP)).thenReturn(Optional.empty());

        StepSettingVO vo = service.getOne(MODEL, VER, STEP);

        // 空 VO 只回填三元组标识，业务列保持 null，前端据此走 insert 分支
        assertNotNull(vo);
        assertEquals(MODEL, vo.getModelId());
        assertEquals(VER, vo.getVersion());
        assertEquals(STEP, vo.getStepId());
        assertNull(vo.getEtag());
    }

    @Test
    @DisplayName("getOne：参数非法直接抛错，且不触碰仓储（避免跨版本误读）")
    void getOne_illegalArgsRejectedWithoutDbHit() {
        assertThrows(WorkflowBusinessException.class, () -> service.getOne(MODEL, null, STEP));
        assertThrows(WorkflowBusinessException.class, () -> service.getOne(" ", VER, STEP));
        assertThrows(WorkflowBusinessException.class, () -> service.getOne(MODEL, VER, " "));

        verifyNoInteractions(repository);
    }

    // ==================== Tab 投影 ====================

    @Test
    @DisplayName("Tab 投影：button 只保留 buttonConfig，其余大字段清空，标量字段保留")
    void projectForTab_buttonKeepsOnlyButtonConfig() {
        when(repository.findOne(MODEL, VER, STEP)).thenReturn(Optional.of(po(1L, VER, STEP)));

        StepSettingVO vo = service.getOne(MODEL, VER, STEP, "button");

        assertNotNull(vo.getButtonConfig());
        assertNull(vo.getUserConfig());
        assertNull(vo.getFormConfig());
        assertNull(vo.getSplicingConfig());
        // 标量字段不受投影影响
        assertEquals("意见名", vo.getOpinionName());
        assertEquals(VER, vo.getVersion());
    }

    @Test
    @DisplayName("Tab 投影：兼容前端 tab 别名（buttonConfiguration / tab2）")
    void projectForTab_aliasResolved() {
        when(repository.findOne(MODEL, VER, STEP)).thenReturn(Optional.of(po(1L, VER, STEP)));

        assertNotNull(service.getOne(MODEL, VER, STEP, "buttonConfiguration").getButtonConfig());
        assertNotNull(service.getOne(MODEL, VER, STEP, "tab2").getButtonConfig());
    }

    @Test
    @DisplayName("Tab 投影：basic 清空全部大字段但保留标量；未知 / 空 tab 保留全部")
    void projectForTab_basicClearsAll_unknownKeepsAll() {
        when(repository.findOne(MODEL, VER, STEP)).thenReturn(Optional.of(po(1L, VER, STEP)));

        StepSettingVO basic = service.getOne(MODEL, VER, STEP, "basic");
        assertNull(basic.getButtonConfig());
        assertNull(basic.getSplicingConfig());
        assertEquals("意见名", basic.getOpinionName());

        StepSettingVO unknown = service.getOne(MODEL, VER, STEP, "not-a-tab");
        assertNotNull(unknown.getButtonConfig());
        assertNotNull(unknown.getSplicingConfig());

        StepSettingVO none = service.getOne(MODEL, VER, STEP, null);
        assertNotNull(none.getButtonConfig());
        assertNotNull(none.getSplicingConfig());
    }

    // ==================== C1：读缓存 ====================

    @Test
    @DisplayName("C1：缓存命中时不回源（不查库、不重复回填）")
    void getOne_cacheHitSkipsRepository() {
        StepSettingVO cached = new StepSettingVO();
        cached.setModelId(MODEL);
        cached.setVersion(VER);
        cached.setStepId(STEP);
        cached.setButtonConfig(new ObjectMapper().createObjectNode().put("k", "v"));
        when(cacheService.get(MODEL, VER, STEP)).thenReturn(cached);

        StepSettingVO vo = service.getOne(MODEL, VER, STEP);

        assertEquals(STEP, vo.getStepId());
        verify(repository, never()).findOne(anyString(), anyInt(), anyString());
        verify(cacheService, never()).put(anyString(), anyInt(), anyString(), any());
    }

    @Test
    @DisplayName("C1：缓存未命中时回源并回填全量 VO")
    void getOne_cacheMissLoadsAndFills() {
        when(cacheService.get(MODEL, VER, STEP)).thenReturn(null);
        when(repository.findOne(MODEL, VER, STEP)).thenReturn(Optional.of(po(1L, VER, STEP)));

        StepSettingVO vo = service.getOne(MODEL, VER, STEP);

        assertEquals(STEP, vo.getStepId());
        verify(repository, times(1)).findOne(MODEL, VER, STEP);
        verify(cacheService, times(1)).put(eq(MODEL), eq(VER), eq(STEP), any(StepSettingVO.class));
    }

    @Test
    @DisplayName("C1：未命中且库中也没有 → 返回空 VO，且不写负缓存")
    void getOne_cacheMissAndDbMissDoesNotWriteNegativeCache() {
        when(cacheService.get(MODEL, VER, STEP)).thenReturn(null);
        when(repository.findOne(MODEL, VER, STEP)).thenReturn(Optional.empty());

        StepSettingVO vo = service.getOne(MODEL, VER, STEP);
        assertNotNull(vo);
        verify(cacheService, never()).put(anyString(), anyInt(), anyString(), any());
    }

    @Test
    @DisplayName("C1：Tab 投影只作用于本次返回对象，不会污染缓存（不回源、不回写）")
    void getOne_tabProjectionDoesNotPolluteCache() {
        // 按缓存契约 get() 每次都返回"新反序列化对象"，这里用 thenAnswer 如实模拟
        when(cacheService.get(MODEL, VER, STEP)).thenAnswer(invocation -> {
            ObjectMapper om = new ObjectMapper();
            StepSettingVO v = new StepSettingVO();
            v.setModelId(MODEL);
            v.setVersion(VER);
            v.setStepId(STEP);
            v.setButtonConfig(om.createObjectNode().put("k", "v"));
            v.setUserConfig(om.createObjectNode().put("k", "v"));
            return v;
        });

        StepSettingVO projected = service.getOne(MODEL, VER, STEP, "button");
        assertNotNull(projected.getButtonConfig());
        assertNull(projected.getUserConfig());

        // 第二次读（又是新对象）仍是全量 → 证明上一次的投影没有把缓存对象改坏
        StepSettingVO full = service.getOne(MODEL, VER, STEP, null);
        assertNotNull(full.getButtonConfig());
        assertNotNull(full.getUserConfig());

        verify(repository, never()).findOne(anyString(), anyInt(), anyString());
        verify(cacheService, never()).put(anyString(), anyInt(), anyString(), any());
    }

    // ==================== 批量语义 ====================

    @Test
    @DisplayName("getBatch：未配置 step 落入 emptyStepIds，latestUpdatedAt 取整版本最大 updateTime（与 lastUpdated 同口径）")
    void getBatch_reportsEmptyStepsAndLatest() {
        LocalDateTime t1 = LocalDateTime.of(2026, 10, 5, 1, 0, 0);
        LocalDateTime t2 = LocalDateTime.of(2026, 10, 5, 2, 30, 0);
        when(repository.listByModelVersionAndStepIds(eq(MODEL), eq(VER), any()))
                .thenReturn(List.of(po(1L, VER, "A", t1), po(2L, VER, "B", t2)));
        // 2026-10-05-chenweihua：latestUpdatedAt 已统一为"整版本"聚合，直接走 lastUpdated → maxUpdateTimeByVersion
        when(repository.maxUpdateTimeByVersion(MODEL, VER)).thenReturn(t2);

        StepSettingBatchGetResponse resp = service.getBatch(MODEL, List.of("A", "B", "C"), VER);

        assertEquals(2, resp.getItems().size());
        assertEquals(List.of("C"), resp.getEmptyStepIds());
        assertEquals(t2.toInstant(ZoneOffset.UTC).toEpochMilli(), resp.getLatestUpdatedAt());
        // 与 lastUpdated(modelId, procVersion) 恒等：口径一致的强断言
        assertEquals(service.lastUpdated(MODEL, VER), resp.getLatestUpdatedAt());
    }

    @Test
    @DisplayName("getBatch：latestUpdatedAt 为整版本口径 —— 即使本批 step 无数据也返回版本最新时间（≠0）")
    void getBatch_latestIsVersionWideNotSubset() {
        // 请求的 step 子集没有任何配置（items 空），但整版本存在配置：latestUpdatedAt 仍应为整版本最新时间
        when(repository.listByModelVersionAndStepIds(eq(MODEL), eq(VER), any())).thenReturn(List.of());
        LocalDateTime versionMax = LocalDateTime.of(2026, 10, 5, 9, 0, 0);
        when(repository.maxUpdateTimeByVersion(MODEL, VER)).thenReturn(versionMax);

        StepSettingBatchGetResponse resp = service.getBatch(MODEL, List.of("A"), VER);

        assertTrue(resp.getItems().isEmpty());
        // 旧实现会返回 0（子集为空）；统一口径后返回整版本最大时间，避免前端误判"无变化"
        assertEquals(versionMax.toInstant(ZoneOffset.UTC).toEpochMilli(), resp.getLatestUpdatedAt());
    }

    @Test
    @DisplayName("getBatch：procVersion 缺省时取该 model 的最大版本，不跨版本聚合")
    void getBatch_nullVersionFallsBackToMaxVersion() {
        when(repository.maxProcVersion(MODEL)).thenReturn(9);
        when(repository.listByModelVersionAndStepIds(eq(MODEL), eq(9), any())).thenReturn(List.of());
        when(repository.maxUpdateTimeByVersion(MODEL, 9)).thenReturn(null);

        StepSettingBatchGetResponse resp = service.getBatch(MODEL, List.of("A"), null);

        assertTrue(resp.getItems().isEmpty());
        assertEquals(0L, resp.getLatestUpdatedAt());
        verify(repository, times(1)).listByModelVersionAndStepIds(MODEL, 9, List.of("A"));
        // 缺省版本解析为 9 后，latestUpdatedAt 按 9 版本聚合
        verify(repository, times(1)).maxUpdateTimeByVersion(MODEL, 9);
    }

    @Test
    @DisplayName("getBatch：该 model 无任何版本时直接返回空，不查明细")
    void getBatch_noVersionReturnsEmpty() {
        when(repository.maxProcVersion(MODEL)).thenReturn(null);

        StepSettingBatchGetResponse resp = service.getBatch(MODEL, List.of("A"), null);

        assertTrue(resp.getItems().isEmpty());
        assertEquals(0L, resp.getLatestUpdatedAt());
        verify(repository, never()).listByModelVersionAndStepIds(anyString(), anyInt(), any());
    }

    @Test
    @DisplayName("lastUpdated：不传版本时按 model 跨版本聚合；无数据返回 0")
    void lastUpdated_crossVersionWhenNoProcVersion() {
        when(repository.maxUpdateTime(MODEL)).thenReturn(null);
        assertEquals(0L, service.lastUpdated(MODEL, null));

        LocalDateTime t = LocalDateTime.of(2026, 10, 5, 3, 0, 0);
        when(repository.maxUpdateTime(MODEL)).thenReturn(t);
        assertEquals(t.toInstant(ZoneOffset.UTC).toEpochMilli(), service.lastUpdated(MODEL, null));
        verify(repository, never()).maxUpdateTimeByVersion(anyString(), anyInt());
    }

    @Test
    @DisplayName("C3：传 procVersion 时按版本精确聚合，避免跨版本误触发刷新")
    void lastUpdated_usesVersionWhenProvided() {
        LocalDateTime t = LocalDateTime.of(2026, 10, 5, 5, 0, 0);
        when(repository.maxUpdateTimeByVersion(MODEL, VER)).thenReturn(t);

        assertEquals(t.toInstant(ZoneOffset.UTC).toEpochMilli(), service.lastUpdated(MODEL, VER));
        verify(repository, never()).maxUpdateTime(anyString());
    }

    @Test
    @DisplayName("C3：procVersion < 1 视为未指定，回退跨版本聚合")
    void lastUpdated_ignoresIllegalVersion() {
        when(repository.maxUpdateTime(MODEL)).thenReturn(null);

        assertEquals(0L, service.lastUpdated(MODEL, 0));
        verify(repository, never()).maxUpdateTimeByVersion(anyString(), anyInt());
    }

    // ==================== etag 派生 ====================

    @Test
    @DisplayName("etag：同输入稳定；updateTime / stepId / updateBy 任一变化即变化")
    void etag_isDeterministicAndSensitive() {
        LocalDateTime t = LocalDateTime.of(2026, 10, 5, 4, 0, 0);

        StepSetting base = po(1L, VER, STEP, t);
        base.setUpdateBy("u1");
        String e1 = etagCalculator.compute(base);

        StepSetting same = po(1L, VER, STEP, t);
        same.setUpdateBy("u1");
        assertEquals(e1, etagCalculator.compute(same), "同输入必须得到相同 etag");

        StepSetting changedTime = po(1L, VER, STEP, t.plusSeconds(1));
        changedTime.setUpdateBy("u1");
        assertFalse(e1.equals(etagCalculator.compute(changedTime)), "updateTime 变化必须改变 etag");

        StepSetting changedStep = po(1L, VER, "Activity_other", t);
        changedStep.setUpdateBy("u1");
        assertFalse(e1.equals(etagCalculator.compute(changedStep)), "stepId 变化必须改变 etag");

        StepSetting changedUser = po(1L, VER, STEP, t);
        changedUser.setUpdateBy("u2");
        assertFalse(e1.equals(etagCalculator.compute(changedUser)), "updateBy 变化必须改变 etag");
    }

    @Test
    @DisplayName("etag：PO 为空 / stepId 为空时拒绝计算（防止派生不可比对 token）")
    void etag_rejectsIllegalInput() {
        assertThrows(IllegalArgumentException.class, () -> etagCalculator.compute(null));
        assertThrows(IllegalArgumentException.class, () -> etagCalculator.compute(new StepSetting()));
    }

    // ==================== 工具 ====================

    /** 构造一条"已持久化"的 PO（含 12 个 Tab 大字段，便于验证投影）。 */
    private static StepSetting po(Long id, Integer ver, String stepId) {
        return po(id, ver, stepId, LocalDateTime.of(2026, 10, 5, 0, 0, 0));
    }

    private static StepSetting po(Long id, Integer ver, String stepId, LocalDateTime updateTime) {
        StepSetting po = new StepSetting();
        po.setId(id);
        po.setModelId(MODEL);
        po.setProcVersion(ver);
        po.setVersion(ver);
        po.setStepId(stepId);
        po.setOpinionName("意见名");
        po.setUpdateTime(updateTime);
        po.setButtonConfig("{\"k\":\"v\"}");
        po.setUserConfig("{\"k\":\"v\"}");
        po.setFormConfig("{\"k\":\"v\"}");
        po.setAutomationConfig("{\"k\":\"v\"}");
        po.setAttachConfig("{\"k\":\"v\"}");
        po.setCollaborationConfig("{\"k\":\"v\"}");
        po.setStorageConfig("{\"k\":\"v\"}");
        po.setDataOperationConfig("{\"k\":\"v\"}");
        po.setLedgerConfig("{\"k\":\"v\"}");
        po.setOperationConfig("{\"k\":\"v\"}");
        po.setKanbanConfig("{\"k\":\"v\"}");
        po.setSplicingConfig("{\"k\":\"v\"}");
        return po;
    }
}
