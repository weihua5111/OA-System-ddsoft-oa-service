package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.redis.utils.RedisUtils;
import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.application.workflow.dto.ExportFlowDataDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessInstanceVO;
import org.flowengine.workflow.application.workflow.dto.StartProcessDTO;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.UserResolveDomainService;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstStepMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstUrgeMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.TimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstStepPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstSubscribePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstUrgePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * {@link ProcessApplicationService} 行为锁定测试（AD-002 第十二批端口化）。
 *
 * <p>端口化前以 Mapper 为边界先写先绿，端口化后仅把 mock 边界换成
 * InstInfoRepository/InstStepQueryRepository/InstFavoriteRepository/InstSubscribeRepository/
 * InstUrgeRepository/WorkflowModelRepository/FlowableEngineGateway，断言逐字不动
 * （导出范围四条契约由既有 ProcessApplicationServiceExportScopeTest 单独锁定）：
 * startProcess 的「Process not found: {procKey}」异常、实例落库字段集（status=1、urgency 走枚举、
 * 流水号取模型主键否则 procInfo.modelid）、引擎启动变量含 instId/starter、VO 17 字段映射与
 * statusText 表、无事务时统计计数同步执行；getProcessInstance 的 null→null；
 * getProcessInstanceList 三分支路由（starter+status/starter/全量）；getHistoryList 五键与 null 时间；
 * cancelProcess 三段异常文案与顺序、status=4 整行回写；toggleFavorite 存在→删返回 false、
 * 不存在→插返回 true；flowSubscribe 空参文案、off/cancel/unsubscribe 退订、
 * Redis 与 DB 双写顺序与 7 天过期；urgeProcess/getUrgeList 透传；getUserSubscribes 四键；
 * getInstSubscribers 仅取 userId 列。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ProcessApplicationService 行为锁定")
@Tag("dev")
class ProcessApplicationServiceBehaviorLockTest {

    @Mock
    private ProcessInstanceRepository processInstanceRepository;
    @Mock
    private FlowableEngineService flowableEngineService;
    @Mock
    private InstInfoMapper instInfoMapper;
    @Mock
    private InstStepMapper instStepMapper;
    @Mock
    private WorkflowStatsCounterService statsCounterService;
    @Mock
    private DocumentProcessingService documentProcessingService;
    @Mock
    private SendMsgApplicationService sendMsgApplicationService;
    @Mock
    private InstUrgeMapper instUrgeMapper;
    @Mock
    private TimingSubmitMapper timingSubmitMapper;
    @Mock
    private InstFavoriteMapper instFavoriteMapper;
    @Mock
    private InstSubscribeMapper instSubscribeMapper;
    @Mock
    private UserResolveDomainService.SysDeptFacade sysDeptFacade;
    @Mock
    private SerialNumberApplicationService serialNumberApplicationService;
    @Mock
    private WorkflowModelMapper workflowModelMapper;

    private ProcessApplicationService service;

    private ProcessApplicationService service() {
        if (service == null) {
            service = new ProcessApplicationService(processInstanceRepository, flowableEngineService,
                    instInfoMapper, instStepMapper, statsCounterService, documentProcessingService,
                    sendMsgApplicationService, instUrgeMapper, timingSubmitMapper, instFavoriteMapper,
                    instSubscribeMapper, sysDeptFacade, serialNumberApplicationService, workflowModelMapper);
        }
        return service;
    }

    private static StartProcessDTO startDto(String urgency) {
        StartProcessDTO dto = new StartProcessDTO();
        dto.setProcKey("leave");
        dto.setBusinessKey("bk-1");
        dto.setBusinessType("oa");
        dto.setUrgency(urgency);
        return dto;
    }

    private static InstInfoPO proc(String instId, String starter, Integer status) {
        InstInfoPO po = new InstInfoPO();
        po.setInstId(instId);
        po.setStarter(starter);
        po.setStatus(status);
        po.setProcId("p-1");
        po.setName("请假");
        po.setModelid("m-1");
        return po;
    }

