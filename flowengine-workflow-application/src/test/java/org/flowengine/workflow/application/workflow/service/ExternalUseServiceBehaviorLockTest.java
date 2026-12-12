package org.flowengine.workflow.application.workflow.service;

import org.flowengine.workflow.application.definition.SerialNumberApplicationService;
import org.flowengine.workflow.application.workflow.dto.ExternalConfigDTO;
import org.flowengine.workflow.application.workflow.dto.ExternalStartDTO;
import org.flowengine.workflow.application.workflow.vo.ExternalConfigVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.config.ExternalConfig;
import org.flowengine.workflow.domain.model.definition.Model;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.instance.EngineProcessInstance;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.ExternalConfigRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.ModelRepository;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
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
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * ExternalUseService 行为锁定（AD-002 第九批端口化前置安全网）。
 *
 * <p>锁住当前实现的可观察行为：异常文案与校验顺序、返回 Map 键集、
 * 落库字段集与缺省值、匿名通道安全边界（guest/变量白名单/businessKey 丢弃）、
 * 签名算法与访问授权解析。端口化只允许换注入类型，不允许改这些锁点。
 *
 * <p>第九批端口化后 mock 类型同步改为 domain 端口/域投影，全部断言与锁点未改。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@DisplayName("ExternalUseService 行为锁定（第九批）")
class ExternalUseServiceBehaviorLockTest {

    @Mock
    private ProcInfoRepository procInfoRepository;
    @Mock
    private ModelRepository modelRepository;
    @Mock
    private ExternalConfigRepository externalConfigRepository;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private SerialNumberApplicationService serialNumberApplicationService;
    @Mock
    private WorkNameEvaluationService workNameEvaluationService;
    @Mock
    private WorkflowStartStepApplicationService workflowStartStepApplicationService;
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;
    @Mock
    private org.flowengine.workflow.domain.repository.ExternalConfigSaveRepository externalConfigSaveRepository;

    @InjectMocks
    private ExternalUseService service;

    private static ExternalConfig config(String allowedProcIds) {
        ExternalConfig po = new ExternalConfig();
        po.setConfigId("cfg-1");
        po.setExternalSystem("sysA");
        po.setApiKey("ak");
        po.setSecretKey("sk");
        po.setEnabled(1);
        po.setAllowedProcIds(allowedProcIds);
        return po;
    }

    private static ProcInfo proc(String modelid) {
        ProcInfo po = new ProcInfo();
        po.setProcId("p1");
        po.setProcKey("k1");
        po.setModelid(modelid);
        po.setName("流程A");
        po.setCateid(7L);
        return po;
    }

    private static Model model() {
        Model po = new Model();
        po.setId(5L);
        return po;
    }

    private static InstInfo inst(String instId, String procId) {
        InstInfo po = new InstInfo();
        po.setInstId(instId);
        po.setProcId(procId);
        po.setName("实例");
        po.setStatus(1);
        po.setStarter("u1");
        po.setStartime(LocalDateTime.of(2026, 12, 12, 8, 0));
        po.setBusinessKey("bk");
        po.setBusinessType("bt");
        po.setCurrentStepName("步骤1");
        return po;
    }

    private static ExternalStartDTO startDto() {
        ExternalStartDTO dto = new ExternalStartDTO();
        dto.setApiKey("ak");
        dto.setProcId("p1");
        dto.setTitle("标题");
        return dto;
    }

    // ==================== generateExternalLink ====================

