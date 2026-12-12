package org.flowengine.workflow.application.workflow.service;

import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.security.utils.SecurityUtils;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.EngineDeployedDefinition;
import org.flowengine.workflow.domain.model.definition.Model;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.ModelRepository;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.junit.jupiter.api.BeforeEach;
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
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ObjectNode;

import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * FlowableModelEditorService 行为锁定（AD-002 第九批端口化前置安全网）。
 *
 * <p>锁住编辑器 JSON 读形状、保存条件赋值、发布部署参数位与
 * syncVersionAfterDeploy 的版本比较/清位顺序/失败吞掉语义。
 * 写授权另有 {@link FlowableModelEditorServiceWriteAuthTest} 钉死。
 * 端口化只允许换注入类型，不允许改这些锁点。
 *
 * <p>第九批端口化后 mock 类型同步改为 domain 端口/网关/域投影
 * （引擎部署链与最新定义查询的锁点转由网关适配器契约测试承接），
 * 应用层断言与锁点未改。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@DisplayName("FlowableModelEditorService 行为锁定（第九批）")
class FlowableModelEditorServiceBehaviorLockTest {

    private static final String MODEL_ID = "2065121192495153153";
    private static final long MODEL_ID_LONG = 2065121192495153153L;
    private static final String XML = "<definitions/>";

    @Mock
    private ModelRepository modelRepository;
    @Mock
    private ProcInfoRepository procInfoRepository;
    @Mock
    private WorkflowModelRepository workflowModelRepository;
    @Mock
    private FlowableEngineGateway flowableEngineGateway;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private FlowableModelEditorService service;

    @BeforeEach
    void setUp() {
        service = new FlowableModelEditorService(
                modelRepository, objectMapper, flowableEngineGateway, procInfoRepository, workflowModelRepository);
    }

    private static Model model(String editorJson) {
        Model po = new Model();
        po.setId(MODEL_ID_LONG);
        po.setName("财务报销");
        po.setKey("finance");
        po.setDescription("描述");
        po.setCategoryId(7L);
        po.setCreator("sys_user:7");
        po.setModelEditorJson(editorJson);
        return po;
    }

    private void stubDeploySuccess(String category) {
        when(flowableEngineGateway.deployEditorResource(
                "财务报销", "finance", category, MODEL_ID + ".bpmn20.xml", XML))
                .thenReturn("dep-1");
        when(flowableEngineGateway.findLatestDefinitionByDeploymentId("dep-1"))
                .thenReturn(new EngineDeployedDefinition("finance", 3));
    }

    // ==================== getModelEditorJson ====================