    @Test
    @DisplayName("startProcess：procKey 查无 → 「Process not found: leave」，不落库不启动引擎")
    void 发起流程查无异常() {
        when(instInfoMapper.selectByProcKey("leave")).thenReturn(null);

        assertThatThrownBy(() -> service().startProcess(startDto(null), "1001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("Process not found: leave");

        verify(instInfoMapper, never()).insert(any(InstInfoPO.class));
        verifyNoInteractions(flowableEngineService);
    }

    @Test
    @DisplayName("startProcess：落库字段集与 VO 映射逐字；流水号键取模型主键，缺模型回退 procInfo.modelid")
    void 发起流程字段集() {
        when(instInfoMapper.selectByProcKey("leave")).thenReturn(proc(null, null, null));
        WorkflowModelPO model = new WorkflowModelPO();
        model.setId(55L);
        when(workflowModelMapper.selectByModelKey("leave")).thenReturn(model);
        when(serialNumberApplicationService.generateSerialNumber(eq("55"), anyString()))
                .thenAnswer(inv -> "SN-" + inv.getArgument(1));
        StartProcessDTO dto = startDto(null);
        dto.setTitle("出差申请");
        Map<String, Object> vars = new HashMap<>();
        vars.put("k", "v");
        dto.setVariables(vars);

        ProcessInstanceVO vo = service().startProcess(dto, "1001");

        ArgumentCaptor<InstInfoPO> saved = ArgumentCaptor.forClass(InstInfoPO.class);
        verify(instInfoMapper).insert(saved.capture());
        InstInfoPO po = saved.getValue();
        assertThat(po.getName()).isEqualTo("出差申请");
        assertThat(po.getInstId()).hasSize(32).matches("[0-9a-f]{32}");
        assertThat(po.getSn()).isEqualTo("SN-" + po.getInstId());
        assertThat(po.getStarter()).isEqualTo("1001");
        assertThat(po.getUrgency()).isEqualTo("general");
        assertThat(po.getUrgencyName()).isNotBlank();
        assertThat(po.getProcId()).isEqualTo("p-1");
        assertThat(po.getProcKey()).isEqualTo("leave");
        assertThat(po.getStatus()).isEqualTo(1);
        assertThat(po.getHoldUpStatus()).isEqualTo(0);
        assertThat(po.getTimeOutStatus()).isEqualTo(0);
        assertThat(po.getDeleteStatus()).isEqualTo(0);
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getBusinessKey()).isEqualTo("bk-1");
        assertThat(po.getBusinessType()).isEqualTo("oa");
        assertThat(po.getNum()).startsWith("NUM");
        assertThat(po.getCreateTime()).isNotNull();

        ArgumentCaptor<Map<String, Object>> engineVars = ArgumentCaptor.forClass(Map.class);
        verify(flowableEngineService).startProcessInstance(eq("leave"), eq(po.getInstId()), engineVars.capture());
        assertThat(engineVars.getValue())
                .containsEntry("k", "v")
                .containsEntry("instId", po.getInstId())
                .containsEntry("starter", "1001");

        verify(statsCounterService).onProcessStarted("1001");

        assertThat(vo.getInstId()).isEqualTo(po.getInstId());
        assertThat(vo.getProcKey()).isEqualTo("leave");
        assertThat(vo.getName()).isEqualTo("出差申请");
        assertThat(vo.getStatus()).isEqualTo(1);
        assertThat(vo.getStatusText()).isEqualTo("Apply");
        assertThat(vo.getUrgency()).isEqualTo("general");
        assertThat(vo.getTaskId()).isNull();
        assertThat(vo.getBusinessKey()).isEqualTo("bk-1");
        assertThat(vo.getBusinessType()).isEqualTo("oa");
    }

    @Test
    @DisplayName("startProcess：无模型时流水号键回退 procInfo.modelid；title 缺省用 procInfo.name")
    void 发起流程缺省回退() {
        when(instInfoMapper.selectByProcKey("leave")).thenReturn(proc(null, null, null));
        when(workflowModelMapper.selectByModelKey("leave")).thenReturn(null);
        when(serialNumberApplicationService.generateSerialNumber(eq("m-1"), anyString())).thenReturn("SN-X");

        ProcessInstanceVO vo = service().startProcess(startDto("URGENT"), "1001");

        assertThat(vo.getName()).isEqualTo("请假");
        verify(serialNumberApplicationService).generateSerialNumber("m-1", vo.getInstId());
    }

    @Test
    @DisplayName("getProcessInstance：查无 → null；命中逐字段映射（startime→startTime、taskid→taskId）")
    void 单查实例映射() {
        when(instInfoMapper.selectByInstId("i-1")).thenReturn(null);
        assertThat(service().getProcessInstance("i-1")).isNull();

        InstInfoPO po = proc("i-1", "1001", 2);
        LocalDateTime t = LocalDateTime.of(2026, 12, 1, 9, 0);
        po.setStartime(t);
        po.setTaskid("t-9");
        po.setProcessName("请假流程");
        po.setSn("SN-1");
        po.setHoldUpStatus(0);
        po.setNum("N1");
        po.setCurrentStepId("cs");
        po.setCurrentStepName("当前步");
        when(instInfoMapper.selectByInstId("i-1")).thenReturn(po);

        ProcessInstanceVO vo = service().getProcessInstance("i-1");

        assertThat(vo.getStartTime()).isEqualTo(t);
        assertThat(vo.getTaskId()).isEqualTo("t-9");
        assertThat(vo.getProcessName()).isEqualTo("请假流程");
        assertThat(vo.getSn()).isEqualTo("SN-1");
        assertThat(vo.getStatusText()).isEqualTo("Running");
        assertThat(vo.getCurrentStepId()).isEqualTo("cs");
        assertThat(vo.getCurrentStepName()).isEqualTo("当前步");
    }

    @Test
    @DisplayName("getProcessInstanceList：starter+status / 仅 starter / 无 starter 三分支路由")
    void 列表三分支() {
        when(instInfoMapper.selectByStarterAndStatus("1001", 2, 0, 10)).thenReturn(List.of());
        service().getProcessInstanceList("1001", "2", 0, 10);
        verify(instInfoMapper).selectByStarterAndStatus("1001", 2, 0, 10);

        when(instInfoMapper.selectByStarter("1001", 0, 10)).thenReturn(List.of());
        service().getProcessInstanceList("1001", " ", 0, 10);
        verify(instInfoMapper).selectByStarter("1001", 0, 10);

        when(instInfoMapper.selectAll(0, 10)).thenReturn(List.of(proc("i-1", "1001", 3)));
        List<ProcessInstanceVO> all = service().getProcessInstanceList(null, null, 0, 10);
        verify(instInfoMapper).selectAll(0, 10);
        assertThat(all).hasSize(1);
        assertThat(all.get(0).getStatusText()).isEqualTo("Completed");
    }

    @Test
    @DisplayName("getHistoryList：五键逐字；dealTime/receiveTime 走 toString，null 保持 null")
    void 历史五键() {
        InstStepPO step = new InstStepPO();
        step.setStepId("s-1");
        step.setStepName("审批");
        step.setDealUser("u1");
        LocalDateTime dt = LocalDateTime.of(2026, 12, 2, 8, 0);
        step.setDealTime(dt);
        when(instStepMapper.selectByInstId("i-1")).thenReturn(List.of(step));

        List<Map<String, Object>> history = service().getHistoryList("i-1");

        assertThat(history).hasSize(1);
        assertThat(history.get(0)).containsOnlyKeys("stepId", "stepName", "dealUser", "dealTime", "receiveTime");
        assertThat(history.get(0).get("dealTime")).isEqualTo(dt.toString());
        assertThat(history.get(0).get("receiveTime")).isNull();
    }

    @Test
    @DisplayName("cancelProcess：三段异常文案与顺序；成功时 status=4 整行 updateByInstId")
    void 撤销流程() {
        when(instInfoMapper.selectByInstId("i-1")).thenReturn(null);
        assertThatThrownBy(() -> service().cancelProcess("i-1", "1001", "r"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("Process instance not found");

        when(instInfoMapper.selectByInstId("i-1")).thenReturn(proc("i-1", "2002", 2));
        assertThatThrownBy(() -> service().cancelProcess("i-1", "1001", "r"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("Only starter can cancel process");

        when(instInfoMapper.selectByInstId("i-1")).thenReturn(proc("i-1", "1001", 3));
        assertThatThrownBy(() -> service().cancelProcess("i-1", "1001", "r"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("Process already completed, cannot cancel");

        when(instInfoMapper.selectByInstId("i-1")).thenReturn(proc("i-1", "1001", 2));
        service().cancelProcess("i-1", "1001", "r");
        ArgumentCaptor<InstInfoPO> updated = ArgumentCaptor.forClass(InstInfoPO.class);
        verify(instInfoMapper).updateByInstId(updated.capture());
        assertThat(updated.getValue().getStatus()).isEqualTo(4);
        assertThat(updated.getValue().getName()).isEqualTo("请假");
    }

    @Test
    @DisplayName("getVariables/setVariable 原样委托引擎")
    void 变量委托() {
        when(flowableEngineService.getVariables("i-1")).thenReturn(Map.of("a", 1));
        assertThat(service().getVariables("i-1")).containsEntry("a", 1);
        service().setVariable("i-1", "x", "y");
        verify(flowableEngineService).setVariable("i-1", "x", "y");
    }

    @Test
    @DisplayName("toggleFavorite：已存在→删除返回 false；不存在→插入(userId/instId/createTime)返回 true")
    void 收藏切换() {
        when(instFavoriteMapper.existsByUserAndInst("1001", "i-1")).thenReturn(1);
        assertThat(service().toggleFavorite("i-1", "1001")).isFalse();
        verify(instFavoriteMapper).deleteByUserAndInst("1001", "i-1");
        verify(instFavoriteMapper, never()).insert(any(org.flowengine.workflow.infrastructure.workflow.persistence.InstFavoritePO.class));

        when(instFavoriteMapper.existsByUserAndInst("1001", "i-1")).thenReturn(0);
        assertThat(service().toggleFavorite("i-1", "1001")).isTrue();
        ArgumentCaptor<org.flowengine.workflow.infrastructure.workflow.persistence.InstFavoritePO> fav =
                ArgumentCaptor.forClass(org.flowengine.workflow.infrastructure.workflow.persistence.InstFavoritePO.class);
        verify(instFavoriteMapper).insert(fav.capture());
        assertThat(fav.getValue().getUserId()).isEqualTo("1001");
        assertThat(fav.getValue().getInstId()).isEqualTo("i-1");
        assertThat(fav.getValue().getCreateTime()).isNotNull();
    }

    @Test
    @DisplayName("flowSubscribe：instId/userId 空文案逐字，且不触 Redis 与库")
    void 订阅参数校验() {
        Map<String, Object> r1 = service().flowSubscribe("", "1001", "all");
        assertThat(r1).containsEntry("success", false).containsEntry("message", "Instance ID cannot be empty");
        Map<String, Object> r2 = service().flowSubscribe("i-1", null, "all");
        assertThat(r2).containsEntry("message", "User ID cannot be empty");
        verifyNoInteractions(instSubscribeMapper);
    }

    @Test
    @DisplayName("flowSubscribe 订阅：Redis 先写 7 天、DB 无记录则插入全字段；type 归一小写")
    void 订阅落库顺序() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            when(instSubscribeMapper.existsByUserAndInst("i-1", "1001")).thenReturn(0);

            Map<String, Object> result = service().flowSubscribe("i-1", "1001", "ALL");

            assertThat(result).containsEntry("success", true).containsEntry("subscribed", true)
                    .containsEntry("type", "all")
                    .containsEntry("message", "Subscribe success");
            redis.verify(() -> RedisUtils.setCacheObject(
                    eq("workflow:subscribe:i-1:1001"), any(Map.class), eq(Duration.ofDays(7))));
            ArgumentCaptor<InstSubscribePO> sub = ArgumentCaptor.forClass(InstSubscribePO.class);
            verify(instSubscribeMapper).insert(sub.capture());
            assertThat(sub.getValue().getSubscribeType()).isEqualTo("all");
            assertThat(sub.getValue().getDelFlag()).isEqualTo(0);
            assertThat(sub.getValue().getExpireTime()).isAfter(LocalDateTime.now().minusMinutes(1));
        }
    }

    @Test
    @DisplayName("flowSubscribe 订阅：已有记录改期不重复插入；落库内部异常被吞掉仍返回成功")
    void 订阅改期与异常吞掉() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            when(instSubscribeMapper.existsByUserAndInst("i-1", "1001")).thenReturn(1);
            Map<String, Object> result = service().flowSubscribe("i-1", "1001", null);
            assertThat(result).containsEntry("success", true).containsEntry("type", "all");
            verify(instSubscribeMapper).updateExpireTime(eq("i-1"), eq("1001"), any(LocalDateTime.class));
            verify(instSubscribeMapper, never()).insert(any(InstSubscribePO.class));

            when(instSubscribeMapper.existsByUserAndInst("i-1", "1001")).thenThrow(new RuntimeException("db"));
            Map<String, Object> afterFail = service().flowSubscribe("i-1", "1001", "all");
            // saveSubscribeRecord 内部 try/catch 吞异常，主流程仍成功
            assertThat(afterFail).containsEntry("success", true);
        }
    }

    @Test
    @DisplayName("flowSubscribe 退订：off/cancel/unsubscribe 均删 Redis 与 DB 记录")
    void 退订三分支() {
        try (MockedStatic<RedisUtils> redis = mockStatic(RedisUtils.class)) {
            for (String type : List.of("off", "CANCEL", "Unsubscribe")) {
                service().flowSubscribe("i-1", "1001", type);
            }
            redis.verify(() -> RedisUtils.deleteObject("workflow:subscribe:i-1:1001"),
                    org.mockito.Mockito.times(3));
            verify(instSubscribeMapper, org.mockito.Mockito.times(3)).unsubscribe("i-1", "1001");
        }
    }

    @Test
    @DisplayName("urgeProcess/getUrgeList：催办落库四字段与查询透传")
    void 催办透传() {
        service().urgeProcess("i-1", "1001", "快点");
        ArgumentCaptor<InstUrgePO> urge = ArgumentCaptor.forClass(InstUrgePO.class);
        verify(instUrgeMapper).insert(urge.capture());
        assertThat(urge.getValue().getInstId()).isEqualTo("i-1");
        assertThat(urge.getValue().getFromUserId()).isEqualTo("1001");
        assertThat(urge.getValue().getMessage()).isEqualTo("快点");
        assertThat(urge.getValue().getCreateTime()).isNotNull();

        InstUrgePO row = new InstUrgePO();
        row.setInstId("i-1");
        when(instUrgeMapper.selectByInstId("i-1")).thenReturn(List.of(row));
        assertThat(service().getUrgeList("i-1")).containsExactly(row);
    }

    @Test
    @DisplayName("getUserSubscribes/getInstSubscribers：四键输出与仅 userId 列")
    void 订阅查询() {
        InstSubscribePO sub = new InstSubscribePO();
        sub.setInstId("i-1");
        sub.setUserId("1001");
        sub.setSubscribeType("all");
        LocalDateTime t = LocalDateTime.of(2026, 12, 3, 0, 0);
        sub.setSubscribeTime(t);
        when(instSubscribeMapper.selectByUserId("1001", 20, 10)).thenReturn(List.of(sub));
        List<Map<String, Object>> rows = service().getUserSubscribes("1001", 2, 10);
        assertThat(rows.get(0)).containsOnlyKeys("instId", "subscribeType", "subscribeTime", "expireTime");
        assertThat(rows.get(0).get("subscribeTime")).isEqualTo(t.toString());
        assertThat(rows.get(0).get("expireTime")).isNull();

        when(instSubscribeMapper.selectByInstId("i-1")).thenReturn(List.of(sub));
        assertThat(service().getInstSubscribers("i-1")).containsExactly("1001");
    }
}
