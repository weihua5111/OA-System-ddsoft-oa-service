package org.flowengine.workflow.application.workflow.service;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.workflow.application.workflow.dto.DraftDTO;
import org.flowengine.workflow.application.workflow.dto.DraftSaveRequest;
import org.flowengine.workflow.application.workflow.dto.InstanceSelectorDTO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.DraftMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.DraftPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.junit.jupiter.api.BeforeAll;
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
 * 选择器与「我的相关实例」的 Wrapper 口径（delete_status=0 恒定、keyword 三字段 OR、
 * 同人重复双 starter 条件原样保留）与 InstanceSelectorDTO 状态/紧急度文案映射、
 * getProfile 的字段装载与任务变量异常降级空 Map、updateProcInstWorkName 的行数分支。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessInstanceManagementService 行为锁定")
@Tag("dev")
class ProcessInstanceManagementServiceBehaviorLockTest {

    @Mock
    private InstInfoMapper instInfoMapper;
    @Mock
    private DraftMapper draftMapper;
    @Mock
    private FlowableEngineService flowableEngineService;
    @Mock
    private ProcessInstanceLifecycleService processInstanceLifecycleService;

    private ProcessInstanceManagementService service;

    private ProcessInstanceManagementService service() {
        if (service == null) {
            service = new ProcessInstanceManagementService(
                    instInfoMapper, draftMapper, flowableEngineService, processInstanceLifecycleService);
        }
        return service;
    }

    @BeforeAll
    static void initTableInfo() {
        // 服务内真实构建 LambdaQueryWrapper，纯单测需手工初始化 InstInfoPO 的 TableInfo 缓存
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(InstInfoPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, InstInfoPO.class);
    }

