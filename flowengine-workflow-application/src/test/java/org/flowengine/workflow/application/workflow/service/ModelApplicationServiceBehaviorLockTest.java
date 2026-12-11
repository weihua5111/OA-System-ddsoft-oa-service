package org.flowengine.workflow.application.workflow.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.workflow.application.model.FlowModelApplicationService;
import org.flowengine.workflow.application.workflow.dto.ModelCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ModelUpdateDTO;
import org.flowengine.workflow.application.workflow.vo.WorkflowModelVO;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.user.SysDept;
import org.flowengine.workflow.domain.model.user.SysUser;
import org.flowengine.workflow.domain.repository.AttachmentRepository;
import org.flowengine.workflow.domain.repository.BootSettingsRepository;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.DraftRepository;
import org.flowengine.workflow.domain.repository.FlowButtonConfigRepository;
import org.flowengine.workflow.domain.repository.FlowLedgerColumnRepository;
import org.flowengine.workflow.domain.repository.FlowLedgerConfigRepository;
import org.flowengine.workflow.domain.repository.ForwardRecordRepository;
import org.flowengine.workflow.domain.repository.HistoricTaskRepository;
import org.flowengine.workflow.domain.repository.InstBackRepository;
import org.flowengine.workflow.domain.repository.InstCcRepository;
import org.flowengine.workflow.domain.repository.InstHoldUpRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.repository.InstRelatedDataRepository;
import org.flowengine.workflow.domain.repository.InstStepQueryRepository;
import org.flowengine.workflow.domain.repository.InstinfoUeditorStampRepository;
import org.flowengine.workflow.domain.repository.ModelOpLogRepository;
import org.flowengine.workflow.domain.repository.OaStepRepository;
import org.flowengine.workflow.domain.repository.OaVStepRepository;
import org.flowengine.workflow.domain.repository.ProcFavoriteRepository;
import org.flowengine.workflow.domain.repository.ProcInfoRepository;
import org.flowengine.workflow.domain.repository.ProcOpinionRepository;
import org.flowengine.workflow.domain.repository.ProcTaskRepository;
import org.flowengine.workflow.domain.repository.ProcessAuthorityRepository;
import org.flowengine.workflow.domain.repository.ProcessOperateLogRepository;
import org.flowengine.workflow.domain.repository.SignalLogRepository;
import org.flowengine.workflow.domain.repository.StepDefinitionRepository;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.flowengine.workflow.domain.repository.WfFavoriteRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeNotifyRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.domain.repository.WfUrgeRecordRepository;
import org.flowengine.workflow.domain.repository.WorkflowBadgeRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.service.WorkflowErrorCode;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * {@link ModelApplicationService} 行为锁定测试（AD-002 第八批端口化先行）。
 *
 * <p>端口化前锁住现状：创建模型自动 key/latestVersion/业务默认值与 clearLatestVersion 条件、
 * 更新模型本体 null-skip 与业务字段全量覆盖（含清空）、updateBy/updateTime 显式补记、
 * 软删缓存失效与 delFlag/updateTime、外部使用定向更新、按 key/按 id 删除的运行实例校验文案差异、
 * 列表/分页补充字段、看板设置缓存读写穿与解析降级、应用配置 0 行失败与事务后写缓存、
 * 工作名称表达式 maxNumber 恒 0、实例配置 0 行失败、统计三计数口径、
 * 彻底删除 30 步级联顺序逐字、getModelSteps 异常冒泡。
 * 端口化只允许替换注入类型，断言不得改动。
 * 第八批端口化后：mock 类型已换为 domain 端口，断言与端口化前逐字一致。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("ModelApplicationService 行为锁定")
@Tag("dev")
class ModelApplicationServiceBehaviorLockTest {

    private static final String MODEL_KEY = "leaveProcess";
    private static final Long MODEL_ID = 5L;

