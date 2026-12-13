package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.workflow.dto.DraftDTO;
import org.flowengine.workflow.application.workflow.dto.DraftSaveRequest;
import org.flowengine.workflow.application.workflow.dto.InstanceSelectorDTO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.workflow.Draft;
import org.flowengine.workflow.domain.repository.DraftRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessInstanceManagementService} 行为锁定测试（AD-002 第十三批端口化前置）。
 *
 * <p>锁定面：deleteProcessInst 的引擎删除容错与物理删除行数分支、restoreProcessInst 的
 * deleteStatus==0 短路（Integer 拆箱语义原样保留）、stopProcessInst 状态 9 收尾、
 * deleteLogic 统一委托生命周期服务、草案四操作的降级语义（表不存在→draft-skip/null/空列表）、
 * 选择器与「我的相关实例」的端口入参委托与 InstanceSelectorDTO 状态/紧急度文案映射、
 * getProfile 的字段装载与任务变量异常降级空 Map、updateProcInstWorkName 的行数分支。
 *
 * <p>选择器/我的相关的 Wrapper SQL 口径由第三批 {@code InstInfoRepositoryAdapterSelectorTest}
 * 与第十三批 {@code InstInfoRepositoryAdapterBatch13Test} 在适配器层逐字钉死，
 * 本测试仅锁定「服务→端口」的委托参数。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessInstanceManagementService 行为锁定")
@Tag("dev")
class ProcessInstanceManagementServiceBehaviorLockTest {

    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private DraftRepository draftRepository;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private ProcessInstanceLifecycleService processInstanceLifecycleService;

    private ProcessInstanceManagementService service;

    private ProcessInstanceManagementService service() {
        if (service == null) {
            service = new ProcessInstanceManagementService(
                    instInfoRepository, draftRepository, flowableEngineGateway, processInstanceLifecycleService);
        }
        return service;
    }

    private static InstInfo instPo(Integer deleteStatus, Integer status) {
        InstInfo po = new InstInfo();
        po.setId(1L);
        po.setInstId("inst-1");
        po.setDeleteStatus(deleteStatus);
        po.setStatus(status);
        return po;
    }

    // ==================== deleteProcessInst / restore / stop / deleteLogic ====================

    @Test
    @DisplayName("物理删除：实例不存在抛「流程实例不存在 {id}」，不碰引擎")
    void 物理删除实例不存在() {
        when(instInfoRepository.findByInstId("x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service().deleteProcessInst("x", "r"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");
        verifyNoInteractions(flowableEngineGateway);
    }

    @Test
    @DisplayName("物理删除：引擎删除失败仅告警不阻断；reason 空回退「管理员删除」；删除行数>0 返回 true")
    void 物理删除引擎容错与原因回退() {
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(instPo(0, 1)));
        doThrow(new IllegalStateException("engine")).when(flowableEngineGateway)
                .deleteProcessInstance(eq("inst-1"), eq("管理员删除"));
        when(instInfoRepository.deleteByInstId("inst-1")).thenReturn(1);

        assertThat(service().deleteProcessInst("inst-1", null)).isTrue();

        // 端口化为 deleteByInstId（适配器逐字平移原 LambdaQueryWrapper(eq inst_id)
        // + MP delete 调用），Wrapper SQL 口径由适配器契约测试钉死，此处只锁委托入参
        verify(instInfoRepository).deleteByInstId("inst-1");
    }