    @Test
    @DisplayName("getModelEditorJson：模型不存在文案带 id")
    void 编辑器读取模型缺失() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(null);
        assertThatThrownBy(() -> service.getModelEditorJson(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型不存在: " + MODEL_ID);
    }

    @Test
    @DisplayName("getModelEditorJson：返回形状 modelId/name/key/description/model 子树")
    void 编辑器读取形状() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model("{\"a\":1}"));
        ObjectNode node = service.getModelEditorJson(MODEL_ID);
        assertThat(node.get("modelId").asString()).isEqualTo(MODEL_ID);
        assertThat(node.get("name").asString()).isEqualTo("财务报销");
        assertThat(node.get("key").asString()).isEqualTo("finance");
        assertThat(node.get("description").asString()).isEqualTo("描述");
        assertThat(node.get("model").get("a").asInt()).isEqualTo(1);
    }

    @Test
    @DisplayName("getModelEditorJson：editorJson 非法时不抛异常、不带 model 字段")
    void 编辑器读取非法json() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model("{bad"));
        ObjectNode node = service.getModelEditorJson(MODEL_ID);
        assertThat(node.has("model")).isFalse();
        assertThat(node.get("name").asString()).isEqualTo("财务报销");
    }

    // ==================== saveModelEditorJsonPut ====================

    @Test
    @DisplayName("saveModelEditorJsonPut：模型缺失原样上抛（不包「保存模型失败」）")
    void put保存模型缺失() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(null);
        assertThatThrownBy(() -> service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型不存在: " + MODEL_ID);
    }

    @Test
    @DisplayName("saveModelEditorJsonPut：非创建人拒绝且不写库")
    void put保存非创建人拒绝() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model("{}"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(8L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1)))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("无权操作该模型");
            verify(modelRepository, never()).updateById(any(Model.class));
        }
    }

    @Test
    @DisplayName("saveModelEditorJsonPut：创建人保存仅改 editorJson 列")
    void put保存创建人成功() {
        Model po = model("{}");
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(po);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1));
            ArgumentCaptor<Model> cap = ArgumentCaptor.forClass(Model.class);
            verify(modelRepository).updateById(cap.capture());
            assertThat(cap.getValue().getModelEditorJson()).isEqualTo("{\"a\":1}");
            assertThat(cap.getValue().getName()).isEqualTo("财务报销");
        }
    }

    @Test
    @DisplayName("saveModelEditorJsonPut：非业务异常包「保存模型失败: 原因」且保留 cause")
    void put保存异常包装() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model("{}"));
        when(modelRepository.updateById(any(Model.class))).thenThrow(new RuntimeException("db down"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> service.saveModelEditorJsonPut(MODEL_ID, Map.of("a", 1)))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("保存模型失败: db down")
                    .hasCauseInstanceOf(RuntimeException.class);
        }
    }

    // ==================== saveModelEditorJsonPost ====================

    @Test
    @DisplayName("saveModelEditorJsonPost：条件赋值（null/空串不覆盖，description 空串覆盖）与成功信封")
    void post保存条件赋值() {
        Model po = model("{\"old\":true}");
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(po);
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            ObjectNode result = service.saveModelEditorJsonPost(MODEL_ID, null, "", null, "");
            assertThat(result.get("status").asString()).isEqualTo("success");
            assertThat(result.get("message").asString()).isEqualTo("模型已保存到本地存储");
            ArgumentCaptor<Model> cap = ArgumentCaptor.forClass(Model.class);
            verify(modelRepository).updateById(cap.capture());
            assertThat(cap.getValue().getModelEditorJson()).isEqualTo("{\"old\":true}");
            assertThat(cap.getValue().getName()).isEqualTo("财务报销");
            assertThat(cap.getValue().getKey()).isEqualTo("finance");
            assertThat(cap.getValue().getDescription()).isEmpty();
        }
    }

    // ==================== publishModel ====================

    @Test
    @DisplayName("publishModel：editorJson 空拒绝文案")
    void 发布空json拒绝() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model(""));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> service.publishModel(MODEL_ID))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("模型编辑器JSON为空，无法发布");
        }
    }

    @Test
    @DisplayName("publishModel：部署参数位（name/key/category/资源名）与双表版本同步、清位在更新前")
    void 发布成功与版本同步() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model(XML));
        stubDeploySuccess("7");
        ProcInfo procInfo = new ProcInfo();
        procInfo.setVersion(1);
        procInfo.setProcVersion(1);
        when(procInfoRepository.findLatestByKey("finance")).thenReturn(procInfo);
        WorkflowModel modelPo = new WorkflowModel();
        modelPo.setId(MODEL_ID_LONG);
        modelPo.setModelKey("finance");
        modelPo.setVersion(2);
        modelPo.setProcVersion(2);
        when(workflowModelRepository.findById(MODEL_ID_LONG)).thenReturn(Optional.of(modelPo));
        when(workflowModelRepository.clearLatestVersion("finance", MODEL_ID_LONG)).thenReturn(1);

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            ObjectNode result = service.publishModel(MODEL_ID);
            assertThat(result.get("status").asString()).isEqualTo("success");
            assertThat(result.get("message").asString()).isEqualTo("模型发布成功");
        }

        verify(flowableEngineGateway).deployEditorResource(
                "财务报销", "finance", "7", MODEL_ID + ".bpmn20.xml", XML);
        ArgumentCaptor<ProcInfo> procCap = ArgumentCaptor.forClass(ProcInfo.class);
        verify(procInfoRepository).updateById(procCap.capture());
        assertThat(procCap.getValue().getVersion()).isEqualTo(3);
        assertThat(procCap.getValue().getProcVersion()).isEqualTo(3);

        InOrder order = inOrder(workflowModelRepository);
        order.verify(workflowModelRepository).clearLatestVersion("finance", MODEL_ID_LONG);
        ArgumentCaptor<WorkflowModel> modelCap = ArgumentCaptor.forClass(WorkflowModel.class);
        order.verify(workflowModelRepository).update(modelCap.capture());
        assertThat(modelCap.getValue().getVersion()).isEqualTo(3);
        assertThat(modelCap.getValue().getProcVersion()).isEqualTo(3);
        assertThat(modelCap.getValue().getLatestVersion()).isTrue();
    }

    @Test
    @DisplayName("publishModel：cateid 为 null 时 category 空串")
    void 发布cateid空形态() {
        Model po = model(XML);
        po.setCategoryId(null);
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(po);
        stubDeploySuccess("");
        when(procInfoRepository.findLatestByKey("finance")).thenReturn(null);
        when(workflowModelRepository.findById(MODEL_ID_LONG)).thenReturn(Optional.empty());

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThat(service.publishModel(MODEL_ID).get("status").asString()).isEqualTo("success");
        }
        verify(flowableEngineGateway).deployEditorResource(
                "财务报销", "finance", "", MODEL_ID + ".bpmn20.xml", XML);
        verify(procInfoRepository, never()).updateById(any(ProcInfo.class));
        verify(workflowModelRepository, never()).update(any(WorkflowModel.class));
    }

    @Test
    @DisplayName("publishModel：部署异常包「发布模型失败: 原因」")
    void 发布部署异常包装() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model(XML));
        when(flowableEngineGateway.deployEditorResource(
                "财务报销", "finance", "7", MODEL_ID + ".bpmn20.xml", XML))
                .thenThrow(new RuntimeException("deploy fail"));
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThatThrownBy(() -> service.publishModel(MODEL_ID))
                    .isInstanceOf(WorkflowBusinessException.class)
                    .hasMessage("发布模型失败: deploy fail");
        }
    }

    @Test
    @DisplayName("syncVersion：版本不落后则两表都不写")
    void 版本同步不落后不写() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model(XML));
        stubDeploySuccess("7");
        ProcInfo procInfo = new ProcInfo();
        procInfo.setVersion(3);
        when(procInfoRepository.findLatestByKey("finance")).thenReturn(procInfo);
        WorkflowModel modelPo = new WorkflowModel();
        modelPo.setId(MODEL_ID_LONG);
        modelPo.setModelKey("finance");
        modelPo.setVersion(5);
        when(workflowModelRepository.findById(MODEL_ID_LONG)).thenReturn(Optional.of(modelPo));

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            service.publishModel(MODEL_ID);
        }
        verify(procInfoRepository, never()).updateById(any(ProcInfo.class));
        verify(workflowModelRepository, never()).clearLatestVersion(any(), any());
        verify(workflowModelRepository, never()).update(any(WorkflowModel.class));
    }

    @Test
    @DisplayName("syncVersion：Flowable 查不到最新部署时不同步任何表")
    void 版本同步无部署跳过() {
        when(modelRepository.selectByModelId(MODEL_ID)).thenReturn(model(XML));
        when(flowableEngineGateway.deployEditorResource(
                "财务报销", "finance", "7", MODEL_ID + ".bpmn20.xml", XML))
                .thenReturn("dep-1");
        when(flowableEngineGateway.findLatestDefinitionByDeploymentId("dep-1")).thenReturn(null);

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            assertThat(service.publishModel(MODEL_ID).get("status").asString()).isEqualTo("success");
        }
        verifyNoInteractions(procInfoRepository, workflowModelRepository);
    }

    @Test
    @DisplayName("syncVersion：modelId 非数字时跳过模型表同步，proc_info 仍同步")
    void 版本同步非数字modelId() {
        String nonNumericId = "finance-model";
        Model po = model(XML);
        when(modelRepository.selectByModelId(nonNumericId)).thenReturn(po);
        when(flowableEngineGateway.deployEditorResource(
                "财务报销", "finance", "7", nonNumericId + ".bpmn20.xml", XML))
                .thenReturn("dep-1");
        when(flowableEngineGateway.findLatestDefinitionByDeploymentId("dep-1"))
                .thenReturn(new EngineDeployedDefinition("finance", 3));
        ProcInfo procInfo = new ProcInfo();
        procInfo.setVersion(1);
        when(procInfoRepository.findLatestByKey("finance")).thenReturn(procInfo);

        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<SecurityUtils> security = mockStatic(SecurityUtils.class)) {
            login.when(LoginHelper::getUserId).thenReturn(7L);
            security.when(SecurityUtils::isAdmin).thenReturn(false);
            service.publishModel(nonNumericId);
        }
        verify(procInfoRepository).updateById(any(ProcInfo.class));
        verifyNoInteractions(workflowModelRepository);
    }
}