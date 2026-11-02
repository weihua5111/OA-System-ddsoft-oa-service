package org.flowengine.workflow.application.workflow.service.stepsetting;

import org.flowengine.workflow.application.workflow.dto.StepSettingSaveRequest;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveRequest.StepPayload;
import org.flowengine.workflow.application.workflow.dto.StepSettingSaveResponse;
import org.flowengine.workflow.application.workflow.exception.WorkflowBusinessException;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * StepSettingCommandApplicationService 单元测试。
 *
 * <p>覆盖审计报告 §9.3 C4 的写路径断言，以及本轮整改项 B2 / B3 的回归锁定：
 * <ul>
 *   <li><b>B3 空行拦截</b>：业务字段全 null 的 step 不得落库（既不 insert 也不 update），
 *       仅 {@code stepName} 也不算内容；有任一业务字段则正常落库</li>
 *   <li><b>B2 写后 etag</b>：{@code newEtag} 必须取自"写入后"的库状态，不能回吐写前的值
 *       （否则前端把它当作下次 If-Match，第二次保存必然 412）</li>
 *   <li><b>并发插入</b>：{@code insertDraft} 返回 0（唯一约束冲突）时，必须转 update 分支，
 *       且用独立事务 helper 重新定位主键</li>
 *   <li><b>乐观锁</b>：{@code If-Match} 不匹配 → ETAG_MISMATCH（HTTP 412）；{@code *} 无条件通过</li>
 *   <li><b>版本校验</b>：model 不存在 / procVersion 不匹配 → PROC_VERSION_NOT_FOUND</li>
 *   <li><b>proc_id 不变式（20261102）</b>：两条写路径写入的 proc_id 恒等于 modelId，
 *       不再采信客户端入参（DTO 顶层 procId 字段已删除）</li>
 *   <li><b>etag 覆盖内容（20261102）</b>：stepId 集合、行数、update_time 全不变而仅字段内容变化时，
 *       etag 必须变化；内容全同则稳定；行的返回顺序不影响结果</li>
 *   <li><b>A0-2 端口穿透</b>：model 查询一律走领域端口 {@link WorkflowModelRepository}，
 *       三条分支各自锁定对应方法（{@code findById} / {@code findByModelKeyAndVersion} /
 *       {@code findLatestByModelKey}），换端口前后断言语义保持一致</li>
 * </ul>
 *
 * <p>不启动 Spring：仓储、model 端口、独立事务 helper 均为 mock；事件发布器不注入（保持 null），
 * 因此 save 不会触发 SSE 推送分支，测试聚焦"数据一致性"本身。
 *
 * @author chenweihua
 * @since 2026-10-05
 */
@DisplayName("步骤配置写入服务（写路径）")
@Tag("dev")
@Tag("local")
class StepSettingCommandApplicationServiceTest {

    private static final String MODEL = "2082744405316296706";
    private static final Integer VER = 8;
    /** computeModelEtag 非空分支的输出格式："<毫秒时间戳>-<行数>-<16位hex>" */
    private static final Pattern ETAG_PATTERN = Pattern.compile("\"\\d+-\\d+-[0-9a-f]{16}\"");
    /** 非数字 modelId 的形态：按 modelKey 走另外两条查询分支 */
    private static final String MODEL_KEY = "leave_apply";
    private static final Long MODEL_KEY_ID = 7701L;

    private StepSettingRepository repository;
    private WorkflowModelRepository workflowModelRepository;
    private StepSettingTxHelper txHelper;
    private StepSettingCacheService cacheService;
    private StepSettingCommandApplicationService service;

    @BeforeEach
    void setUp() {
        repository = mock(StepSettingRepository.class);
        workflowModelRepository = mock(WorkflowModelRepository.class);
        txHelper = mock(StepSettingTxHelper.class);
        cacheService = mock(StepSettingCacheService.class);
        service = new StepSettingCommandApplicationService(repository, workflowModelRepository, txHelper, cacheService);

        // 默认：model 存在且版本匹配；etag 预检为空（等价于"该版本尚无配置"）
        when(workflowModelRepository.findById(Long.parseLong(MODEL))).thenReturn(Optional.of(model(Long.parseLong(MODEL), VER)));
        when(repository.findByModelAndVersion(MODEL, VER)).thenReturn(new ArrayList<>());
        when(repository.maxUpdateTimeByVersion(MODEL, VER)).thenReturn(LocalDateTime.of(2026, 10, 5, 6, 0, 0));
    }