    @Mock
    private FlowableEngineGateway flowableEngineGateway;
    @Mock
    private FlowModelApplicationService flowModelApplicationService;
    @Mock
    private CategoryRepository categoryRepository;
    @Mock
    private InstInfoRepository instInfoRepository;
    @Mock
    private ProcInfoRepository procInfoRepository;
    @Mock
    private StepSettingRepository stepSettingLegacyRepository;
    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();
    @Mock
    private AppConfigCache appConfigCache;
    @Mock
    private OaStepRepository oaStepRepository;
    @Mock
    private OaVStepRepository oaVStepRepository;
    @Mock
    private WfFavoriteRepository wfFavoriteRepository;
    @Mock
    private ProcFavoriteRepository procFavoriteRepository;
    @Mock
    private InstCcRepository instCcRepository;
    @Mock
    private ProcOpinionRepository procOpinionRepository;
    @Mock
    private AttachmentRepository attachmentRepository;
    @Mock
    private InstStepQueryRepository instStepQueryRepository;
    @Mock
    private StepSignUserRepository stepSignUserRepository;
    @Mock
    private TempSignUserRepository tempSignUserRepository;
    @Mock
    private ForwardRecordRepository forwardRecordRepository;
    @Mock
    private HistoricTaskRepository historicTaskRepository;
    @Mock
    private ProcTaskRepository procTaskRepository;
    @Mock
    private WfSubscribeRepository wfSubscribeRepository;
    @Mock
    private WfSubscribeNotifyRepository wfSubscribeNotifyRepository;
    @Mock
    private InstRelatedDataRepository instRelatedDataRepository;
    @Mock
    private InstinfoUeditorStampRepository instinfoUeditorStampRepository;
    @Mock
    private InstHoldUpRepository instHoldUpRepository;
    @Mock
    private InstBackRepository instBackRepository;
    @Mock
    private WfUrgeRecordRepository wfUrgeRecordRepository;
    @Mock
    private DraftRepository draftRepository;
    @Mock
    private BootSettingsRepository bootSettingsRepository;
    @Mock
    private FlowButtonConfigRepository flowButtonConfigRepository;
    @Mock
    private FlowLedgerConfigRepository flowLedgerConfigRepository;
    @Mock
    private FlowLedgerColumnRepository flowLedgerColumnRepository;
    @Mock
    private ModelOpLogRepository modelOpLogRepository;
    @Mock
    private ProcessOperateLogRepository processOperateLogRepository;
    @Mock
    private SignalLogRepository signalLogRepository;
    @Mock
    private WorkflowBadgeRepository workflowBadgeRepository;
    @Mock
    private ProcessAuthorityRepository processAuthorityRepository;
    @Mock
    private StepDefinitionRepository stepDefinitionRepository;
    @Mock
    private SysDeptRepository sysDeptRepository;
    @Mock
    private SysUserRepository sysUserRepository;
    @Mock
    private WorkflowModelRepository workflowModelRepository;

    @InjectMocks
    private ModelApplicationService service;

    private static WorkflowModel modelPo(Long id, String modelKey) {
        WorkflowModel po = new WorkflowModel();
        po.setId(id);
        po.setModelKey(modelKey);
        po.setModelName("请假流程");
        po.setVersion(1);
        po.setProcVersion(2);
        po.setStatus("draft");
        po.setDelFlag(0);
        po.setDescription("描述");
        po.setCategoryId(9L);
        po.setCreateBy("1001");
        po.setDept("100,200");
        po.setCreateTime(LocalDateTime.of(2026, 12, 1, 10, 0));
        return po;
    }

    // ==================== 创建 ====================