    @Test
    @DisplayName("generateExternalLink：procId 空拒绝，URL 键集与拼接顺序不变")
    void 外部链接生成() {
        assertThatThrownBy(() -> service.generateExternalLink(" ", "u1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程ID不能为空");

        Map<String, Object> r = service.generateExternalLink("p1", "u1");
        assertThat(r.get("procId")).isEqualTo("p1");
        String url = "/workflow/workflow/external/start?procId=p1&loginName=u1";
        assertThat(r.get("url")).isEqualTo(url);
        assertThat(r.get("linkUrl")).isEqualTo(url);
        assertThat(r.get("openUrl")).isEqualTo(url);
        assertThat(r.get("enabled")).isEqualTo(true);
        assertThat(r.get("success")).isEqualTo(true);

        Map<String, Object> noLogin = service.generateExternalLink("p1", null);
        assertThat(noLogin.get("url")).isEqualTo("/workflow/workflow/external/start?procId=p1");
    }

    // ==================== updateExternalEnabled ====================

    @Test
    @DisplayName("updateExternalEnabled：配置ID空/配置不存在文案，启用位与 updateTime 写回")
    void 外部开关更新() {
        assertThatThrownBy(() -> service.updateExternalEnabled("", true))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("配置ID不能为空");
        when(externalConfigRepository.findById("none")).thenReturn(null);
        assertThatThrownBy(() -> service.updateExternalEnabled("none", true))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("外部配置不存在");

        ExternalConfig po = config(null);
        when(externalConfigRepository.findById("cfg-1")).thenReturn(po);
        service.updateExternalEnabled("cfg-1", true);
        ArgumentCaptor<ExternalConfig> cap = ArgumentCaptor.forClass(ExternalConfig.class);
        verify(externalConfigRepository).updateById(cap.capture());
        assertThat(cap.getValue().getEnabled()).isEqualTo(1);
        assertThat(cap.getValue().getStatus()).isEqualTo(1);
        assertThat(cap.getValue().getUpdateTime()).isNotNull();

        service.updateExternalEnabled("cfg-1", false);
        assertThat(po.getEnabled()).isEqualTo(0);
        assertThat(po.getStatus()).isEqualTo(0);
    }

    // ==================== requireValidApiKey ====================

    @Test
    @DisplayName("requireValidApiKey：无效/禁用文案与校验顺序")
    void apiKey校验() {
        when(externalConfigRepository.findByApiKey("bad")).thenReturn(null);
        assertThatThrownBy(() -> service.requireValidApiKey("bad"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("无效的APIKey");

        ExternalConfig disabled = config(null);
        disabled.setEnabled(0);
        when(externalConfigRepository.findByApiKey("off")).thenReturn(disabled);
        assertThatThrownBy(() -> service.requireValidApiKey("off"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("外部系统配置已禁用");

        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        service.requireValidApiKey("ak");
    }

    // ==================== getConfig / saveConfig / deleteConfig ====================

    @Test
    @DisplayName("getConfig：不存在文案带 system 后缀，VO 字段集与 apiKey 抹除")
    void 获取外部配置() {
        when(externalConfigRepository.findBySystem("none")).thenReturn(null);
        assertThatThrownBy(() -> service.getConfig("none"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("外部系统配置不存在: none");

        ExternalConfig po = config(null);
        po.setCallbackUrl("http://cb");
        po.setCreateTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        po.setUpdateTime(LocalDateTime.of(2026, 2, 1, 0, 0));
        po.setStatus(9);
        po.setDescription("d");
        po.setDelFlag(1);
        when(externalConfigRepository.findBySystem("sysA")).thenReturn(po);

        ExternalConfigVO vo = service.getConfig("sysA");
        assertThat(vo.getConfigId()).isEqualTo("cfg-1");
        assertThat(vo.getExternalSystem()).isEqualTo("sysA");
        assertThat(vo.getCallbackUrl()).isEqualTo("http://cb");
        assertThat(vo.getCreateTime()).isEqualTo(LocalDateTime.of(2026, 1, 1, 0, 0));
        assertThat(vo.getUpdateTime()).isEqualTo(LocalDateTime.of(2026, 2, 1, 0, 0));
        assertThat(vo.getApiKey()).isNull();
        assertThat(vo.getId()).isNull();
        assertThat(vo.getSecretKey()).isNull();
        assertThat(vo.getStatus()).isNull();
        assertThat(vo.getDescription()).isNull();
        assertThat(vo.getDelFlag()).isNull();
    }

    @Test
    @DisplayName("saveConfig(ExternalConfigDTO)：新增分支 UUID/enabled=1/status缺省1/delFlag缺省0/createTime回填")
    void 旧保存新增分支() {
        ExternalConfigDTO dto = new ExternalConfigDTO();
        dto.setExternalSystem("sysA");
        dto.setApiKey("ak");
        dto.setSecretKey("sk");
        dto.setCallbackUrl("cb");
        dto.setDescription("d");

        service.saveConfig(dto);

        ArgumentCaptor<ExternalConfig> cap = ArgumentCaptor.forClass(ExternalConfig.class);
        verify(externalConfigRepository).insert(cap.capture());
        verify(externalConfigRepository, never()).updateById(any(ExternalConfig.class));
        ExternalConfig po = cap.getValue();
        assertThat(po.getConfigId()).isNotBlank();
        assertThat(java.util.UUID.fromString(po.getConfigId())).isNotNull();
        assertThat(po.getExternalSystem()).isEqualTo("sysA");
        assertThat(po.getApiKey()).isEqualTo("ak");
        assertThat(po.getSecretKey()).isEqualTo("sk");
        assertThat(po.getCallbackUrl()).isEqualTo("cb");
        assertThat(po.getDescription()).isEqualTo("d");
        assertThat(po.getEnabled()).isEqualTo(1);
        assertThat(po.getStatus()).isEqualTo(1);
        assertThat(po.getDelFlag()).isEqualTo(0);
        assertThat(po.getCreateTime()).isNotNull();
        assertThat(po.getUpdateTime()).isNull();
    }

    @Test
    @DisplayName("saveConfig(ExternalConfigDTO)：更新分支 configId 非空走 updateById，updateTime 仅透传不兜底")
    void 旧保存更新分支() {
        ExternalConfigDTO dto = new ExternalConfigDTO();
        dto.setConfigId("cfg-1");
        dto.setExternalSystem("sysA");
        dto.setStatus(0);
        dto.setDelFlag(1);
        LocalDateTime created = LocalDateTime.of(2026, 1, 1, 0, 0);
        dto.setCreateTime(created);

        service.saveConfig(dto);

        ArgumentCaptor<ExternalConfig> cap = ArgumentCaptor.forClass(ExternalConfig.class);
        verify(externalConfigRepository).updateById(cap.capture());
        verify(externalConfigRepository, never()).insert(any(ExternalConfig.class));
        ExternalConfig po = cap.getValue();
        assertThat(po.getConfigId()).isEqualTo("cfg-1");
        assertThat(po.getStatus()).isEqualTo(0);
        assertThat(po.getDelFlag()).isEqualTo(1);
        assertThat(po.getEnabled()).isEqualTo(1);
        assertThat(po.getCreateTime()).isEqualTo(created);
        assertThat(po.getUpdateTime()).isNull();

        LocalDateTime updated = LocalDateTime.of(2026, 3, 1, 0, 0);
        dto.setUpdateTime(updated);
        service.saveConfig(dto);
        ArgumentCaptor<ExternalConfig> cap2 = ArgumentCaptor.forClass(ExternalConfig.class);
        verify(externalConfigRepository, org.mockito.Mockito.times(2)).updateById(cap2.capture());
        assertThat(cap2.getAllValues().get(1).getUpdateTime()).isEqualTo(updated);
    }

    @Test
    @DisplayName("deleteConfig：按 configId 直删")
    void 删除外部配置() {
        service.deleteConfig("cfg-1");
        verify(externalConfigRepository).deleteById("cfg-1");
    }

    // ==================== startProcess ====================

    @Test
    @DisplayName("startProcess：apiKey 必填→无效→流程不存在→未授权，文案与顺序逐字")
    void 外部启动校验顺序() {
        ExternalStartDTO noKey = startDto();
        noKey.setApiKey(null);
        assertThatThrownBy(() -> service.startProcess(noKey))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("APIKey不能为空");

        ExternalStartDTO badKey = startDto();
        badKey.setApiKey("bad");
        when(externalConfigRepository.findByApiKey("bad")).thenReturn(null);
        assertThatThrownBy(() -> service.startProcess(badKey))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("无效的APIKey");

        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        when(procInfoRepository.findByProcId("p1")).thenReturn(null);
        assertThatThrownBy(() -> service.startProcess(startDto()))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程不存在");

        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config("[\"other\"]"));
        assertThatThrownBy(() -> service.startProcess(startDto()))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("当前外部系统未授权访问该流程");
    }

    @Test
    @DisplayName("startProcess：成功路径落库字段集/游客缺省/返回键集/事件发布")
    void 外部启动成功路径() {
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(modelRepository.selectByModelId("5")).thenReturn(model());
        when(flowableEngineGateway.startProcessInstanceWithResult(eq("k1"), any(), any()))
                .thenReturn(new EngineProcessInstance("pi-1"));
        when(serialNumberApplicationService.generateSerialNumber("5", "pi-1")).thenReturn("SN-1");
        when(workflowStartStepApplicationService.initStartStep(any()))
                .thenReturn(WorkflowStartStepApplicationService.StartStepResult.notWritten());
        when(instInfoRepository.findByInstId("pi-1")).thenReturn(Optional.empty());

        Map<String, Object> r = service.startProcess(startDto());

        ArgumentCaptor<InstInfo> cap = ArgumentCaptor.forClass(InstInfo.class);
        verify(instInfoRepository).insert(cap.capture());
        InstInfo po = cap.getValue();
        assertThat(po.getInstId()).isEqualTo("pi-1");
        assertThat(po.getName()).isEqualTo("标题");
        assertThat(po.getProcId()).isEqualTo("p1");
        assertThat(po.getProcKey()).isEqualTo("k1");
        assertThat(po.getModelid()).isEqualTo("5");
        assertThat(po.getStarter()).isEqualTo("guest");
        assertThat(po.getStatus()).isEqualTo(1);
        assertThat(po.getNum()).startsWith("NUM");
        assertThat(po.getSn()).isEqualTo("SN-1");
        assertThat(po.getStartime()).isNotNull();
        assertThat(po.getCreateTime()).isNotNull();

        assertThat(r.get("instId")).isEqualTo("pi-1");
        assertThat(r.get("procId")).isEqualTo("p1");
        assertThat(r.get("success")).isEqualTo(true);
        assertThat(r.get("message")).isEqualTo("流程启动成功");
        assertThat(r.get("processInstanceId")).isEqualTo("pi-1");
        verify(workNameEvaluationService).applyOnStart("pi-1", "guest");
        verify(applicationEventPublisher).publishEvent(any(Object.class));
    }

    @Test
    @DisplayName("startProcess：引擎启动失败仍落库（UUID 实例号），返回 processInstanceId=null")
    void 外部启动引擎失败兜底() {
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(modelRepository.selectByModelId("5")).thenReturn(model());
        when(flowableEngineGateway.startProcessInstanceWithResult(eq("k1"), any(), any()))
                .thenThrow(new RuntimeException("boom"));
        when(serialNumberApplicationService.generateSerialNumber(eq("5"), anyString())).thenReturn("SN-1");

        Map<String, Object> r = service.startProcess(startDto());

        ArgumentCaptor<InstInfo> cap = ArgumentCaptor.forClass(InstInfo.class);
        verify(instInfoRepository).insert(cap.capture());
        assertThat(cap.getValue().getInstId()).isNotEqualTo("pi-1").isNotBlank();
        assertThat(r.get("success")).isEqualTo(true);
        assertThat(r.get("processInstanceId")).isNull();
        verify(workflowStartStepApplicationService, never()).initStartStep(any());
    }

    @Test
    @DisplayName("startProcess：首步初始化失败即启动失败，文案「流程启动失败：原因」")
    void 外部启动首步失败回滚() {
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(modelRepository.selectByModelId("5")).thenReturn(model());
        when(flowableEngineGateway.startProcessInstanceWithResult(eq("k1"), any(), any()))
                .thenReturn(new EngineProcessInstance("pi-1"));
        when(serialNumberApplicationService.generateSerialNumber("5", "pi-1")).thenReturn("SN-1");
        when(workflowStartStepApplicationService.initStartStep(any()))
                .thenReturn(WorkflowStartStepApplicationService.StartStepResult.failed("无审批人"));

        assertThatThrownBy(() -> service.startProcess(startDto()))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程启动失败：无审批人");
    }

    @Test
    @DisplayName("startProcess：模型不存在文案")
    void 外部启动模型缺失() {
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(modelRepository.selectByModelId("5")).thenReturn(null);
        assertThatThrownBy(() -> service.startProcess(startDto()))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程模型不存在");
    }

    // ==================== startProcessAnonymous ====================

    @Test
    @DisplayName("startProcessAnonymous：external_use 非1拒绝、标题空拒绝（顺序在开关之后）")
    void 匿名发起准入门槛() {
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(modelRepository.selectExternalUseByModelRef("5")).thenReturn(0);
        ExternalStartDTO dto = startDto();
        assertThatThrownBy(() -> service.startProcessAnonymous(dto))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("该流程未开启外部使用");

        when(modelRepository.selectExternalUseByModelRef("5")).thenReturn(1);
        dto.setTitle("   ");
        assertThatThrownBy(() -> service.startProcessAnonymous(dto))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("申请标题不能为空");
    }

    @Test
    @DisplayName("startProcessAnonymous：固定 guest、变量白名单、businessKey 丢弃、标题 trim")
    void 匿名发起安全边界() {
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(modelRepository.selectExternalUseByModelRef("5")).thenReturn(1);
        when(modelRepository.selectByModelId("5")).thenReturn(model());
        when(flowableEngineGateway.startProcessInstanceWithResult(eq("k1"), any(), any()))
                .thenReturn(new EngineProcessInstance("pi-1"));
        when(serialNumberApplicationService.generateSerialNumber("5", "pi-1")).thenReturn("SN-1");
        when(workflowStartStepApplicationService.initStartStep(any()))
                .thenReturn(WorkflowStartStepApplicationService.StartStepResult.notWritten());

        ExternalStartDTO dto = startDto();
        dto.setLoginName("hacker");
        dto.setBusinessKey("bk");
        dto.setTitle("  标题  ");
        dto.setApplicantName("张三");
        dto.setApplicantPhone("138");
        Map<String, Object> evil = new HashMap<>();
        evil.put("evil", 1);
        dto.setVariables(evil);

        service.startProcessAnonymous(dto);

        @SuppressWarnings("unchecked")
        ArgumentCaptor<Map<String, Object>> vars = ArgumentCaptor.forClass(Map.class);
        verify(flowableEngineGateway).startProcessInstanceWithResult(eq("k1"), eq(null), vars.capture());
        assertThat(vars.getValue())
                .containsEntry("starter", "guest")
                .containsEntry("applicantName", "张三")
                .containsEntry("applicantPhone", "138")
                .containsEntry("title", "标题")
                .containsEntry("businessKey", null)
                .doesNotContainKey("evil");
        ArgumentCaptor<InstInfo> cap = ArgumentCaptor.forClass(InstInfo.class);
        verify(instInfoRepository).insert(cap.capture());
        assertThat(cap.getValue().getStarter()).isEqualTo("guest");
        assertThat(cap.getValue().getBusinessKey()).isNull();
        assertThat(dto.getBusinessKey()).isNull();
    }

    // ==================== resolveProcInfo / normalizeLegacyModelid ====================

    @Test
    @DisplayName("getAnonApplyStep：三级解析兜底（proc_id→modelid→model_key），命中后 modelid 回填")
    void 匿名解析三级兜底() {
        when(procInfoRepository.findByProcId("9")).thenReturn(null);
        when(procInfoRepository.findLatestByModelId("9")).thenReturn(null);
        when(modelRepository.selectModelKeyById(9L)).thenReturn("mk");
        ProcInfo byKey = proc("-1");
        when(procInfoRepository.findLatestByKey("mk")).thenReturn(byKey);
        when(modelRepository.selectExternalUseByModelRef("9")).thenReturn(1);
        when(modelRepository.selectByModelId("9")).thenReturn(model());

        service.getAnonApplyStep("9");

        assertThat(byKey.getModelid()).isEqualTo("9");
    }

    @Test
    @DisplayName("getAnonApplyStep：模型存在但从未发布文案")
    void 匿名解析未发布() {
        when(procInfoRepository.findByProcId("9")).thenReturn(null);
        when(procInfoRepository.findLatestByModelId("9")).thenReturn(null);
        when(modelRepository.selectModelKeyById(9L)).thenReturn("mk");
        when(procInfoRepository.findLatestByKey("mk")).thenReturn(null);
        assertThatThrownBy(() -> service.getAnonApplyStep("9"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("该流程尚未发布，无法外部发起");
    }

    @Test
    @DisplayName("getAnonApplyStep：哨兵 modelid=-1 归一化为优先模型主键，查不到拒绝")
    void 匿名解析哨兵归一化() {
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("-1"));
        when(modelRepository.selectPreferredIdByModelKey("k1")).thenReturn(9L);
        when(modelRepository.selectExternalUseByModelRef("9")).thenReturn(1);
        when(modelRepository.selectByModelId("9")).thenReturn(model());
        assertThat(service.getAnonApplyStep("p1").getModelId()).isEqualTo("9");

        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("-1"));
        when(modelRepository.selectPreferredIdByModelKey("k1")).thenReturn(null);
        assertThatThrownBy(() -> service.getAnonApplyStep("p1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程模型不存在");
    }

    @Test
    @DisplayName("getAnonApplyStep：id 空拒绝、三级全落空「流程不存在」")
    void 匿名解析空与落空() {
        assertThatThrownBy(() -> service.getAnonApplyStep(" "))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程ID不能为空");
        when(procInfoRepository.findByProcId("x")).thenReturn(null);
        when(procInfoRepository.findLatestByModelId("x")).thenReturn(null);
        assertThatThrownBy(() -> service.getAnonApplyStep("x"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程不存在");
    }

    // ==================== getApplyStep ====================

    @Test
    @DisplayName("getApplyStep：流程/模型缺失文案，默认首步 start/开始，categoryId 字符串化")
    void 申请步骤组装() {
        when(procInfoRepository.findByProcId("p1")).thenReturn(null);
        assertThatThrownBy(() -> service.getApplyStep("p1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程不存在");

        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(modelRepository.selectByModelId("5")).thenReturn(null);
        assertThatThrownBy(() -> service.getApplyStep("p1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程模型不存在");

        when(modelRepository.selectByModelId("5")).thenReturn(model());
        var dto = service.getApplyStep("p1");
        assertThat(dto.getProcId()).isEqualTo("p1");
        assertThat(dto.getProcName()).isEqualTo("流程A");
        assertThat(dto.getModelId()).isEqualTo("5");
        assertThat(dto.getCategoryId()).isEqualTo("7");
        assertThat(dto.getFirstStepId()).isEqualTo("start");
        assertThat(dto.getFirstStepName()).isEqualTo("开始");
    }

    // ==================== submitForm ====================

    @Test
    @DisplayName("submitForm：apiKey/流程校验文案，businessKey 优先于 instId，状态推2，变量失败吞掉")
    void 外部提交表单() {
        ExternalStartDTO noKey = startDto();
        noKey.setApiKey("");
        assertThatThrownBy(() -> service.submitForm(noKey))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("APIKey不能为空");

        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        when(procInfoRepository.findByProcId("p1")).thenReturn(null);
        assertThatThrownBy(() -> service.submitForm(startDto()))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程不存在");

        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(instInfoRepository.findOneByBusinessKey("bk")).thenReturn(Optional.of(inst("i1", "p1")));
        ExternalStartDTO dto = startDto();
        dto.setBusinessKey("bk");
        dto.setInstId("i2");
        Map<String, Object> vars = new HashMap<>();
        vars.put("a", 1);
        dto.setVariables(vars);
        when(flowableEngineGateway.setVariable("i1", "a", 1)).thenThrow(new RuntimeException("var fail"));

        Map<String, Object> r = service.submitForm(dto);

        verify(instInfoRepository, never()).findByInstId("i2");
        verify(instInfoRepository).updateStatus("i1", 2);
        assertThat(r.get("success")).isEqualTo(true);
        assertThat(r.get("message")).isEqualTo("提交成功");
        assertThat(r.get("instId")).isEqualTo("i1");
        assertThat(r.get("procId")).isEqualTo("p1");
    }

    @Test
    @DisplayName("submitForm：实例未命中 instId=null 且不更新状态；instId 兜底查找")
    void 外部提交实例兜底() {
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(instInfoRepository.findOneByBusinessKey("bk")).thenReturn(Optional.empty());
        when(instInfoRepository.findByInstId("i2")).thenReturn(Optional.of(inst("i2", "p1")));
        ExternalStartDTO dto = startDto();
        dto.setBusinessKey("bk");
        dto.setInstId("i2");
        assertThat(service.submitForm(dto).get("instId")).isEqualTo("i2");
        verify(instInfoRepository).updateStatus("i2", 2);

        when(instInfoRepository.findByInstId("i2")).thenReturn(Optional.empty());
        Map<String, Object> r = service.submitForm(dto);
        assertThat(r.get("instId")).isNull();
        assertThat(r.get("success")).isEqualTo(true);
    }

    // ==================== queryInst 系列 ====================

    @Test
    @DisplayName("queryInst：实例不存在/未授权文案，返回键集与 statusText 口径")
    void 外部查询实例() {
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        when(instInfoRepository.findByInstId("none")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.queryInst("ak", "none"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");

        when(instInfoRepository.findByInstId("i1")).thenReturn(Optional.of(inst("i1", "p1")));
        Map<String, Object> r = service.queryInst("ak", "i1");
        assertThat(r.get("instId")).isEqualTo("i1");
        assertThat(r.get("procId")).isEqualTo("p1");
        assertThat(r.get("name")).isEqualTo("实例");
        assertThat(r.get("status")).isEqualTo(1);
        assertThat(r.get("statusText")).isEqualTo("申请");
        assertThat(r.get("starter")).isEqualTo("u1");
        assertThat(r.get("startTime")).isEqualTo(LocalDateTime.of(2026, 12, 12, 8, 0));
        assertThat(r.get("businessKey")).isEqualTo("bk");
        assertThat(r.get("businessType")).isEqualTo("bt");
        assertThat(r.get("currentStepName")).isEqualTo("步骤1");

        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config("[\"other\"]"));
        assertThatThrownBy(() -> service.queryInst("ak", "i1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("当前外部系统未授权访问该流程");
    }

    @Test
    @DisplayName("queryInstWithoutApiKey：不校验 apiKey，实例不存在文案一致")
    void 无key查询实例() {
        when(instInfoRepository.findByInstId("none")).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.queryInstWithoutApiKey("none"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程实例不存在");
        when(instInfoRepository.findByInstId("i1")).thenReturn(Optional.of(inst("i1", "p1")));
        assertThat(service.queryInstWithoutApiKey("i1").get("instId")).isEqualTo("i1");
        verifyNoInteractions(externalConfigRepository);
    }

    @Test
    @DisplayName("queryInstByBusinessKey：空/未命中返回 null，命中返回旧表单上下文键集")
    void 按业务键查询() {
        assertThat(service.queryInstByBusinessKey(" ")).isNull();
        when(instInfoRepository.findOneByBusinessKey("none")).thenReturn(Optional.empty());
        assertThat(service.queryInstByBusinessKey("none")).isNull();

        when(instInfoRepository.findOneByBusinessKey("bk")).thenReturn(Optional.of(inst("i1", "p1")));
        when(procInfoRepository.findByProcId("p1")).thenReturn(proc("5"));
        when(modelRepository.selectByModelId("5")).thenReturn(model());
        Map<String, Object> r = service.queryInstByBusinessKey("bk");
        assertThat(r.get("busNo")).isEqualTo("bk");
        assertThat(r.get("procId")).isEqualTo("p1");
        assertThat(r.get("instId")).isEqualTo("i1");
        assertThat(r.get("stepId")).isEqualTo("start");
        assertThat(r.get("stepName")).isEqualTo("开始");
        assertThat(r.get("formId")).isNull();
        assertThat(r.get("formVersion")).isEqualTo("");
        assertThat(r.get("formContent")).isEqualTo("{}");
        assertThat(r.get("token")).isEqualTo("guest-token");
    }

    @Test
    @DisplayName("queryInstList：allowedProcIds 过滤越权实例，offset=page*size")
    void 外部列表授权过滤() {
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config("p1"));
        when(instInfoRepository.findByProcIdWithPage("p1", 20, 10))
                .thenReturn(List.of(inst("i1", "p1"), inst("i2", "p2")));
        List<Map<String, Object>> r = service.queryInstList("ak", "p1", 2, 10);
        assertThat(r).hasSize(1);
        assertThat(r.get(0).get("instId")).isEqualTo("i1");
    }

    @Test
    @DisplayName("queryInstListWithoutApiKey：不做授权过滤")
    void 无key列表不过滤() {
        when(instInfoRepository.findByProcIdWithPage("p1", 0, 10))
                .thenReturn(List.of(inst("i1", "p1"), inst("i2", "p2")));
        assertThat(service.queryInstListWithoutApiKey("p1", 0, 10)).hasSize(2);
        verifyNoInteractions(externalConfigRepository);
    }

    @Test
    @DisplayName("授权解析：allowedProcIds 空不限、JSON数组/裸逗号列表均可命中")
    void 授权名单解析口径() {
        when(instInfoRepository.findByInstId("i1")).thenReturn(Optional.of(inst("i1", "p1")));
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        assertThat(service.queryInst("ak", "i1").get("instId")).isEqualTo("i1");

        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config("[\"p1\",\"p2\"]"));
        assertThat(service.queryInst("ak", "i1").get("instId")).isEqualTo("i1");

        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config("p0, p1"));
        assertThat(service.queryInst("ak", "i1").get("instId")).isEqualTo("i1");
    }

    // ==================== validateSignedRequest ====================

    private static String sha256(String content) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        for (byte b : hash) {
            sb.append(String.format("%02x", b));
        }
        return sb.toString();
    }

    @Test
    @DisplayName("validateSignedRequest：文案顺序（key→签名参数→secretKey→签名值），空签名放行")
    void 签名校验顺序与文案() throws Exception {
        assertThatThrownBy(() -> service.validateSignedRequest("", "t", "n", "s"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("APIKey不能为空");

        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        service.validateSignedRequest("ak", null, null, " ");

        assertThatThrownBy(() -> service.validateSignedRequest("ak", "", "n", "s"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("签名参数不完整");

        ExternalConfig noSecret = config(null);
        noSecret.setSecretKey(null);
        when(externalConfigRepository.findByApiKey("ak")).thenReturn(noSecret);
        assertThatThrownBy(() -> service.validateSignedRequest("ak", "t", "n", "s"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("外部系统未配置secretKey");

        when(externalConfigRepository.findByApiKey("ak")).thenReturn(config(null));
        assertThatThrownBy(() -> service.validateSignedRequest("ak", "t", "n", "wrong"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("签名校验失败");

        String sig = sha256("ak|t|n|sk");
        service.validateSignedRequest("ak", "t", "n", sig.toUpperCase());
    }
}