    private static WorkflowModel model(Long id, Integer procVersion) {
        return WorkflowModel.builder()
                .id(id)
                .modelKey(MODEL_KEY)
                .procVersion(procVersion)
                .build();
    }

    // ==================== B3：空行拦截 ====================

    @Test
    @DisplayName("B3：业务字段全 null 的 step 不落库（不 insert、不 update）")
    void save_allNullPayloadIsSkipped() {
        StepSettingSaveResponse resp = service.save(request(payload("S1")), "*");

        verify(repository, never()).insertDraft(any());
        verify(repository, never()).updateById(any());
        // 仍计入 savedStepIds —— 语义是"该 step 已处于期望状态"，不是"本次真的写了行"
        assertEquals(List.of("S1"), resp.getSavedStepIds());
    }

    @Test
    @DisplayName("B3：仅 stepName（仅审计字段）仍不算可持久化内容")
    void save_stepNameOnlyIsSkipped() {
        StepPayload p = payload("S1");
        p.setStepName("审批节点");

        service.save(request(p), "*");

        verify(repository, never()).insertDraft(any());
        verify(repository, never()).updateById(any());
    }

    @Test
    @DisplayName("B3：任一业务字段非 null 即正常落库")
    void save_payloadWithContentIsInserted() {
        when(repository.insertDraft(any())).thenReturn(1);
        StepPayload p = payload("S1");
        p.setOpinionName("请填写审批意见");

        StepSettingSaveResponse resp = service.save(request(p), "*");

        verify(repository, times(1)).insertDraft(any(StepSetting.class));
        verify(repository, never()).updateById(any());
        assertEquals(List.of("S1"), resp.getSavedStepIds());
    }

    @Test
    @DisplayName("B3：多个 step 混合提交时，只有有内容的那个落库")
    void save_mixedStepsOnlyPersistsNonEmpty() {
        when(repository.insertDraft(any())).thenReturn(1);
        StepPayload empty = payload("S_empty");
        StepPayload filled = payload("S_filled");
        filled.setButtonConfig("[{\"id\":1}]");

        StepSettingSaveResponse resp = service.save(request(empty, filled), "*");

        verify(repository, times(1)).insertDraft(any(StepSetting.class));
        assertEquals(List.of("S_empty", "S_filled"), resp.getSavedStepIds());
    }

    // ==================== 并发插入 ====================

    @Test
    @DisplayName("并发插入：insertDraft 返回 0 时转 update，并用独立事务 helper 重新定位主键")
    void save_insertConflictFallsBackToUpdate() {
        when(repository.insertDraft(any())).thenReturn(0);
        StepSetting existed = new StepSetting();
        existed.setId(99L);
        when(txHelper.findOneInNewTx(MODEL, VER, "S1")).thenReturn(Optional.of(existed));
        when(repository.updateById(any())).thenReturn(1);

        StepPayload p = payload("S1");
        p.setOpinionName("并发场景");
        service.save(request(p), "*");

        verify(txHelper, times(1)).findOneInNewTx(MODEL, VER, "S1");
        verify(repository, times(1)).updateById(any(StepSetting.class));
    }