    @Test
    @DisplayName("创建模型: key 与名称为空时文案逐字")
    void 创建模型_key与名称校验() {
        assertThatThrownBy(() -> service.createModel("名称", " ", "描述", "分类"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型Key不能为空");
        assertThatThrownBy(() -> service.createModel(" ", "key", "描述", "分类"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型名称不能为空");
    }

    @Test
    @DisplayName("创建模型: 自动 key 时 latestVersion 置真、业务默认值补 0、不清旧版本行")
    void 创建模型_自动key_默认值与不降级旧行() {
        ModelCreateDTO dto = new ModelCreateDTO();
        dto.setModelName("请假流程");
        dto.setModelEditorJson("<xml/>");
        dto.setFormJson("{}");
        dto.setFormType("design");
        doAnswer(inv -> {
            WorkflowModel po = inv.getArgument(0);
            po.setId(55L);
            return po;
        }).when(workflowModelRepository).save(any(WorkflowModel.class));

        WorkflowModelVO vo = service.createModel(dto, "1001");

        ArgumentCaptor<WorkflowModel> captor = ArgumentCaptor.forClass(WorkflowModel.class);
        verify(workflowModelRepository).save(captor.capture());
        WorkflowModel inserted = captor.getValue();
        assertThat(inserted.getModelKey()).startsWith("model_");
        assertThat(inserted.getVersion()).isEqualTo(1);
        assertThat(inserted.getStatus()).isEqualTo("draft");
        assertThat(inserted.getDelFlag()).isEqualTo(0);
        assertThat(inserted.getLatestVersion()).isTrue();
        assertThat(inserted.getModelEditorJson()).isEqualTo("<xml/>");
        assertThat(inserted.getFormJson()).isEqualTo("{}");
        assertThat(inserted.getFormType()).isEqualTo("design");
        assertThat(inserted.getPricingTime()).isEqualTo("0");
        assertThat(inserted.getExternalUse()).isEqualTo(0);
        assertThat(inserted.getShelvesMarket()).isEqualTo("0");
        assertThat(inserted.getRecommend()).isEqualTo("0");
        assertThat(inserted.getBoutique()).isEqualTo("0");
        assertThat(inserted.getSelectedMark()).isEqualTo("0");
        assertThat(inserted.getUseMost()).isEqualTo("0");
        assertThat(inserted.getJustIn()).isEqualTo("0");
        assertThat(inserted.getCreateBy()).isEqualTo("1001");
        verify(workflowModelRepository, never()).clearLatestVersion(anyString(), anyLong());
        assertThat(vo.getId()).isEqualTo("55");
        assertThat(vo.getName()).isEqualTo("请假流程");
    }

    @Test
    @DisplayName("创建模型: 显式 key 时降级同 key 旧版本行且业务字段映射")
    void 创建模型_显式key_降级旧行() {
        ModelCreateDTO dto = new ModelCreateDTO();
        dto.setModelKey(MODEL_KEY);
        dto.setModelName("请假流程");
        dto.setCategoryId(9L);
        dto.setPricing(new BigDecimal("12.50"));
        dto.setCanTry(7);
        doAnswer(inv -> {
            WorkflowModel po = inv.getArgument(0);
            po.setId(55L);
            return po;
        }).when(workflowModelRepository).save(any(WorkflowModel.class));

        service.createModel(dto, "1001");

        ArgumentCaptor<WorkflowModel> captor = ArgumentCaptor.forClass(WorkflowModel.class);
        verify(workflowModelRepository).save(captor.capture());
        assertThat(captor.getValue().getModelKey()).isEqualTo(MODEL_KEY);
        assertThat(captor.getValue().getCategoryId()).isEqualTo(9L);
        assertThat(captor.getValue().getPricing()).isEqualByComparingTo("12.50");
        assertThat(captor.getValue().getCanTry()).isEqualTo(7);
        verify(workflowModelRepository).clearLatestVersion(MODEL_KEY, 55L);
    }

    // ==================== 更新 ====================

    @Test
    @DisplayName("更新模型: 不存在时文案逐字")
    void 更新模型_不存在_文案逐字() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.updateModel(MODEL_ID, new ModelUpdateDTO(), "1001"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型不存在: " + MODEL_ID);
    }

    @Test
    @DisplayName("更新模型: 本体字段 null-skip、业务字段全量覆盖、补记操作人与时间")
    void 更新模型_nullSkip与全量覆盖() {
        WorkflowModel existing = modelPo(MODEL_ID, MODEL_KEY);
        existing.setModelEditorJson("old-xml");
        existing.setFormJson("old-form");
        existing.setFormType("old-type");
        existing.setPricing(new BigDecimal("12.50"));
        existing.setCanTry(7);
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(existing));
        ModelUpdateDTO dto = new ModelUpdateDTO();
        // 本体三字段不传 → 保持旧值；业务字段 pricing/canTry 传 null → 清空生效
        dto.setModelName("新名称");

        service.updateModel(MODEL_ID, dto, "2002");

        ArgumentCaptor<WorkflowModel> captor = ArgumentCaptor.forClass(WorkflowModel.class);
        verify(workflowModelRepository).update(captor.capture());
        WorkflowModel updated = captor.getValue();
        assertThat(updated.getModelEditorJson()).isEqualTo("old-xml");
        assertThat(updated.getFormJson()).isEqualTo("old-form");
        assertThat(updated.getFormType()).isEqualTo("old-type");
        assertThat(updated.getModelName()).isEqualTo("新名称");
        assertThat(updated.getPricing()).isNull();
        assertThat(updated.getCanTry()).isNull();
        assertThat(updated.getUpdateBy()).isEqualTo("2002");
        assertThat(updated.getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("外部使用: 参数非法/不存在文案逐字，成功走定向更新不整行回写")
    void 外部使用_校验与定向更新() {
        assertThatThrownBy(() -> service.updateModelExternalUse(null, "1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型ID不能为空");
        assertThatThrownBy(() -> service.updateModelExternalUse(MODEL_ID, "2"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("外部使用标识参数无效，仅支持 0(否) 或 1(是)");
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.updateModelExternalUse(MODEL_ID, "1"))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型不存在: " + MODEL_ID);

        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(modelPo(MODEL_ID, MODEL_KEY)));
        service.updateModelExternalUse(MODEL_ID, "1");
        verify(workflowModelRepository).updateModelExternalUse(MODEL_ID, "1");
        verify(workflowModelRepository, never()).update(any(WorkflowModel.class));
    }

    // ==================== 删除 ====================

    @Test
    @DisplayName("按 key 删除: 运行中实例拒绝文案逐字（无归档提示后缀）")
    void 按key删除_运行实例拒绝文案() {
        when(instInfoRepository.countActiveByModelKey(MODEL_KEY)).thenReturn(2L);

        assertThatThrownBy(() -> service.deleteModel(MODEL_KEY, false))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("该流程还有 2 个运行中实例，禁止删除。");
        verify(workflowModelRepository, never()).update(any(WorkflowModel.class));
    }

    @Test
    @DisplayName("按 key 删除: 软删置 delFlag 与 updateTime 且先失效缓存")
    void 按key删除_软删与缓存失效() {
        when(instInfoRepository.countActiveByModelKey(MODEL_KEY)).thenReturn(0L);
        when(instInfoRepository.countHistoricalByModelKey(MODEL_KEY)).thenReturn(3L);
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.of(modelPo(9L, MODEL_KEY)));

        service.deleteModel(MODEL_KEY, false);

        InOrder order = inOrder(appConfigCache, workflowModelRepository);
        order.verify(appConfigCache).invalidate("9");
        ArgumentCaptor<WorkflowModel> captor = ArgumentCaptor.forClass(WorkflowModel.class);
        order.verify(workflowModelRepository).update(captor.capture());
        assertThat(captor.getValue().getDelFlag()).isEqualTo(1);
        assertThat(captor.getValue().getUpdateTime()).isNotNull();
    }

    @Test
    @DisplayName("按 key 删除: force 跳过运行实例校验")
    void 按key删除_force跳过校验() {
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.of(modelPo(9L, MODEL_KEY)));

        service.deleteModel(MODEL_KEY, true);

        verify(instInfoRepository, never()).countActiveByModelKey(anyString());
        verify(workflowModelRepository).update(any(WorkflowModel.class));
    }

    @Test
    @DisplayName("按 id 删除: 运行中实例拒绝文案带归档/强制删除提示")
    void 按id删除_运行实例拒绝文案() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(modelPo(MODEL_ID, MODEL_KEY)));
        when(instInfoRepository.countActiveByModelKey(MODEL_KEY)).thenReturn(2L);

        assertThatThrownBy(() -> service.deleteModel(MODEL_ID, false))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("该流程还有 2 个运行中实例，禁止删除。可选择「归档」或「强制删除」。");
    }

    @Test
    @DisplayName("按 id 删除: 不存在时文案逐字且缓存已先失效")
    void 按id删除_不存在_文案逐字() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteModel(MODEL_ID, false))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型不存在: " + MODEL_ID);
        verify(appConfigCache).invalidate(String.valueOf(MODEL_ID));
    }