    @Test
    @DisplayName("物理删除：删除行数 0 → 返回 false")
    void 物理删除零行返回false() {
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(instPo(0, 1)));
        when(instInfoRepository.deleteByInstId("inst-1")).thenReturn(0);
        assertThat(service().deleteProcessInst("inst-1", "手工清理")).isFalse();
        verify(flowableEngineGateway).deleteProcessInstance("inst-1", "手工清理");
    }

    @Test
    @DisplayName("恢复：不存在抛「流程实例不存在 {id}」；deleteStatus=0 短路 true 且不写库")
    void 恢复短路未删除() {
        when(instInfoRepository.findByInstId("x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service().restoreProcessInst("x"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");

        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(instPo(0, 1)));
        assertThat(service().restoreProcessInst("inst-1")).isTrue();
        verify(instInfoRepository, never()).updateById(any(InstInfo.class));
    }

    @Test
    @DisplayName("恢复：deleteStatus 置 0 + updateTime 后整行 updateById；行数>0 返回 true")
    void 恢复整行读改写() {
        InstInfo po = instPo(1, 1);
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(po));
        when(instInfoRepository.updateById(any(InstInfo.class))).thenReturn(1);

        assertThat(service().restoreProcessInst("inst-1")).isTrue();
        assertThat(po.getDeleteStatus()).isZero();
        assertThat(po.getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("恢复：updateById 行数 0 → 返回 false")
    void 恢复零行返回false() {
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(instPo(1, 1)));
        when(instInfoRepository.updateById(any(InstInfo.class))).thenReturn(0);
        assertThat(service().restoreProcessInst("inst-1")).isFalse();
    }

    @Test
    @DisplayName("deleteLogic：统一委托生命周期服务 deleteProcessInst(instId, reason, null) 并恒返 true")
    void 逻辑删除统一委托() {
        assertThat(service().deleteLogic("inst-1", "清理")).isTrue();
        verify(processInstanceLifecycleService).deleteProcessInst("inst-1", "清理", null);
    }

    @Test
    @DisplayName("终止：reason 空回退「管理员终止」且引擎失败容错；status 写 9；行数分支 true/false")
    void 终止状态九与原因回退() {
        when(instInfoRepository.findByInstId("x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service().stopProcessInst("x", "s", "r"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");

        doThrow(new IllegalStateException("engine")).when(flowableEngineGateway)
                .deleteProcessInstance(eq("inst-1"), eq("管理员终止"));
        InstInfo inst1 = instPo(0, 1);
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(inst1));
        when(instInfoRepository.updateById(any(InstInfo.class))).thenReturn(1);
        assertThat(service().stopProcessInst("inst-1", null, null)).isTrue();
        assertThat(inst1.getStatus()).isEqualTo(9);
        assertThat(inst1.getUpdateTime()).isNotNull();

        when(instInfoRepository.findByInstId("inst-2")).thenReturn(Optional.of(instPo(0, 1)));
        when(instInfoRepository.updateById(any(InstInfo.class))).thenReturn(0);
        assertThat(service().stopProcessInst("inst-2", null, "违规")).isFalse();
    }

    // ==================== 草案 ====================

    private static DraftSaveRequest draftReq(String draftId) {
        DraftSaveRequest r = new DraftSaveRequest();
        r.setDraftId(draftId);
        r.setProcKey("leave");
        r.setProcId("leave:1:dep");
        r.setTitle("标题");
        r.setFormData("{\"a\":1}");
        r.setStarter("1001");
        r.setUrgency("general");
        r.setBusinessType("oa");
        r.setBusinessKey("bk");
        r.setExtendData("{}");
        return r;
    }

    private static Draft draftPo(String draftId) {
        return Draft.builder()
                .id(9L)
                .draftId(draftId)
                .procKey("leave")
                .procId("leave:1:dep")
                .procName("请假流程")
                .starter("1001")
                .delFlag(0)
                .build();
    }

    @Test
    @DisplayName("草案保存：draftId 命中既有行 → 更新四字段+updateTime 后 update，返回原 draftId")
    void 草案按ID更新() {
        Draft existing = draftPo("d-1");
        when(draftRepository.findById("d-1")).thenReturn(Optional.of(existing));

        assertThat(service().saveDraftCallback(draftReq("d-1"))).isEqualTo("d-1");
        assertThat(existing.getTitle()).isEqualTo("标题");
        assertThat(existing.getFormData()).isEqualTo("{\"a\":1}");
        assertThat(existing.getUrgency()).isEqualTo("general");
        assertThat(existing.getExtendData()).isEqualTo("{}");
        assertThat(existing.getUpdateTime()).isNotNull();
        verify(draftRepository).update(existing);
        verify(draftRepository, never()).save(any(Draft.class));
    }

    @Test
    @DisplayName("草案保存：draftId 未命中 → 新建草稿（32位无横线 draftId，delFlag=0）")
    void 草案按ID未命中转新建() {
        when(draftRepository.findById("d-9")).thenReturn(Optional.empty());

        String draftId = service().saveDraftCallback(draftReq("d-9"));

        assertThat(draftId).hasSize(32).doesNotContain("-");
        ArgumentCaptor<Draft> saved = ArgumentCaptor.forClass(Draft.class);
        verify(draftRepository).save(saved.capture());
        assertThat(saved.getValue().getDraftId()).isEqualTo(draftId);
        assertThat(saved.getValue().getProcKey()).isEqualTo("leave");
        assertThat(saved.getValue().getDelFlag()).isZero();
        assertThat(saved.getValue().getCreateTime()).isNotNull();
    }

    @Test
    @DisplayName("草案保存：无 draftId 按 procKey+starter 命中 → 更新已有；未命中 → 新建")
    void 草案按键查重复用() {
        Draft byKey = draftPo("d-2");
        when(draftRepository.findByProcKeyAndStarter("leave", "1001")).thenReturn(Optional.of(byKey));
        assertThat(service().saveDraftCallback(draftReq(null))).isEqualTo("d-2");
        verify(draftRepository).update(byKey);

        when(draftRepository.findByProcKeyAndStarter("leave", "1001")).thenReturn(Optional.empty());
        assertThat(service().saveDraftCallback(draftReq(null))).hasSize(32);
    }

    @Test
    @DisplayName("草案保存：DB 异常（表不存在）→ 降级返回 draft-skip，不上抛")
    void 草案保存异常降级() {
        when(draftRepository.findById(anyString())).thenThrow(new IllegalStateException("table missing"));
        assertThat(service().saveDraftCallback(draftReq("d-1"))).isEqualTo("draft-skip");
    }

    @Test
    @DisplayName("草案读取：命中逐字段转 DTO（时间 toString，空为 null）；未命中与异常均返回 null")
    void 草案读取与降级() {
        Draft po = draftPo("d-1");
        LocalDateTime t = LocalDateTime.of(2026, 12, 13, 10, 0, 0);
        po.setCreateTime(t);
        po.setTitle("旧标题");
        when(draftRepository.findById("d-1")).thenReturn(Optional.of(po));
        DraftDTO dto = service().getDraft("d-1");
        assertThat(dto.getDraftId()).isEqualTo("d-1");
        assertThat(dto.getProcName()).isEqualTo("请假流程");
        assertThat(dto.getTitle()).isEqualTo("旧标题");
        assertThat(dto.getCreateTime()).isEqualTo(t.toString());
        assertThat(dto.getUpdateTime()).isNull();

        when(draftRepository.findById("d-2")).thenReturn(Optional.empty());
        assertThat(service().getDraft("d-2")).isNull();
        when(draftRepository.findById("d-3")).thenThrow(new IllegalStateException("boom"));
        assertThat(service().getDraft("d-3")).isNull();
    }

    @Test
    @DisplayName("草案列表：逐条转 DTO；DB 异常降级空列表")
    void 草案列表与降级() {
        when(draftRepository.findByStarter("1001")).thenReturn(List.of(draftPo("d-1"), draftPo("d-2")));
        assertThat(service().getDraftsByStarter("1001"))
                .extracting(DraftDTO::getDraftId).containsExactly("d-1", "d-2");

        when(draftRepository.findByStarter("2002")).thenThrow(new IllegalStateException("boom"));
        assertThat(service().getDraftsByStarter("2002")).isEmpty();
    }

    @Test
    @DisplayName("草案删除：未命中 false；命中置 delFlag=1+updateTime 后 update，返回 true")
    void 草案软删除() {
        when(draftRepository.findById("d-x")).thenReturn(Optional.empty());
        assertThat(service().deleteDraft("d-x")).isFalse();

        Draft po = draftPo("d-1");
        when(draftRepository.findById("d-1")).thenReturn(Optional.of(po));
        assertThat(service().deleteDraft("d-1")).isTrue();
        assertThat(po.getDelFlag()).isOne();
        assertThat(po.getUpdateTime()).isNotNull();
        verify(draftRepository).update(po);
    }

    // ==================== 选择器 / 我的相关 / profile / 工作名称 ====================

    private static InstInfo selectorRow() {
        InstInfo po = new InstInfo();
        po.setInstId("inst-1");
        po.setName("请假");
        po.setProcessName("请假流程");
        po.setSn("SN-1");
        po.setStarter("1001");
        po.setStartime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setCurrentStepName("部门审批");
        po.setStatus(2);
        po.setUrgency("urgent");
        po.setBusinessType("oa");
        po.setBusinessKey("bk");
        return po;
    }

    @Test
    @DisplayName("选择器：五参原样委托 findSelectorPage（Wrapper 口径见适配器契约测试）；DTO 文案映射逐字")
    void 选择器口径与文案映射() {
        when(instInfoRepository.findSelectorPage("  abc ", "leave", 2, 1, 10))
                .thenReturn(List.of(selectorRow()));

        List<InstanceSelectorDTO> list = service().getSelectorDataInstList("  abc ", "leave", 2, 1, 10);

        verify(instInfoRepository).findSelectorPage("  abc ", "leave", 2, 1, 10);
        assertThat(list).hasSize(1);
        InstanceSelectorDTO dto = list.get(0);
        assertThat(dto.getInstId()).isEqualTo("inst-1");
        assertThat(dto.getStartTime()).isEqualTo("2026-12-01T09:00");
        assertThat(dto.getStatusName()).isEqualTo("执行中");
        assertThat(dto.getUrgencyName()).isEqualTo("紧急");
    }

    @Test
    @DisplayName("选择器：状态文案 1=申请/2=执行中/3=已办结/0=已撤回/9=已终止/其它与null=未知；紧急度加急/普通")
    void 选择器状态文案全集() {
        Map<Integer, String> expect = new HashMap<>();
        expect.put(1, "申请");
        expect.put(2, "执行中");
        expect.put(3, "已办结");
        expect.put(0, "已撤回");
        expect.put(9, "已终止");
        expect.put(77, "未知");
        for (Map.Entry<Integer, String> e : expect.entrySet()) {
            InstInfo po = new InstInfo();
            po.setStatus(e.getKey());
            when(instInfoRepository.findSelectorPage(null, null, null, 1, 10)).thenReturn(List.of(po));
            assertThat(service().getSelectorDataInstList(null, null, null, 1, 10)
                    .get(0).getStatusName()).isEqualTo(e.getValue());
        }

        InstInfo po = new InstInfo();
        po.setUrgency("加急");
        when(instInfoRepository.findSelectorPage(null, null, null, 1, 10)).thenReturn(List.of(po));
        assertThat(service().getSelectorDataInstList(null, null, null, 1, 10)
                .get(0).getUrgencyName()).isEqualTo("非常重要紧急");
        po.setUrgency(null);
        assertThat(service().getSelectorDataInstList(null, null, null, 1, 10)
                .get(0).getUrgencyName()).isEqualTo("普通");
    }

    @Test
    @DisplayName("我的相关实例：四参原样委托 findMyRelatePage，出参为领域模型列表")
    void 我的相关实例端口委托() {
        when(instInfoRepository.findMyRelatePage("1001", "kw", 1, 20)).thenReturn(List.of(instPo(0, 1)));
        List<InstInfo> rows = service().getMyRelateInstList("1001", "kw", 1, 20);
        assertThat(rows).hasSize(1);
        verify(instInfoRepository).findMyRelatePage("1001", "kw", 1, 20);
    }

    @Test
    @DisplayName("profile：实例字段装载 + statusName/urgencyName 文案；procId/stepId/taskId 覆盖写入；变量查询异常降级空 Map")
    void profile装载与变量降级() {
        InstInfo po = new InstInfo();
        po.setInstId("inst-1");
        po.setName("请假");
        po.setSn("SN-1");
        po.setStatus(3);
        po.setUrgency("very_urgent");
        po.setStarter("1001");
        po.setStartime(LocalDateTime.of(2026, 12, 1, 9, 0));
        po.setCurrentStepId("s2");
        po.setCurrentStepName("总经理审批");
        po.setProcKey("leave");
        po.setProcId("leave:1:dep");
        po.setBusinessKey("bk");
        po.setBusinessType("oa");
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(po));
        when(flowableEngineGateway.getTaskVariables("t1")).thenThrow(new IllegalStateException("gone"));

        Map<String, Object> profile = service().getProfile("proc-override", "inst-1", "step-1", "t1");

        assertThat(profile.get("statusName")).isEqualTo("已办结");
        assertThat(profile.get("urgencyName")).isEqualTo("非常重要紧急");
        assertThat(profile.get("procId")).isEqualTo("proc-override");
        assertThat(profile.get("stepId")).isEqualTo("step-1");
        assertThat(profile.get("taskId")).isEqualTo("t1");
        assertThat(profile.get("variables")).isInstanceOf(Map.class);
        assertThat((Map<String, Object>) profile.get("variables")).isEmpty();
        assertThat(profile).containsKeys("timestamp", "instId", "name", "sn", "status",
                "urgency", "starter", "startTime", "currentStepId", "currentStepName",
                "procKey", "businessKey", "businessType");
    }

    @Test
    @DisplayName("profile：instId 空白不查库；taskId 命中时变量原样写入")
    void profile空参分支() {
        Map<String, Object> profile = service().getProfile(null, " ", null, null);
        assertThat(profile).containsOnlyKeys("timestamp");
        verifyNoInteractions(instInfoRepository);

        when(flowableEngineGateway.getTaskVariables("t9")).thenReturn(Map.of("k", "v"));
        Map<String, Object> p2 = service().getProfile(null, null, null, "t9");
        assertThat(p2.get("variables")).isEqualTo(Map.of("k", "v"));
    }

    @Test
    @DisplayName("更新工作名称：实例不存在抛「流程实例不存在 {id}」；成功写 name+updateTime；行数 0 → false")
    void 更新工作名称分支() {
        when(instInfoRepository.findByInstId("x")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service().updateProcInstWorkName("x", "新名称"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");

        InstInfo po = instPo(0, 1);
        when(instInfoRepository.findByInstId("inst-1")).thenReturn(Optional.of(po));
        when(instInfoRepository.updateById(po)).thenReturn(1);
        assertThat(service().updateProcInstWorkName("inst-1", "新名称")).isTrue();
        assertThat(po.getName()).isEqualTo("新名称");
        assertThat(po.getUpdateTime()).isNotNull();

        when(instInfoRepository.findByInstId("inst-2")).thenReturn(Optional.of(instPo(0, 1)));
        when(instInfoRepository.updateById(any(InstInfo.class))).thenReturn(0);
        assertThat(service().updateProcInstWorkName("inst-2", "n")).isFalse();
    }
}