    @Test
    @DisplayName("并发插入：转 update 后若 updateById 返回 0（行已被删）必须报错，不能静默成功")
    void save_updateAffectingZeroRowsThrows() {
        when(repository.insertDraft(any())).thenReturn(0);
        StepSetting existed = new StepSetting();
        existed.setId(99L);
        when(txHelper.findOneInNewTx(MODEL, VER, "S1")).thenReturn(Optional.of(existed));
        when(repository.updateById(any())).thenReturn(0);

        StepPayload p = payload("S1");
        p.setOpinionName("并发场景");

        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> service.save(request(p), "*"));
        assertEquals("STEP_SETTING_NOT_FOUND", ex.getErrorCode());
    }

    // ==================== B2：写后 etag ====================

    @Test
    @DisplayName("B2：newEtag 取自写入后的库状态，不能回吐写前的 etag")
    void save_newEtagComputedAfterWrite() {
        when(repository.insertDraft(any())).thenReturn(1);
        // 第 1 次调用（写前预检）= 空；第 2 次调用（写后重算）= 已有 1 行
        StepSetting written = new StepSetting();
        written.setStepId("S1");
        written.setUpdateTime(LocalDateTime.of(2026, 10, 5, 6, 30, 0));
        when(repository.findByModelAndVersion(MODEL, VER))
                .thenReturn(new ArrayList<>())
                .thenReturn(List.of(written));

        StepPayload p = payload("S1");
        p.setOpinionName("写后 etag");
        StepSettingSaveResponse resp = service.save(request(p), "*");

        verify(repository, times(2)).findByModelAndVersion(MODEL, VER);
        assertFalse(resp.getNewEtag().contains("empty-"),
                "newEtag 必须是写入后状态派生，不能是写前空集合派生的降级值");
        assertTrue(ETAG_PATTERN.matcher(resp.getNewEtag()).matches(),
                "newEtag 格式应为 \"<ts>-<行数>-<sha>\"，实际=" + resp.getNewEtag());
    }

    // ==================== 乐观锁 ====================

    @Test
    @DisplayName("乐观锁：If-Match 不匹配 → ETAG_MISMATCH（HTTP 412），且不写任何行")
    void save_etagMismatchRejected() {
        StepSetting current = new StepSetting();
        current.setStepId("S1");
        current.setUpdateTime(LocalDateTime.of(2026, 10, 5, 7, 0, 0));
        when(repository.findByModelAndVersion(MODEL, VER)).thenReturn(List.of(current));

        StepPayload p = payload("S1");
        p.setOpinionName("冲突写入");

        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> service.save(request(p), "\"stale-etag\""));
        assertEquals("ETAG_MISMATCH", ex.getErrorCode());
        verify(repository, never()).insertDraft(any());
        verify(repository, never()).updateById(any());
    }

    @Test
    @DisplayName("乐观锁：If-Match 传 * 表示无条件写入（首次保存场景）")
    void save_wildcardEtagBypassesCheck() {
        when(repository.insertDraft(any())).thenReturn(1);
        StepPayload p = payload("S1");
        p.setOpinionName("首次保存");

        StepSettingSaveResponse resp = service.save(request(p), "*");

        verify(repository, times(1)).insertDraft(any(StepSetting.class));
        assertEquals(1, resp.getSavedStepIds().size());
    }

    @Test
    @DisplayName("乐观锁：If-Match 缺失（null / 空）按不匹配处理，防止静默覆盖")
    void save_missingEtagRejected() {
        StepSetting current = new StepSetting();
        current.setStepId("S1");
        current.setUpdateTime(LocalDateTime.of(2026, 10, 5, 7, 0, 0));
        when(repository.findByModelAndVersion(MODEL, VER)).thenReturn(List.of(current));

        StepPayload p = payload("S1");
        p.setOpinionName("x");

        assertThrows(WorkflowBusinessException.class, () -> service.save(request(p), null));
        assertThrows(WorkflowBusinessException.class, () -> service.save(request(p), "  "));
    }

    // ==================== 版本校验 ====================

    @Test
    @DisplayName("版本校验：model 不存在 → PROC_VERSION_NOT_FOUND，不触碰 step 表")
    void save_modelNotFound() {
        when(workflowModelRepository.findById(anyLong())).thenReturn(Optional.empty());

        StepPayload p = payload("S1");
        p.setOpinionName("x");

        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> service.save(request(p), "*"));
        assertEquals("PROC_VERSION_NOT_FOUND", ex.getErrorCode());
        verify(repository, never()).findByModelAndVersion(anyString(), anyInt());
        verify(repository, never()).insertDraft(any());
    }

    // ==================== A0-2：model 查询走领域端口 ====================

    @Test
    @DisplayName("A0-2：modelId 为数字 → 只调端口 findById，不走 modelKey 分支")
    void save_numericModelIdUsesPortFindById() {
        when(repository.insertDraft(any())).thenReturn(1);
        StepPayload p = payload("S1");
        p.setOpinionName("数字 ID");

        service.save(request(p), "*");

        verify(workflowModelRepository, times(1)).findById(Long.parseLong(MODEL));
        verify(workflowModelRepository, never()).findByModelKeyAndVersion(anyString(), anyInt());
        verify(workflowModelRepository, never()).findLatestByModelKey(anyString());
    }

    @Test
    @DisplayName("A0-2：modelId 非数字 + 带 procVersion → 只调端口 findByModelKeyAndVersion")
    void save_modelKeyWithVersionUsesPortFindByModelKeyAndVersion() {
        when(workflowModelRepository.findByModelKeyAndVersion(MODEL_KEY, VER)).thenReturn(Optional.of(model(MODEL_KEY_ID, VER)));
        when(repository.findByModelAndVersion(MODEL_KEY, VER)).thenReturn(new ArrayList<>());
        when(repository.insertDraft(any())).thenReturn(1);
        StepPayload p = payload("S1");
        p.setOpinionName("带版本");

        StepSettingSaveResponse resp = service.save(keyRequest(VER, p), "*");

        verify(workflowModelRepository, times(1)).findByModelKeyAndVersion(MODEL_KEY, VER);
        verify(workflowModelRepository, never()).findLatestByModelKey(anyString());
        verify(workflowModelRepository, never()).findById(anyLong());
        assertEquals(List.of("S1"), resp.getSavedStepIds());
    }

    @Test
    @DisplayName("A0-2：modelId 非数字 + 无 procVersion → 只调端口 findLatestByModelKey")
    void save_modelKeyWithoutVersionUsesPortFindLatestByModelKey() {
        when(workflowModelRepository.findLatestByModelKey(MODEL_KEY)).thenReturn(Optional.of(model(MODEL_KEY_ID, null)));
        when(repository.findByModelAndVersion(MODEL_KEY, null)).thenReturn(new ArrayList<>());
        when(repository.insertDraft(any())).thenReturn(1);
        StepPayload p = payload("S1");
        p.setOpinionName("无版本");

        StepSettingSaveResponse resp = service.save(keyRequest(null, p), "*");

        verify(workflowModelRepository, times(1)).findLatestByModelKey(MODEL_KEY);
        verify(workflowModelRepository, never()).findByModelKeyAndVersion(anyString(), anyInt());
        verify(workflowModelRepository, never()).findById(anyLong());
        assertEquals(List.of("S1"), resp.getSavedStepIds());
    }

    @Test
    @DisplayName("A0-2：端口返回 empty 时必须报错（不能因 Optional 包装漏判而 NPE / 静默继续）")
    void save_portEmptyThrowsVersionNotFound() {
        when(workflowModelRepository.findLatestByModelKey(MODEL_KEY)).thenReturn(Optional.empty());
        StepPayload p = payload("S1");
        p.setOpinionName("空结果");

        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> service.save(keyRequest(null, p), "*"));
        assertEquals("PROC_VERSION_NOT_FOUND", ex.getErrorCode());
        verify(repository, never()).insertDraft(any());
        verify(repository, never()).updateById(any());
    }

    @Test
    @DisplayName("版本校验：请求 procVersion 与 model 实际版本不一致 → PROC_VERSION_NOT_FOUND")
    void save_procVersionMismatch() {
        StepSettingSaveRequest req = request(payload("S1"));
        req.setProcVersion(7);
        req.getSteps().get(0).setOpinionName("x");

        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> service.save(req, "*"));
        assertEquals("PROC_VERSION_NOT_FOUND", ex.getErrorCode());
        verify(repository, never()).insertDraft(any());
    }

    @Test
    @DisplayName("stepId 为空 → BPMN_STEP_NOT_FOUND，不落库")
    void save_blankStepIdRejected() {
        StepPayload p = payload("  ");
        p.setOpinionName("x");

        WorkflowBusinessException ex = assertThrows(WorkflowBusinessException.class,
                () -> service.save(request(p), "*"));
        assertEquals("BPMN_STEP_NOT_FOUND", ex.getErrorCode());
        verify(repository, never()).insertDraft(any());
    }

    // ==================== C1：缓存失效 ====================

    @Test
    @DisplayName("C1：保存成功后精确失效本次涉及 step 的读缓存（非事务上下文下立即执行）")
    void save_evictsCacheForSavedSteps() {
        when(repository.insertDraft(any())).thenReturn(1);
        StepPayload a = payload("S_a");
        a.setOpinionName("a");
        StepPayload b = payload("S_b");
        b.setOpinionName("b");

        service.save(request(a, b), "*");

        verify(cacheService, times(1)).evict(MODEL, VER, "S_a");
        verify(cacheService, times(1)).evict(MODEL, VER, "S_b");
    }

    @Test
    @DisplayName("C1：etag 不匹配（412）时不得失效缓存 —— 数据未变，缓存仍有效")
    void save_etagMismatchDoesNotEvictCache() {
        StepSetting current = new StepSetting();
        current.setStepId("S1");
        current.setUpdateTime(LocalDateTime.of(2026, 10, 5, 7, 0, 0));
        when(repository.findByModelAndVersion(MODEL, VER)).thenReturn(List.of(current));
        StepPayload p = payload("S1");
        p.setOpinionName("x");

        assertThrows(WorkflowBusinessException.class, () -> service.save(request(p), "\"stale\""));

        verify(cacheService, never()).evict(anyString(), anyInt(), anyString());
    }

    @Test
    @DisplayName("C1：单个 step 失效抛异常不影响其余 step（各自隔离）")
    void save_evictFailureDoesNotBreakOtherSteps() {
        when(repository.insertDraft(any())).thenReturn(1);
        doThrow(new RuntimeException("redis down")).when(cacheService).evict(MODEL, VER, "S_bad");
        StepPayload bad = payload("S_bad");
        bad.setOpinionName("x");
        StepPayload good = payload("S_good");
        good.setOpinionName("y");

        service.save(request(bad, good), "*");

        verify(cacheService, times(1)).evict(MODEL, VER, "S_bad");
        verify(cacheService, times(1)).evict(MODEL, VER, "S_good");
    }

    // ==================== proc_id 归一（20261102）====================

    /**
     * proc_id 是「按 Tab 拆列」重构后保留的冗余列：本表所有读取谓词都是
     * (model_id, proc_version, step_id)，没有任何 SQL 以 proc_id 过滤，其语义只剩「等价于 model_id」。
     * 原实现让客户端顶层 procId 决定该列取值，等于把冗余列变成可控的脏数据来源
     * （实测本地 dev 库 28 行里 7 行 proc_id IS NULL）。
     * 现两条写路径统一 proc_id := modelId，此用例锁死该不变式，防止后续又被改回采信入参。
     */
    @Test
    @DisplayName("proc_id：insert / update 两条写路径写入的 proc_id 都恒等于 modelId")
    void save_procIdAlwaysEqualsModelId() {
        when(repository.insertDraft(any())).thenReturn(1);
        when(repository.updateById(any())).thenReturn(1);

        StepPayload toInsert = payload("S_insert");
        toInsert.setOpinionName("新增行");
        StepPayload toUpdate = payload("S_update");
        toUpdate.setId(91L);
        toUpdate.setOpinionName("更新行");

        service.save(request(toInsert, toUpdate), "*");

        ArgumentCaptor<StepSetting> captor = ArgumentCaptor.forClass(StepSetting.class);
        verify(repository, times(1)).insertDraft(captor.capture());
        verify(repository, times(1)).updateById(captor.capture());
        assertEquals(2, captor.getAllValues().size());
        for (StepSetting po : captor.getAllValues()) {
            assertEquals(MODEL, po.getModelId());
            assertEquals(po.getModelId(), po.getProcId(),
                    "proc_id 必须恒等于 model_id，不得来自客户端入参");
        }
    }

    // ==================== etag 摘要覆盖内容（20261102）====================

    /**
     * 原摘要只覆盖 stepId 集合：改字段值而节点不增删时 sha 段不变，etag 的唯一敏感项就剩
     * MAX(update_time) 的毫秒值。库里 update_time 是 timestamp(6)，同一毫秒内落地两次保存
     * （连续快速保存 / 多 Tab 并发 / 脚本批量写）时 etag 完全相同 → 后一个写入方带旧 etag
     * 也能过 If-Match，静默覆盖前者的内容。本用例锁死「内容变则 etag 变」。
     */
    @Test
    @DisplayName("etag：stepId 集合、行数、update_time 都不变，仅字段内容变化 → etag 必须变化")
    void save_etagIsSensitiveToFieldContent() {
        String e1 = etagOf(row("S1", "内容 A"));
        String e2 = etagOf(row("S1", "内容 B"));

        assertTrue(ETAG_PATTERN.matcher(e1).matches(), "etag 格式应保持 \"<ts>-<行数>-<sha>\"，实际=" + e1);
        assertNotEquals(e1, e2, "仅字段内容不同（stepId 集合 / 行数 / update_time 全同）必须产生不同 etag");
        assertEquals(e1, etagOf(row("S1", "内容 A")), "内容完全相同必须得到相同 etag（幂等覆盖应放行）");
        // 摘要必须先按 stepId 定序：findByModelAndVersion 没有 ORDER BY，
        // 若依赖数据库返回顺序，同一份数据会算出不同 etag → 无意义 412。
        assertEquals(etagOf(row("S1", "a"), row("S2", "b")),
                etagOf(row("S2", "b"), row("S1", "a")),
                "同一批行的返回顺序不得影响 etag");
    }

    /**
     * 以给定的一行/多行为「库中当前状态」走一次成功保存，返回后端算出的 etag。
     * <p>save() 会在写前预检、写后重算各查一次库，故这里用 thenAnswer 返回同一个固定集合的副本
     * （mock 的 insertDraft 不落库，库状态在两次查询之间保持不变）。
     */
    private String etagOf(StepSetting... rows) {
        List<StepSetting> db = List.of(rows);
        when(repository.findByModelAndVersion(MODEL, VER)).thenAnswer(inv -> new ArrayList<>(db));
        when(repository.insertDraft(any())).thenReturn(1);
        StepPayload p = payload(rows[0].getStepId());
        p.setOpinionName("触发写入");
        return service.save(request(p), "*").getNewEtag();
    }

    /** 库中一行：stepId 与 update_time 固定，只有内容不同。 */
    private static StepSetting row(String stepId, String opinionName) {
        StepSetting r = new StepSetting();
        r.setStepId(stepId);
        r.setOpinionName(opinionName);
        r.setUpdateTime(LocalDateTime.of(2026, 10, 5, 6, 30, 0));
        return r;
    }

    // ==================== 工具 ====================

    private static StepSettingSaveRequest request(StepPayload... payloads) {
        StepSettingSaveRequest req = new StepSettingSaveRequest();
        req.setModelId(MODEL);
        req.setProcVersion(VER);
        req.setSteps(new ArrayList<>(List.of(payloads)));
        return req;
    }

    /** modelId 传非数字 modelKey（触发端口的另外两条查询分支）。 */
    private static StepSettingSaveRequest keyRequest(Integer procVersion, StepPayload... payloads) {
        StepSettingSaveRequest req = new StepSettingSaveRequest();
        req.setModelId(MODEL_KEY);
        req.setProcVersion(procVersion);
        req.setSteps(new ArrayList<>(List.of(payloads)));
        return req;
    }

    private static StepPayload payload(String stepId) {
        StepPayload p = new StepPayload();
        p.setStepId(stepId);
        return p;
    }
}