    // ==================== 查询 ====================

    @Test
    @DisplayName("模型列表: 分类过滤与全量两条路径")
    void 模型列表_分类与全量() {
        when(workflowModelRepository.findByCategoryId(9L)).thenReturn(List.of(modelPo(MODEL_ID, MODEL_KEY)));
        when(workflowModelRepository.findAllModels()).thenReturn(List.of(modelPo(MODEL_ID, MODEL_KEY)));

        assertThat(service.getModels("9")).hasSize(1);
        assertThat(service.getModels(null)).hasSize(1);
        verify(workflowModelRepository).findByCategoryId(9L);
        verify(workflowModelRepository).findAllModels();
    }

    @Test
    @DisplayName("模型分页: 补充分类名/创建人名/部门名/creatime 格式")
    void 模型分页_补充字段() {
        WorkflowModel po = modelPo(MODEL_ID, MODEL_KEY);
        when(workflowModelRepository.findPage("请假", 9L, 0, 10)).thenReturn(List.of(po));
        when(workflowModelRepository.countByKeywordAndCategory("请假", 9L)).thenReturn(1L);
        Category category = new Category();
        category.setCategoryName("行政类");
        when(categoryRepository.findById(9L)).thenReturn(Optional.of(category));
        SysUser user = new SysUser();
        user.setUserName("zhangsan");
        when(sysUserRepository.findByUserId(1001L)).thenReturn(user);
        SysDept dept = new SysDept();
        dept.setDeptName("研发部");
        when(sysDeptRepository.findByDeptIds(List.of(100L, 200L))).thenReturn(List.of(dept));

        org.flowengine.common.result.PageResult<WorkflowModelVO> page =
                service.getModelsPage("请假", "9", 1, 10);

        assertThat(page.getTotal()).isEqualTo(1L);
        WorkflowModelVO vo = page.getList().get(0);
        assertThat(vo.getCatename()).isEqualTo("行政类");
        assertThat(vo.getCreatorName()).isEqualTo("zhangsan");
        assertThat(vo.getDeptName()).isEqualTo("研发部");
        assertThat(vo.getCreatime()).isEqualTo("2026-12-01 10:00:00");
    }