    private static InstInfoPO instPo(Integer deleteStatus, Integer status) {
        InstInfoPO po = new InstInfoPO();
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
        when(instInfoMapper.selectByInstId("x")).thenReturn(null);
        assertThatThrownBy(() -> service().deleteProcessInst("x", "r"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");
        verifyNoInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("物理删除：引擎删除失败仅告警不阻断；reason 空回退「管理员删除」；删除行数>0 返回 true")
    void 物理删除引擎容错与原因回退() {
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(instPo(0, 1));
        doThrow(new IllegalStateException("engine")).when(flowableEngineService)
                .deleteProcessInstance(eq("inst-1"), eq("管理员删除"));
        when(instInfoMapper.delete(any())).thenReturn(1);

        assertThat(service().deleteProcessInst("inst-1", null)).isTrue();

        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> wrapper = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).delete(wrapper.capture());
        assertThat(wrapper.getValue().getTargetSql()).isEqualTo("(inst_id = ?)");
    }

    @Test
    @DisplayName("物理删除：删除行数 0 → 返回 false")
    void 物理删除零行返回false() {
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(instPo(0, 1));
        when(instInfoMapper.delete(any())).thenReturn(0);
        assertThat(service().deleteProcessInst("inst-1", "手工清理")).isFalse();
        verify(flowableEngineService).deleteProcessInstance("inst-1", "手工清理");
    }

    @Test
    @DisplayName("恢复：不存在抛「流程实例不存在 {id}」；deleteStatus=0 短路 true 且不写库")
    void 恢复短路未删除() {
        when(instInfoMapper.selectByInstId("x")).thenReturn(null);
        assertThatThrownBy(() -> service().restoreProcessInst("x"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");

        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(instPo(0, 1));
        assertThat(service().restoreProcessInst("inst-1")).isTrue();
        verify(instInfoMapper, never()).updateById(any(InstInfoPO.class));
    }

    @Test
    @DisplayName("恢复：deleteStatus 置 0 + updateTime 后整行 updateById；行数>0 返回 true")
    void 恢复整行读改写() {
        InstInfoPO po = instPo(1, 1);
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(po);
        when(instInfoMapper.updateById(any(InstInfoPO.class))).thenReturn(1);

        assertThat(service().restoreProcessInst("inst-1")).isTrue();
        assertThat(po.getDeleteStatus()).isZero();
        assertThat(po.getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("恢复：updateById 行数 0 → 返回 false")
    void 恢复零行返回false() {
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(instPo(1, 1));
        when(instInfoMapper.updateById(any(InstInfoPO.class))).thenReturn(0);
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
        when(instInfoMapper.selectByInstId("x")).thenReturn(null);
        assertThatThrownBy(() -> service().stopProcessInst("x", "s", "r"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");

        doThrow(new IllegalStateException("engine")).when(flowableEngineService)
                .deleteProcessInstance(eq("inst-1"), eq("管理员终止"));
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(instPo(0, 1));
        when(instInfoMapper.updateById(any(InstInfoPO.class))).thenReturn(1);
        assertThat(service().stopProcessInst("inst-1", null, null)).isTrue();

        when(instInfoMapper.selectByInstId("inst-2")).thenReturn(instPo(0, 1));
        when(instInfoMapper.updateById(any(InstInfoPO.class))).thenReturn(0);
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

    private static DraftPO draftPo(String draftId) {
        DraftPO po = new DraftPO();
        po.setId(9L);
        po.setDraftId(draftId);
        po.setProcKey("leave");
        po.setProcId("leave:1:dep");
        po.setProcName("请假流程");
        po.setStarter("1001");
        po.setDelFlag(0);
        return po;
    }

    @Test
    @DisplayName("草案保存：draftId 命中既有行 → 更新四字段+updateTime 后 updateById，返回原 draftId")
    void 草案按ID更新() {
        DraftPO existing = draftPo("d-1");
        when(draftMapper.selectByDraftId("d-1")).thenReturn(existing);

        assertThat(service().saveDraftCallback(draftReq("d-1"))).isEqualTo("d-1");
        assertThat(existing.getTitle()).isEqualTo("标题");
        assertThat(existing.getFormData()).isEqualTo("{\"a\":1}");
        assertThat(existing.getUrgency()).isEqualTo("general");
        assertThat(existing.getExtendData()).isEqualTo("{}");
        assertThat(existing.getUpdateTime()).isNotNull();
        verify(draftMapper).updateById(existing);
        verify(draftMapper, never()).insert(any(DraftPO.class));
    }

    @Test
    @DisplayName("草案保存：draftId 未命中 → 新建草稿（32位无横线 draftId，delFlag=0）")
    void 草案按ID未命中转新建() {
        when(draftMapper.selectByDraftId("d-9")).thenReturn(null);

        String draftId = service().saveDraftCallback(draftReq("d-9"));

        assertThat(draftId).hasSize(32).doesNotContain("-");
        ArgumentCaptor<DraftPO> saved = ArgumentCaptor.forClass(DraftPO.class);
        verify(draftMapper).insert(saved.capture());
        assertThat(saved.getValue().getDraftId()).isEqualTo(draftId);
        assertThat(saved.getValue().getProcKey()).isEqualTo("leave");
        assertThat(saved.getValue().getDelFlag()).isZero();
        assertThat(saved.getValue().getCreateTime()).isNotNull();
    }

    @Test
    @DisplayName("草案保存：无 draftId 按 procKey+starter 命中 → 更新已有；未命中 → 新建")
    void 草案按键查重复用() {
        DraftPO byKey = draftPo("d-2");
        when(draftMapper.selectByProcKeyAndStarter("leave", "1001")).thenReturn(byKey);
        assertThat(service().saveDraftCallback(draftReq(null))).isEqualTo("d-2");
        verify(draftMapper).updateById(byKey);

        when(draftMapper.selectByProcKeyAndStarter("leave", "1001")).thenReturn(null);
        assertThat(service().saveDraftCallback(draftReq(null))).hasSize(32);
    }

    @Test
    @DisplayName("草案保存：DB 异常（表不存在）→ 降级返回 draft-skip，不上抛")
    void 草案保存异常降级() {
        when(draftMapper.selectByDraftId(anyString())).thenThrow(new IllegalStateException("table missing"));
        assertThat(service().saveDraftCallback(draftReq("d-1"))).isEqualTo("draft-skip");
    }

    @Test
    @DisplayName("草案读取：命中逐字段转 DTO（时间 toString，空为 null）；未命中与异常均返回 null")
    void 草案读取与降级() {
        DraftPO po = draftPo("d-1");
        LocalDateTime t = LocalDateTime.of(2026, 12, 13, 10, 0, 0);
        po.setCreateTime(t);
        po.setTitle("旧标题");
        when(draftMapper.selectByDraftId("d-1")).thenReturn(po);
        DraftDTO dto = service().getDraft("d-1");
        assertThat(dto.getDraftId()).isEqualTo("d-1");
        assertThat(dto.getProcName()).isEqualTo("请假流程");
        assertThat(dto.getTitle()).isEqualTo("旧标题");
        assertThat(dto.getCreateTime()).isEqualTo(t.toString());
        assertThat(dto.getUpdateTime()).isNull();

        when(draftMapper.selectByDraftId("d-2")).thenReturn(null);
        assertThat(service().getDraft("d-2")).isNull();
        when(draftMapper.selectByDraftId("d-3")).thenThrow(new IllegalStateException("boom"));
        assertThat(service().getDraft("d-3")).isNull();
    }

    @Test
    @DisplayName("草案列表：逐条转 DTO；DB 异常降级空列表")
    void 草案列表与降级() {
        when(draftMapper.selectByStarter("1001")).thenReturn(List.of(draftPo("d-1"), draftPo("d-2")));
        assertThat(service().getDraftsByStarter("1001"))
                .extracting(DraftDTO::getDraftId).containsExactly("d-1", "d-2");

        when(draftMapper.selectByStarter("2002")).thenThrow(new IllegalStateException("boom"));
        assertThat(service().getDraftsByStarter("2002")).isEmpty();
    }

    @Test
    @DisplayName("草案删除：未命中 false；命中置 delFlag=1+updateTime 后 updateById，返回 true")
    void 草案软删除() {
        when(draftMapper.selectByDraftId("d-x")).thenReturn(null);
        assertThat(service().deleteDraft("d-x")).isFalse();

        DraftPO po = draftPo("d-1");
        when(draftMapper.selectByDraftId("d-1")).thenReturn(po);
        assertThat(service().deleteDraft("d-1")).isTrue();
        assertThat(po.getDelFlag()).isOne();
        assertThat(po.getUpdateTime()).isNotNull();
        verify(draftMapper).updateById(po);
    }

    // ==================== 选择器 / 我的相关 / profile / 工作名称 ====================

    private void stubPage(List<InstInfoPO> records) {
        Page<InstInfoPO> result = new Page<>(1, 10);
        result.setRecords(records);
        org.mockito.Mockito.doReturn(result).when(instInfoMapper).selectPage(any(), any());
    }

    @Test
    @DisplayName("选择器：Wrapper 口径 delete_status=0 恒定 + procKey/status 等值 + keyword 三字段 OR + startime 倒序；DTO 文案映射逐字")
    void 选择器口径与文案映射() {
        InstInfoPO po = new InstInfoPO();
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
        stubPage(List.of(po));

        List<InstanceSelectorDTO> list = service().getSelectorDataInstList("  abc ", "leave", 2, 1, 10);

        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> wrapper = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        ArgumentCaptor<Page<InstInfoPO>> pageCap = ArgumentCaptor.forClass(Page.class);
        verify(instInfoMapper).selectPage(pageCap.capture(), wrapper.capture());
        assertThat(wrapper.getValue().getTargetSql())
                .isEqualTo("(delete_status = ? AND proc_key = ? AND status = ? AND (name LIKE ? OR sn LIKE ? OR starter LIKE ?)) ORDER BY start_time DESC");
        assertThat(pageCap.getValue().getCurrent()).isEqualTo(1);
        assertThat(pageCap.getValue().getSize()).isEqualTo(10);

        assertThat(list).hasSize(1);
        InstanceSelectorDTO dto = list.get(0);
        assertThat(dto.getInstId()).isEqualTo("inst-1");
        assertThat(dto.getStartTime()).isEqualTo("2026-12-01T09:00");
        assertThat(dto.getStatusName()).isEqualTo("执行中");
        assertThat(dto.getUrgencyName()).isEqualTo("紧急");
    }

    @Test
    @DisplayName("选择器：无过滤条件时 Wrapper 仅剩 delete_status=0；状态文案 1=申请/0=已撤回/9=已终止/null=未知；紧急度加急/普通")
    void 选择器状态文案全集() {
        stubPage(List.of());
        service().getSelectorDataInstList(null, null, null, 2, 5);
        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> wrapper = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).selectPage(any(), wrapper.capture());
        assertThat(wrapper.getValue().getTargetSql()).isEqualTo("(delete_status = ?) ORDER BY start_time DESC");

        Map<Integer, String> expect = new HashMap<>();
        expect.put(1, "申请");
        expect.put(2, "执行中");
        expect.put(3, "已办结");
        expect.put(0, "已撤回");
        expect.put(9, "已终止");
        expect.put(77, "未知");
        for (Map.Entry<Integer, String> e : expect.entrySet()) {
            InstInfoPO po = new InstInfoPO();
            po.setStatus(e.getKey());
            stubPage(List.of(po));
            assertThat(service().getSelectorDataInstList(null, null, null, 1, 10)
                    .get(0).getStatusName()).isEqualTo(e.getValue());
        }

        InstInfoPO po = new InstInfoPO();
        po.setUrgency("加急");
        stubPage(List.of(po));
        assertThat(service().getSelectorDataInstList(null, null, null, 1, 10)
                .get(0).getUrgencyName()).isEqualTo("非常重要紧急");
        po.setUrgency(null);
        assertThat(service().getSelectorDataInstList(null, null, null, 1, 10)
                .get(0).getUrgencyName()).isEqualTo("普通");
    }

    @Test
    @DisplayName("我的相关实例：同人重复双 starter 条件与 keyword 双字段 OR 原样保留，delete_status=0 + startime 倒序")
    void 我的相关实例Wrapper口径() {
        stubPage(List.of(instPo(0, 1)));
        List<InstInfoPO> rows = service().getMyRelateInstList("1001", "kw", 1, 20);
        assertThat(rows).hasSize(1);
        ArgumentCaptor<LambdaQueryWrapper<InstInfoPO>> wrapper = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(instInfoMapper).selectPage(any(), wrapper.capture());
        assertThat(wrapper.getValue().getTargetSql())
                .isEqualTo("((starter = ? OR starter = ?) AND delete_status = ? AND (name LIKE ? OR sn LIKE ?)) ORDER BY start_time DESC");
    }

    @Test
    @DisplayName("profile：实例字段装载 + statusName/urgencyName 文案；procId/stepId/taskId 覆盖写入；变量查询异常降级空 Map")
    void profile装载与变量降级() {
        InstInfoPO po = new InstInfoPO();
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
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(po);
        when(flowableEngineService.getTaskVariables("t1")).thenThrow(new IllegalStateException("gone"));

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
        verifyNoInteractions(instInfoMapper);

        when(flowableEngineService.getTaskVariables("t9")).thenReturn(Map.of("k", "v"));
        Map<String, Object> p2 = service().getProfile(null, null, null, "t9");
        assertThat(p2.get("variables")).isEqualTo(Map.of("k", "v"));
    }

    @Test
    @DisplayName("更新工作名称：实例不存在抛「流程实例不存在 {id}」；成功写 name+updateTime；行数 0 → false")
    void 更新工作名称分支() {
        when(instInfoMapper.selectByInstId("x")).thenReturn(null);
        assertThatThrownBy(() -> service().updateProcInstWorkName("x", "新名称"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在 x");

        InstInfoPO po = instPo(0, 1);
        when(instInfoMapper.selectByInstId("inst-1")).thenReturn(po);
        when(instInfoMapper.updateById(po)).thenReturn(1);
        assertThat(service().updateProcInstWorkName("inst-1", "新名称")).isTrue();
        assertThat(po.getName()).isEqualTo("新名称");
        assertThat(po.getUpdateTime()).isNotNull();

        when(instInfoMapper.selectByInstId("inst-2")).thenReturn(instPo(0, 1));
        when(instInfoMapper.updateById(any(InstInfoPO.class))).thenReturn(0);
        assertThat(service().updateProcInstWorkName("inst-2", "n")).isFalse();
    }
}