    @Test
    @DisplayName("模型详情: 按 id/按 key 不存在文案逐字")
    void 模型详情_不存在文案() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getModel(MODEL_ID))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型不存在: " + MODEL_ID);
        when(workflowModelRepository.findByModelKey(MODEL_KEY)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.getModelByKey(MODEL_KEY))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("模型不存在: " + MODEL_KEY);
    }

    @Test
    @DisplayName("发布模型: 存在性校验后委托部署服务")
    void 发布模型_委托部署() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(modelPo(MODEL_ID, MODEL_KEY)));
        when(flowModelApplicationService.deploy(MODEL_ID)).thenReturn("deployed");

        assertThat(service.publishModel(MODEL_ID)).isEqualTo("deployed");
        verify(flowModelApplicationService).deploy(MODEL_ID);
    }

    @Test
    @DisplayName("流程统计: 总数/已部署/草稿三计数")
    void 流程统计_三计数() {
        WorkflowModel published = modelPo(1L, "a");
        published.setStatus("published");
        when(workflowModelRepository.findAllModels())
                .thenReturn(List.of(published, modelPo(2L, "b"), modelPo(3L, "c")));

        Map<String, Object> result = service.countFlow("1001", "100");

        assertThat(result.get("totalCount")).isEqualTo(3L);
        assertThat(result.get("deployedCount")).isEqualTo(1L);
        assertThat(result.get("draftCount")).isEqualTo(2L);
    }

    @Test
    @DisplayName("按分类统计: 未挂分类归 default 桶")
    void 按分类统计_default桶() {
        WorkflowModel noCategory = modelPo(3L, "c");
        noCategory.setCategoryId(null);
        when(workflowModelRepository.findAllModels())
                .thenReturn(List.of(modelPo(1L, "a"), modelPo(2L, "b"), noCategory));

        List<Map<String, Object>> result = service.countFlowByType("1001", "100");

        assertThat(result).hasSize(2);
        Map<String, Long> byCategory = new HashMap<>();
        for (Map<String, Object> item : result) {
            byCategory.put((String) item.get("categoryId"), (Long) item.get("count"));
        }
        assertThat(byCategory.get("9")).isEqualTo(2L);
        assertThat(byCategory.get("default")).isEqualTo(1L);
    }

    @Test
    @DisplayName("流程设置: 模型存在时透传字段，不存在时默认值口径")
    void 流程设置_存在与默认() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(modelPo(MODEL_ID, MODEL_KEY)));
        when(appConfigCache.get("5")).thenReturn(Optional.of(""));

        Map<String, Object> found = service.getFlowSet("5", "1001");
        assertThat(found.get("modelId")).isEqualTo(MODEL_ID);
        assertThat(found.get("modelName")).isEqualTo("请假流程");
        assertThat(found.get("modelKey")).isEqualTo(MODEL_KEY);
        assertThat(found.get("version")).isEqualTo(1);
        assertThat(found.get("status")).isEqualTo("draft");
        assertThat(found.get("description")).isEqualTo("描述");
        assertThat(found.get("stepSettings")).isEqualTo(List.of());

        when(workflowModelRepository.findById(6L)).thenReturn(Optional.empty());
        Map<String, Object> missing = service.getFlowSet("6", "1001");
        assertThat(missing.get("modelId")).isEqualTo("6");
        assertThat(missing.get("modelName")).isEqualTo("");
        assertThat(missing.get("modelKey")).isEqualTo("");
        assertThat(missing.get("version")).isEqualTo(1);
        assertThat(missing.get("status")).isEqualTo(0);
    }

    @Test
    @DisplayName("按 ProcId 查实例: 空参文案逐字、未命中返回 null、命中透传 instId")
    void 按ProcId查实例_三态() {
        assertThatThrownBy(() -> service.getProcInstById(" "))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程ID不能为空");
        when(instInfoRepository.findByInstId("none")).thenReturn(Optional.empty());
        assertThat(service.getProcInstById("none")).isNull();
        InstInfo po = new InstInfo();
        po.setInstId("inst-001");
        when(instInfoRepository.findByInstId("inst-001")).thenReturn(Optional.of(po));
        assertThat(service.getProcInstById("inst-001").getInstId()).isEqualTo("inst-001");
    }

    // ==================== 看板/应用配置 ====================

    @Test
    @DisplayName("看板设置: 缓存未命中时查库写穿并覆盖默认配置")
    void 看板设置_查库写穿与覆盖() {
        when(appConfigCache.get("5")).thenReturn(Optional.empty());
        when(workflowModelRepository.findFlowKbSet("5")).thenReturn("{\"option\":true}");

        Map<String, Object> kbSet = service.getkbSet("5");

        verify(appConfigCache).put("5", "{\"option\":true}");
        assertThat(kbSet.get("option")).isEqualTo(true);
        assertThat(kbSet.get("statisticsFlag")).isEqualTo(false);
        assertThat(kbSet.get("statistics")).isEqualTo(List.of());
        assertThat(kbSet.get("tabStep")).isEqualTo(Map.of("tabStepIdList", List.of()));
        assertThat(kbSet.get("listStep")).isEqualTo(Map.of("listStepIdList", List.of()));
    }

    @Test
    @DisplayName("看板设置: 脏 JSON 解析失败降级默认配置")
    void 看板设置_脏JSON降级() {
        when(appConfigCache.get("5")).thenReturn(Optional.of("{bad json"));

        Map<String, Object> kbSet = service.getkbSet("5");

        assertThat(kbSet.get("option")).isEqualTo(false);
    }

    @Test
    @DisplayName("应用配置: 0 行时失败文案逐字且不写缓存")
    void 应用配置_零行失败文案() {
        when(workflowModelRepository.updateFlowKbSet(eq("5"), anyString())).thenReturn(0);

        assertThatThrownBy(() -> service.saveModelKbSet("5", Map.of("option", true)))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("流程不存在或已删除，无法保存应用配置");
        verify(appConfigCache, never()).put(anyString(), anyString());
    }

    @Test
    @DisplayName("应用配置: 无事务同步时保存成功后立即写穿缓存")
    void 应用配置_成功立即写穿() {
        when(workflowModelRepository.updateFlowKbSet(eq("5"), anyString())).thenReturn(1);

        service.saveModelKbSet("5", Map.of("option", true));

        ArgumentCaptor<String> jsonCaptor = ArgumentCaptor.forClass(String.class);
        verify(appConfigCache).put(eq("5"), jsonCaptor.capture());
        assertThat(jsonCaptor.getValue()).contains("\"option\":true");
    }

    @Test
    @DisplayName("工作名称表达式: maxNumber 恒 0 且五参透传")
    void 工作名称表达式_maxNumber恒0() {
        WorkflowModel po = modelPo(MODEL_ID, MODEL_KEY);
        po.setAutoBeginNumber(100);
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(po));
        Map<String, Object> params = new HashMap<>();
        params.put("processId", "5");
        params.put("autoBeginNumber", 200);
        params.put("autoNumberLength", 6);
        params.put("workNameExpression", "expr");

        service.saveWorkNameExpression(params);

        verify(workflowModelRepository).saveWorkNameExpression("5", 200, 6, "expr", 0);
    }

    @Test
    @DisplayName("实例配置: 0 行时抛 FLOW_NOT_EXIST，空 procId 抛 FLOW_ID_NULL")
    void 实例配置_失败口径() {
        Map<String, Object> blank = new HashMap<>();
        blank.put("procid", " ");
        assertThatThrownBy(() -> service.updateProcInstConfig(blank))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage(WorkflowErrorCode.FLOW_ID_NULL.getMessage());

        Map<String, Object> config = new HashMap<>();
        config.put("procid", "p1");
        config.put("startFlowAppButton", 1);
        config.put("isDisplay", 0);
        config.put("flowAppButton", "a");
        config.put("customButton", "b");
        config.put("headPosition", "top");
        config.put("upAndDownSpacing", "2");
        config.put("originalAngle", "90");
        when(procInfoRepository.updateProcInstConfig("p1", 1, 0, "a", "b", "top", "2", "90")).thenReturn(0);
        assertThatThrownBy(() -> service.updateProcInstConfig(config))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage(WorkflowErrorCode.FLOW_NOT_EXIST.getMessage());

        when(procInfoRepository.updateProcInstConfig("p1", 1, 0, "a", "b", "top", "2", "90")).thenReturn(1);
        service.updateProcInstConfig(config);
        verify(procInfoRepository, org.mockito.Mockito.times(2))
                .updateProcInstConfig("p1", 1, 0, "a", "b", "top", "2", "90");
    }

    @Test
    @DisplayName("看板统计: 三计数口径与异常降级文案前缀")
    void 看板统计_三计数与异常降级() {
        when(instInfoRepository.countNotDeleted()).thenReturn(5L);
        when(instInfoRepository.countNotDeletedByStatus(1)).thenReturn(2L);
        when(instInfoRepository.countNotDeletedByStatus(2)).thenReturn(3L);

        Object result = service.getKbSet("5");

        @SuppressWarnings("unchecked")
        Map<String, Object> kbSet = (Map<String, Object>) result;
        assertThat(kbSet.get("success")).isEqualTo(true);
        assertThat(kbSet.get("totalCount")).isEqualTo(5L);
        assertThat(kbSet.get("runningCount")).isEqualTo(2L);
        assertThat(kbSet.get("completedCount")).isEqualTo(3L);
        assertThat(kbSet.get("modelid")).isEqualTo("5");

        when(instInfoRepository.countNotDeleted()).thenThrow(new RuntimeException("boom"));
        @SuppressWarnings("unchecked")
        Map<String, Object> failed = (Map<String, Object>) service.getKbSet("5");
        assertThat(failed.get("success")).isEqualTo(false);
        assertThat(failed.get("message")).isEqualTo("获取看板统计数据失败: boom");
    }

    @Test
    @DisplayName("实例数量统计: 空 flowId 返回零、异常吞掉返回零")
    void 实例数量统计_空参与异常() {
        Map<String, Integer> blank = service.getCountFlow(" ", "2026-12");
        assertThat(blank.get("total")).isEqualTo(0);
        assertThat(blank.get("running")).isEqualTo(0);
        assertThat(blank.get("completed")).isEqualTo(0);

        when(instInfoRepository.countNotDeleted()).thenReturn(5L);
        when(instInfoRepository.countNotDeletedByStatus(1)).thenReturn(2L);
        when(instInfoRepository.countNotDeletedByStatus(2)).thenReturn(3L);
        Map<String, Integer> counts = service.getCountFlow("f1", "2026-12");
        assertThat(counts.get("total")).isEqualTo(5);
        assertThat(counts.get("running")).isEqualTo(2);
        assertThat(counts.get("completed")).isEqualTo(3);

        when(instInfoRepository.countNotDeleted()).thenThrow(new RuntimeException("boom"));
        Map<String, Integer> failed = service.getCountFlowByType("g1", "1001");
        assertThat(failed.get("total")).isEqualTo(0);
        assertThat(failed.get("running")).isEqualTo(0);
        assertThat(failed.get("completed")).isEqualTo(0);
    }

    // ==================== 彻底删除 ====================

    @Test
    @DisplayName("彻底删除: 30 步级联顺序与参数逐字")
    void 彻底删除_级联顺序逐字() {
        WorkflowModel po = modelPo(MODEL_ID, MODEL_KEY);
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(po));
        ProcInfo procInfo = new ProcInfo();
        procInfo.setProcId("proc-1");
        procInfo.setDeployid("dep-1");
        when(procInfoRepository.findAllByModelKey(MODEL_KEY)).thenReturn(List.of(procInfo));
        when(instInfoRepository.listInstIdsByProcKey(MODEL_KEY)).thenReturn(List.of("inst-1"));
        when(workflowModelRepository.findMaxProcVersionByModelKey(MODEL_KEY)).thenReturn(2);

        service.authenticDeleteModel("5");

        InOrder o = inOrder(appConfigCache, workflowModelRepository, procInfoRepository, flowableEngineGateway,
                attachmentRepository, procTaskRepository, signalLogRepository, workflowBadgeRepository,
                instInfoRepository, instCcRepository, procOpinionRepository, instStepQueryRepository,
                stepSignUserRepository, tempSignUserRepository, forwardRecordRepository, historicTaskRepository,
                wfSubscribeRepository, wfSubscribeNotifyRepository, instRelatedDataRepository,
                instinfoUeditorStampRepository, instHoldUpRepository, instBackRepository, wfUrgeRecordRepository,
                stepDefinitionRepository, stepSettingLegacyRepository, oaStepRepository, oaVStepRepository,
                flowLedgerConfigRepository, flowLedgerColumnRepository, bootSettingsRepository,
                flowButtonConfigRepository, wfFavoriteRepository, procFavoriteRepository,
                processAuthorityRepository, draftRepository, modelOpLogRepository, processOperateLogRepository);
        o.verify(appConfigCache).invalidate("5");
        o.verify(procInfoRepository).findAllByModelKey(MODEL_KEY);
        o.verify(flowableEngineGateway).cleanHistoricDataByDeploymentId("dep-1");
        o.verify(flowableEngineGateway).deleteDeployment("dep-1");
        o.verify(attachmentRepository).deleteByProcKey(MODEL_KEY);
        o.verify(procTaskRepository).deleteByProcKey(MODEL_KEY);
        o.verify(signalLogRepository).deleteByProcDefKey(MODEL_KEY);
        o.verify(workflowBadgeRepository).deleteByProcId("proc-1");
        o.verify(instInfoRepository).listInstIdsByProcKey(MODEL_KEY);
        o.verify(instCcRepository).deleteByInstId("inst-1");
        o.verify(procOpinionRepository).deleteByInstId("inst-1");
        o.verify(attachmentRepository).deleteByInstId("inst-1");
        o.verify(instStepQueryRepository).deleteByInstId("inst-1");
        o.verify(stepSignUserRepository).deleteByInstId("inst-1");
        o.verify(tempSignUserRepository).deleteByInstId("inst-1");
        o.verify(forwardRecordRepository).deleteByInstId("inst-1");
        o.verify(historicTaskRepository).deleteByInstId("inst-1");
        o.verify(wfSubscribeRepository).deleteByInstId("inst-1");
        o.verify(wfSubscribeNotifyRepository).deleteByInstId("inst-1");
        o.verify(instRelatedDataRepository).deleteByInstId("inst-1");
        o.verify(instinfoUeditorStampRepository).deleteByInstId("inst-1");
        o.verify(instHoldUpRepository).deleteByInstId("inst-1");
        o.verify(instBackRepository).deleteByInstId("inst-1");
        o.verify(wfUrgeRecordRepository).deleteByInstId("inst-1");
        o.verify(instInfoRepository).physicalDeleteByProcKey(MODEL_KEY);
        o.verify(procInfoRepository).deleteByModelKey(MODEL_KEY);
        o.verify(stepDefinitionRepository).deletePhysicallyByDefinitionId("proc-1");
        o.verify(workflowModelRepository).findMaxProcVersionByModelKey(MODEL_KEY);
        o.verify(stepSettingLegacyRepository).hardDeleteByModelId("5");
        o.verify(oaStepRepository).deletePhysicallyByModelId("5");
        o.verify(oaVStepRepository).deleteByModelId("5");
        o.verify(flowLedgerConfigRepository).deleteByFlowId(MODEL_KEY);
        o.verify(flowLedgerColumnRepository).deleteByFlowId(MODEL_KEY);
        o.verify(bootSettingsRepository).deleteByDefinitionId("proc-1");
        o.verify(flowButtonConfigRepository).deletePhysicallyByDefinitionId("proc-1");
        o.verify(wfFavoriteRepository).deleteByProcKey(MODEL_KEY);
        o.verify(procFavoriteRepository).deleteByProcKey(MODEL_KEY);
        o.verify(wfSubscribeRepository).deleteByProcKey(MODEL_KEY);
        o.verify(processAuthorityRepository).deletePhysicallyByFlowId(MODEL_KEY);
        o.verify(draftRepository).deleteByProcKey(MODEL_KEY);
        o.verify(modelOpLogRepository).deleteByModelKey(MODEL_KEY);
        o.verify(processOperateLogRepository).deleteByProcKey(MODEL_KEY);
        o.verify(workflowModelRepository).deleteById(MODEL_ID);
    }

    @Test
    @DisplayName("彻底删除: 非数字 id 与不存在时 IllegalArgumentException 文案逐字")
    void 彻底删除_参数校验文案() {
        assertThatThrownBy(() -> service.authenticDeleteModel(" "))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型ID不能为空");
        assertThatThrownBy(() -> service.authenticDeleteModel("abc"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("模型ID格式错误: abc");
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.authenticDeleteModel("5"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("流程模型不存在: 5");
    }

    // ==================== getModelSteps ====================

    @Test
    @DisplayName("模型步骤: BPMN 解析步骤且无配置时 stepSet 为 {}")
    void 模型步骤_BPMN解析与默认stepSet() {
        WorkflowModel po = modelPo(MODEL_ID, MODEL_KEY);
        po.setBpmnXml("<definitions><bpmn:userTask id=\"Activity_1\" name=\"审批\"/></definitions>");
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(po));
        when(stepSettingLegacyRepository.listByModelVersionAndStepIds(eq("5"), eq(2), anyList()))
                .thenReturn(List.of());

        Map<String, Object> result = service.getModelSteps("5", true);

        @SuppressWarnings("unchecked")
        List<Map<String, String>> steps = (List<Map<String, String>>) result.get("steps");
        assertThat(steps).hasSize(1);
        assertThat(steps.get(0).get("key")).isEqualTo("Activity_1");
        assertThat(steps.get(0).get("label")).isEqualTo("审批");
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> stepSets = (List<Map<String, Object>>) result.get("stepSets");
        assertThat(stepSets).hasSize(1);
        assertThat(stepSets.get(0).get("stepId")).isEqualTo("Activity_1");
        assertThat(stepSets.get(0).get("stepSet")).isEqualTo("{}");
        assertThat(stepSets.get(0).get("procId")).isEqualTo("5");
        assertThat(stepSets.get(0).get("version")).isEqualTo(1);
    }

    @Test
    @DisplayName("模型步骤: includeStepSets=false 时不返回 stepSets 键")
    void 模型步骤_不含配置快照() {
        WorkflowModel po = modelPo(MODEL_ID, MODEL_KEY);
        po.setBpmnXml("<definitions><bpmn:userTask id=\"Activity_1\" name=\"审批\"/></definitions>");
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.of(po));

        Map<String, Object> result = service.getModelSteps("5", false);

        assertThat(result).containsKey("steps");
        assertThat(result).doesNotContainKey("stepSets");
        verify(stepSettingLegacyRepository, never()).listByModelVersionAndStepIds(anyString(), anyInt(), anyList());
    }

    @Test
    @DisplayName("模型步骤: 读取失败冒泡为业务异常且文案带根因")
    void 模型步骤_异常冒泡() {
        when(workflowModelRepository.findById(MODEL_ID)).thenThrow(new RuntimeException("db down"));

        assertThatThrownBy(() -> service.getModelSteps("5", true))
                .isInstanceOf(WorkflowBusinessException.class)
                .hasMessage("获取模型步骤失败: db down");
    }

    @Test
    @DisplayName("模型步骤: 模型不存在时返回空步骤集")
    void 模型步骤_模型不存在_空集() {
        when(workflowModelRepository.findById(MODEL_ID)).thenReturn(Optional.empty());

        Map<String, Object> result = service.getModelSteps("5", true);

        assertThat(result.get("steps")).isEqualTo(List.of());
        assertThat(result.get("stepSets")).isEqualTo(List.of());
    }
}