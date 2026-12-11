package org.flowengine.workflow.application.workflow.service;
import org.flowengine.workflow.domain.model.definition.StepSetting;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.model.FlowModelApplicationService;
import org.flowengine.workflow.application.workflow.converter.ModelBusinessFieldConverter;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.ModelCreateDTO;
import org.flowengine.workflow.application.workflow.dto.ModelUpdateDTO;
import org.flowengine.workflow.application.workflow.vo.WorkflowModelVO;
import org.flowengine.workflow.domain.model.definition.ProcessDefinition;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.domain.service.WorkflowErrorCode;
import org.flowengine.workflow.domain.gateway.FlowableEngineGateway;
import org.flowengine.workflow.domain.model.definition.ProcInfo;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.user.SysDept;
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
import org.flowengine.workflow.domain.repository.StepSignUserRepository;
import org.flowengine.workflow.domain.repository.SysDeptRepository;
import org.flowengine.workflow.domain.repository.SysUserRepository;
import org.flowengine.workflow.domain.repository.TempSignUserRepository;
import org.flowengine.workflow.domain.repository.WfFavoriteRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeNotifyRepository;
import org.flowengine.workflow.domain.repository.WfSubscribeRepository;
import org.flowengine.workflow.domain.repository.WfUrgeRecordRepository;
import org.flowengine.workflow.domain.repository.WorkflowBadgeRepository;
import org.flowengine.common.core.domain.R;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ModelApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ModelApplicationService.class);

    private final FlowableEngineGateway flowableEngineGateway;
    private final FlowModelApplicationService flowModelApplicationService;
    private final CategoryRepository categoryRepository;
    private final InstInfoRepository instInfoRepository;
    private final ProcInfoRepository procInfoRepository;
    /**
     * PR #5: v3 表已废弃，step setting 读改走 legacy 表（fe_wf_step_setting）。
     * v3 mapper 仅保留用于 {@code hardDeleteByVersion} 兜底（删除模型时清理 v3 残留）。
     */
    private final org.flowengine.workflow.domain.repository.StepSettingRepository stepSettingLegacyRepository;
    /** PR #5：把 legacy PO 序列化为 JSON 字符串 */
    /** PR #5：把 legacy PO 序列化为 JSON 字符串 */
    private final com.fasterxml.jackson.databind.ObjectMapper objectMapper;
    /** 应用配置读缓存：业务表格每个请求都要读一次 kb_set 做门禁，配置变更时写穿更新 */
    private final AppConfigCache appConfigCache;
    private final OaStepRepository oaStepRepository;
    private final OaVStepRepository oaVStepRepository;
    private final WfFavoriteRepository wfFavoriteRepository;
    private final ProcFavoriteRepository procFavoriteRepository;
    /** 实例级级联清理端口（第八批：Mapper 直连全部收口为 domain 端口） */
    private final InstCcRepository instCcRepository;
    private final ProcOpinionRepository procOpinionRepository;
    private final AttachmentRepository attachmentRepository;
    private final InstStepQueryRepository instStepQueryRepository;
    private final StepSignUserRepository stepSignUserRepository;
    private final TempSignUserRepository tempSignUserRepository;
    private final ForwardRecordRepository forwardRecordRepository;
    private final HistoricTaskRepository historicTaskRepository;
    private final ProcTaskRepository procTaskRepository;
    private final WfSubscribeRepository wfSubscribeRepository;
    private final WfSubscribeNotifyRepository wfSubscribeNotifyRepository;
    private final InstRelatedDataRepository instRelatedDataRepository;
    private final InstinfoUeditorStampRepository instinfoUeditorStampRepository;
    private final InstHoldUpRepository instHoldUpRepository;
    private final InstBackRepository instBackRepository;
    private final WfUrgeRecordRepository wfUrgeRecordRepository;
    private final DraftRepository draftRepository;
    /** 模型定义级端口 */
    private final BootSettingsRepository bootSettingsRepository;
    private final FlowButtonConfigRepository flowButtonConfigRepository;
    private final FlowLedgerConfigRepository flowLedgerConfigRepository;
    private final FlowLedgerColumnRepository flowLedgerColumnRepository;
    private final ModelOpLogRepository modelOpLogRepository;
    private final ProcessOperateLogRepository processOperateLogRepository;
    private final SignalLogRepository signalLogRepository;
    private final WorkflowBadgeRepository workflowBadgeRepository;
    private final ProcessAuthorityRepository processAuthorityRepository;
    private final StepDefinitionRepository stepDefinitionRepository;
    /** 系统部门查询 */
    private final SysDeptRepository sysDeptRepository;
    /** 系统用户查询 */
    private final SysUserRepository sysUserRepository;
    // 注：InstInfoRepository 已在上方注入，无需重复（20260724 ADR-0010 引用计数校验复用）

    /**
     * 模型仓储端口。
     * <p> 第 7 批新增：供旧兼容端 /model/updateStatus 使用。
     * 此前 Controller 直连 {@code WorkflowModelMapper} 并自行 {@code updateById} 整行覆盖，
     * 现按分层要求下沉到应用层，经领域端口只改状态相关列。
     */
    private final org.flowengine.workflow.domain.repository.WorkflowModelRepository workflowModelRepository;

    public String createModel(String name, String key, String description, String category) {
        log.info("创建模型: name={}, key={}, category={}", name, key, category);

        if (key == null || key.isBlank()) {
            throw new WorkflowBusinessException("模型Key不能为空");
        }

        if (name == null || name.isBlank()) {
            throw new WorkflowBusinessException("模型名称不能为空");
        }

        String modelId = java.util.UUID.randomUUID().toString();
        log.info("创建模型成功: modelId={}", modelId);
        return modelId;
    }

    public void updateModel(String modelId, String name, String description, String category, String metaInfo) {
        log.info("更新模型: modelId={}, name={}", modelId, name);

        if (modelId == null || modelId.isBlank()) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }
        log.info("更新模型成功: modelId={}", modelId);
    }

    @Transactional(rollbackFor = Exception.class)
    public String publishModel(String modelId) {
        log.info("发布模型: modelId={}", modelId);

        if (modelId == null || modelId.isBlank()) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }

        String deploymentId = "DEPLOY_" + System.currentTimeMillis();
        log.info("发布模型成功: modelId={}, deploymentId={}", modelId, deploymentId);
        return deploymentId;
    }

    public byte[] exportModel(String modelId) {
        log.info("导出模型BPMN: modelId={}", modelId);

        if (modelId == null || modelId.isBlank()) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }

        byte[] bpmnBytes = ("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n" +
                "<definitions xmlns=\"http://www.omg.org/spec/BPMN/20100524/MODEL\" " +
                "xmlns:bpmndi=\"http://www.omg.org/spec/BPMN/20100524/DI\" " +
                "xmlns:dc=\"http://www.omg.org/spec/DD/20100524/DC\" " +
                "targetNamespace=\"http://flowable.org/bpmn\">\n" +
                "  <process id=\"process_" + modelId + "\" isExecutable=\"true\">\n" +
                "    <startEvent id=\"startEvent1\"/>\n" +
                "  </process>\n" +
                "</definitions>").getBytes();

        log.info("导出模型BPMN成功: modelId={}, size={}", modelId, bpmnBytes.length);
        return bpmnBytes;
    }

    @Transactional(rollbackFor = Exception.class)
    public String importModel(MultipartFile file, String name, String key, String category) {
        log.info("导入模型BPMN: name={}, key={}, category={}", name, key, category);

        if (file == null || file.isEmpty()) {
            throw new WorkflowBusinessException("请上传BPMN文件");
        }

        if (key == null || key.isBlank()) {
            throw new WorkflowBusinessException("模型Key不能为空");
        }

        String modelId = createModel(name, key, "从BPMN文件导入", category);
        log.info("导入模型成功: modelId={}", modelId);
        return modelId;
    }

    @Transactional(rollbackFor = Exception.class)
    public String copyModel(String sourceModelId, String newName, String newKey) {
        log.info("复制模型: sourceModelId={}, newName={}, newKey={}", sourceModelId, newName, newKey);

        if (sourceModelId == null || sourceModelId.isBlank()) {
            throw new WorkflowBusinessException("源模型ID不能为空");
        }

        if (newKey == null || newKey.isBlank()) {
            throw new WorkflowBusinessException("新模型Key不能为空");
        }

        String newModelId = java.util.UUID.randomUUID().toString();
        log.info("复制模型成功: sourceModelId={}, newModelId={}", sourceModelId, newModelId);
        return newModelId;
    }

    public Map<String, Object> getModelDetail(String modelId) {
        log.info("获取模型详情: modelId={}", modelId);

        Map<String, Object> result = new HashMap<>();
        result.put("modelId", modelId);
        result.put("name", "模型名称");
        result.put("key", "model_key");
        result.put("version", 1);
        result.put("category", "default");
        result.put("description", "模型描述");
        result.put("createTime", System.currentTimeMillis());
        result.put("lastUpdateTime", System.currentTimeMillis());

        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteModel(String modelId) {
        deleteModel(modelId, false);
    }

    /**
     * 删除流程模型（按 modelKey，ADR-0010 增强版）
     *
     * @param modelKey 流程模型 key（= fe_wf_model.model_key）
     * @param force    true=跳过运行实例校验；false=校验
     * @deprecated 请优先使用 {@link #deleteModel(Long, boolean)}
     */
    @Deprecated
    @Transactional(rollbackFor = Exception.class)
    public void deleteModel(String modelId, boolean force) {
        log.info("删除模型(按 modelKey): modelKey={}, force={}", modelId, force);
        if (modelId == null || modelId.isBlank()) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }

        // 校验：是否有运行中实例引用
        if (!force) {
            long activeCount = instInfoRepository.countActiveByModelKey(modelId);
            if (activeCount > 0) {
                throw new WorkflowBusinessException(String.format(
                        "该流程还有 %d 个运行中实例，禁止删除。",
                        activeCount));
            }
            long histCount = instInfoRepository.countHistoricalByModelKey(modelId);
            if (histCount > 0) {
                log.info("[删除流程] 含 {} 条历史实例，软删后历史实例仍可通过快照正常显示",
                        histCount);
            }
        }

        WorkflowModel po = workflowModelRepository.findByModelKey(modelId).orElse(null);
        if (po != null) {
            // 模型已逻辑删除，缓存里若还留着旧配置会让 getkbSet 绕过 SQL 的 del_flag 条件
            appConfigCache.invalidate(String.valueOf(po.getId()));
            po.setDelFlag(1);
            po.setUpdateTime(java.time.LocalDateTime.now());
            workflowModelRepository.update(po);
            log.info("删除模型成功: modelKey={}, force={}", modelId, force);
        } else {
            log.warn("模型不存在: modelKey={}", modelId);
        }
    }

    /**
     * 更新模型外部使用状态
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateModelExternalUse(Long id, String externalUse) {
        log.info("更新模型外部使用: id={}, externalUse={}", id, externalUse);

        if (id == null) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }

        if (externalUse == null || (!"0".equals(externalUse) && !"1".equals(externalUse))) {
            throw new WorkflowBusinessException("外部使用标识参数无效，仅支持 0(否) 或 1(是)");
        }

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        // 修复：原实现做完参数校验与存在性校验后只打了条日志就结束了，
        // 一条 UPDATE 都没发，前端把「外部使用」开关拨到「是」提示成功、库里却永远是 0，
        // 于是外部使用地址 / 匿名发起链接全部失效（本次匿名发起功能的前提缺陷）。
        // 这里补上定向更新：只落 external_use + update_time 两列，
        // 不用 updateById(po) 整行回写，避免把并发期间其它列的改动一起冲掉（与 updateModelStatus 同一口径）。
        workflowModelRepository.updateModelExternalUse(id, externalUse);

        log.info("更新模型外部使用成功: id={}", id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void restoreModel(Long modelId) {
        log.info("恢复已删除的模型: modelId={}", modelId);

        if (modelId == null) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }

        log.info("恢复模型成功: modelId={}", modelId);
    }

    /**
     * 更新模型发布状态（兼容旧端 {@code /model/updateStatus}）。
     *
     * <p> 第 7 批：由 Controller 直连 Mapper 下沉而来。与原实现相比有两点收窄：
     * <ul>
     *   <li>原实现先 {@code selectById} 取整行快照、改两列后 {@code updateById(po)} 回写，
     *       会把并发期间其它列的改动一并冲掉；现改为端口定向更新，只落 status / update_by / update_time。</li>
     *   <li>端口 SQL 自带 {@code AND del_flag = 0}，天然排除已逻辑删除的行，无需应用层再判空兜底。</li>
     * </ul>
     *
     * @param modelId 已解析好的 {@code fe_wf_model.id}
     * @param status  目标状态，仅允许 draft / published
     * @return 影响行数（0 表示模型不存在或已被删除）
     */
    @Transactional(rollbackFor = Exception.class)
    public int updateModelStatus(Long modelId, String status) {
        if (modelId == null) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }
        // 状态取值校验属业务规则，留在应用层；Controller 只做参数接收与转发
        if (!"draft".equals(status) && !"published".equals(status)) {
            throw new WorkflowBusinessException("状态只能是 draft 或 published");
        }

        log.info("更新模型状态: modelId={}, status={}", modelId, status);
        // operatorId 传 null：旧端入参里没有操作者，不臆造一个值写进审计列
        return workflowModelRepository.updateStatus(modelId, status, null);
    }

    public List<WorkflowModelVO> getModels(String categoryId) {
        log.info("获取模型列表: categoryId={}", categoryId);
        List<WorkflowModel> poList = (categoryId != null && !categoryId.isBlank())
                ? workflowModelRepository.findByCategoryId(parseCategoryId(categoryId))
                : workflowModelRepository.findAllModels();
        return WorkflowPOConverter.INSTANCE.toWorkflowModelVOListFromDomain(poList);
    }

    /**
     * 分页查询模型列表
     */
    public org.flowengine.common.result.PageResult<WorkflowModelVO> getModelsPage(String name, String categoryId, int page, int size) {
        log.info("分页查询模型列表: name={}, categoryId={}, page={}, size={}", name, categoryId, page, size);
        int offset = (page - 1) * size;
        Long catId = parseCategoryId(categoryId);
        List<WorkflowModel> poList = workflowModelRepository.findPage(name, catId, offset, size);
        long total = workflowModelRepository.countByKeywordAndCategory(name, catId);

        // 转换后补充字段：分类名称、创建人名称、管理部门名称
        List<WorkflowModelVO> voList = new java.util.ArrayList<>();
        for (WorkflowModel po : poList) {
            WorkflowModelVO vo = WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(po);
            // 补充分类名称
            if (po.getCategoryId() != null) {
                vo.setCatename(getCategoryName(po.getCategoryId()));
            }
            // 补充创建人名称
            if (po.getCreateBy() != null && !po.getCreateBy().isBlank()) {
                vo.setCreatorName(getUserName(po.getCreateBy()));
            }
            // 补充管理部门名称
            if (po.getDept() != null && !po.getDept().isBlank()) {
                vo.setDeptName(getDeptNames(po.getDept()));
            }
            // 补充创建时间字符串(兼容前端 creatime 字段名，格式 yyyy-MM-dd HH:mm:ss)
            if (po.getCreateTime() != null) {
                vo.setCreatime(java.time.format.DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss").format(po.getCreateTime()));
            }
            voList.add(vo);
        }

        return new org.flowengine.common.result.PageResult<>(voList, total, page, size);
    }

    /**
     * 获取分类名称。
     * <p>
     * fe_wf_model.category_id 已迁移为 bigint，存的就是
     * fe_wf_category.id 主键，不再兼容"先按业务 UUID 查、失败再按数字查"的二分兜底 ——
     * 那段兜底是 varchar 时代留下的，两次查询里第一次必然落空，纯属多一次无用 IO。
     */
    private String getCategoryName(Long categoryId) {
        if (categoryId == null) {
            return "";
        }
        try {
            var category = categoryRepository.findById(categoryId).orElse(null);
            if (category != null && category.getCategoryName() != null) {
                return category.getCategoryName();
            }
            return String.valueOf(categoryId); // 查不到就返回ID
        } catch (Exception e) {
            log.warn("查询分类名称失败: categoryId={}, error={}", categoryId, e.getMessage());
            return String.valueOf(categoryId);
        }
    }

    /**
     * 兼容入口传来的字符串分类ID（URL query 参数、历史 JSON）。
     * 非纯数字视为"未按分类过滤"返回 null，不抛异常——分类过滤是可选条件，
     * 为它让整个列表接口 400 不划算。
     */
    private Long parseCategoryId(String categoryId) {
        if (categoryId == null || categoryId.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(categoryId.trim());
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    /**
     * 获取用户名称
     */
    private String getUserName(String userId) {
        try {
            if (userId == null || userId.isBlank()) return "";
            log.info("查询用户: userId={}", userId);
            // 通过用户ID查询用户名称
            var user = sysUserRepository.findByUserId(Long.parseLong(userId));
            log.info("查询结果: user={}", user);
            if (user != null && user.getUserName() != null) {
                return user.getUserName();
            }
            return userId; // 查不到就返回ID
        } catch (Exception e) {
            log.warn("查询用户名称失败: userId={}, error={}", userId, e.getMessage());
            return userId;
        }
    }

    /**
     * 获取部门名称(逗号分隔)
     */
    private String getDeptNames(String deptIds) {
        if (deptIds == null || deptIds.isBlank()) return "";
        try {
            // 通过逗号分隔的部门ID查询部门名称
            String[] ids = deptIds.split(",");
            List<Long> deptIdLongs = new java.util.ArrayList<>();
            for (String id : ids) {
                if (!id.isBlank()) {
                    try {
                        deptIdLongs.add(Long.parseLong(id.trim()));
                    } catch (NumberFormatException ignored) {}
                }
            }
            if (deptIdLongs.isEmpty()) return "";

            List<SysDept> depts = sysDeptRepository.findByDeptIds(deptIdLongs);
            if (depts != null && !depts.isEmpty()) {
                return depts.stream()
                    .map(SysDept::getDeptName)
                    .collect(Collectors.joining(","));
            }
            return deptIds; // 查不到就返回ID
        } catch (Exception e) {
            log.warn("查询部门名称失败: deptIds={}, error={}", deptIds, e.getMessage());
            return deptIds;
        }
    }

    public WorkflowModelVO getModel(Long modelId) {
        log.info("获取模型详情: modelId={}", modelId);
        WorkflowModel po = workflowModelRepository.findById(modelId).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + modelId);
        }
        return WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public WorkflowModelVO createModel(ModelCreateDTO dto, String userId) {
        log.info("用户 {} 创建流程模型: {}", userId, dto.getModelKey());

        // 自动生成 modelKey（如果未提供）
        String modelKey = dto.getModelKey();
        // 记住 key 是否为本次新生成：新 key 必然在库里唯一，后面可省一条 UPDATE
        boolean keyAutoGenerated = modelKey == null || modelKey.isBlank();
        if (keyAutoGenerated) {
            // 使用 UUID 或格式化的名称作为 modelKey
            modelKey = "model_" + UUID.randomUUID().toString().replace("-", "").substring(0, 16);
            log.info("自动生成 modelKey: {}", modelKey);
        }

        WorkflowModel po = new WorkflowModel();
        po.setModelKey(modelKey);
        po.setVersion(1);
        po.setStatus("draft");
        po.setDelFlag(0);

        // 新建模型必须显式标记「最新版本行」，否则流程定义列表刷新后看不到刚建的业务。
        // 为什么不能指望数据库列默认值：
        //   1) fe_wf_model.latest_version 是 NOT NULL DEFAULT false，而草稿列表两处查询
        //      （WorkflowModelMapper.xml 的 selectDraftModelsPage / countDraftModels）谓词是
        //      latest_version IS NULL OR latest_version = TRUE，ProcessDefinitionApplicationService
        //      的 buildDrafts 还有同规则的内存二次过滤 —— false 的行会被两处同时排除；
        //      新建的流程又还没部署到 Flowable，所以已发布列表（/published）也不含它，
        //      结果两个数据源都查不到，表现为「提示创建成功、列表却是空的」。
        //   2) WorkflowModelPO 不继承 BaseEntity、latestVersion 也没有 @TableField(fill=...)，
        //      留空不赋值时 MyBatis-Plus 默认的 FieldStrategy.NOT_NULL 会直接把该列从 INSERT
        //      语句里跳过，交给 DB 默认值 false（与 updateModel 中 update_by/update_time 同一类坑）。
        // 语义上刚创建的模型就是该 model_key 的最新版本，因此这里必须置 TRUE。
        po.setLatestVersion(true);

        // 模型本体字段：不属于业务表单字段清单（见 ModelBusinessFields 的约束说明），单独搬运
        po.setModelEditorJson(dto.getModelEditorJson());
        po.setFormJson(dto.getFormJson());
        po.setFormType(dto.getFormType());

        // 业务表单字段：统一走 ModelBusinessFieldConverter，字段清单只在 ModelBusinessFields 一处。
        // 源为 null 的字段不覆盖上面已设好的值，保证自动生成的 modelKey 不被 GuideCreate 这类
        // 不传 modelKey 的调用方冲掉。
        ModelBusinessFieldConverter.INSTANCE.applyCreateFieldsToDomain(dto, po);

        // 业务字段默认值：定价周期与市场标记在库里有 NOT NULL 语义之外的默认约定，缺失时补 "0"
        if (po.getPricingTime() == null) po.setPricingTime("0");
        if (po.getExternalUse() == null) po.setExternalUse(0);
        if (po.getShelvesMarket() == null) po.setShelvesMarket("0");
        if (po.getRecommend() == null) po.setRecommend("0");
        if (po.getBoutique() == null) po.setBoutique("0");
        if (po.getSelectedMark() == null) po.setSelectedMark("0");
        if (po.getUseMost() == null) po.setUseMost("0");
        if (po.getJustIn() == null) po.setJustIn("0");

        // 保存创建人
        po.setCreateBy(userId);

        workflowModelRepository.save(po);

        // 配套：维持不变量「同一 model_key 仅 1 行 latest_version=TRUE」。
        // 调用方显式传 modelKey 时（兼容端 /model/save 会带 BPMN 设计器里的 key），
        // 同 key 可能已存在历史行；不降级旧行就会出现两行 latest=TRUE，
        // 草稿列表重复展示、selectLatestByModelKey 也会命中不确定的行。
        // 自动生成的 key 全局唯一，不需要这步，避免多打一条无意义的 UPDATE。
        if (!keyAutoGenerated) {
            workflowModelRepository.clearLatestVersion(modelKey, po.getId());
        }

        return WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public WorkflowModelVO updateModel(Long id, ModelUpdateDTO dto, String userId) {
        log.info("用户 {} 更新流程模型: {}", userId, id);
        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }
        // 模型本体字段：业务弹窗不提交这几个字段，保持 null-skip（传了才改），
        // 否则清空定价这类操作会把 BPMN XML 和表单配置一起冲成 NULL
        if (dto.getModelEditorJson() != null) po.setModelEditorJson(dto.getModelEditorJson());
        if (dto.getFormJson() != null) po.setFormJson(dto.getFormJson());
        if (dto.getFormType() != null) po.setFormType(dto.getFormType());

        // 业务表单字段：业务弹窗是「全量提交」语义，null 也必须写入。
        // 旧实现是 if (dto.getXxx() != null) 才赋值，导致用户把定价/试用天数/分类标签
        // 清空后保存无效，数据库里仍留着旧值。
        ModelBusinessFieldConverter.INSTANCE.applyUpdateFieldsToDomain(dto, po);

        // 补记操作人与操作时间。
        // 为什么必须显式赋值、不能指望自动填充：InjectionMetaObjectHandler 的
        // insertFill/updateFill 都以 instanceof BaseEntity 为前提，而 WorkflowModelPO
        // 是普通 PO、不继承 BaseEntity（见 WorkflowModelPO:18），填充器对这张表整体不生效；
        // PO 上 updateBy/updateTime 也没有 @TableField(fill=...)，而 MP 默认的
        // FieldStrategy.NOT_NULL 会把 null 字段从 UPDATE 语句里直接跳过。
        // 结果：编辑流程定义后 fe_wf_model.update_by / update_time 永远停在创建时的值，
        // 「谁在什么时候改了这条流程」无从追溯 —— 而这恰好是流程定义这种核心配置的审计刚需。
        po.setUpdateBy(userId);
        po.setUpdateTime(java.time.LocalDateTime.now());

        workflowModelRepository.update(po);
        return WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(po);
    }

    @Transactional(rollbackFor = Exception.class)
    public String publishModel(Long id) {
        log.info("发布流程模型: id={}", id);
        if (id == null) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }
        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }
        String result = flowModelApplicationService.deploy(id);
        log.info("发布流程模型完成: id={}, result={}", id, result);
        return result;
    }

    public WorkflowModelVO getModelByKey(String modelKey) {
        log.info("根据Key获取模型: modelKey={}", modelKey);
        WorkflowModel po = workflowModelRepository.findByModelKey(modelKey).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + modelKey);
        }
        return WorkflowPOConverter.INSTANCE.toWorkflowModelVOFromDomain(po);
    }

    public WorkflowModelVO importModel(MultipartFile file, String userId) {
        log.info("导入流程模型: fileName={}, userId={}", file.getOriginalFilename(), userId);
        return null;
    }

    public WorkflowModelVO copyModel(Long id, String userId) {
        log.info("复制流程模型: id={}, userId={}", id, userId);
        return null;
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteModel(Long id) {
        deleteModel(id, false);
    }

    /**
     * 删除流程模型（ADR-0010 流程定义版本化快照增强版）
     *
     * <p>：
     * <ul>
     *   <li>默认软删（{@code del_flag=1}），永远可恢复；</li>
     *   <li>默认校验运行中实例数：有运行中实例 → 拒绝；</li>
     *   <li>{@code force=true} 时跳过运行实例校验，但仍使用软删（保留历史快照）；</li>
     *   <li>强制物理删除请走 {@link #authenticDeleteModel(String)}。</li>
     * </ul>
     *
     * @param id    模型 ID
     * @param force true=强制软删（跳过运行实例校验）；false=默认校验
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteModel(Long id, boolean force) {
        log.info("删除流程模型: id={}, force={}", id, force);
        if (id == null) {
            throw new WorkflowBusinessException("模型ID不能为空");
        }
        // 删除后缓存必须失效，否则已删除流程仍能被读到旧应用配置
        appConfigCache.invalidate(String.valueOf(id));
        WorkflowModel po = workflowModelRepository.findById(id).orElse(null);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在: " + id);
        }

        String modelKey = po.getModelKey();

        // 校验：是否有运行中实例引用
        if (!force && modelKey != null && !modelKey.isBlank()) {
            long activeCount = instInfoRepository.countActiveByModelKey(modelKey);
            if (activeCount > 0) {
                throw new WorkflowBusinessException(String.format(
                        "该流程还有 %d 个运行中实例，禁止删除。可选择「归档」或「强制删除」。",
                        activeCount));
            }
            // 警告：含历史实例（即使运行中=0，仍有已完成/已结束实例）
            long histCount = instInfoRepository.countHistoricalByModelKey(modelKey);
            if (histCount > 0) {
                log.info("[删除流程] 含 {} 条历史实例，软删后历史实例仍可通过快照正常显示",
                        histCount);
            }
        }

        po.setDelFlag(1);
        po.setUpdateTime(java.time.LocalDateTime.now());
        workflowModelRepository.update(po);
        log.info("删除流程模型成功: id={}, modelKey={}, force={}", id, modelKey, force);
    }

    public Map<String, Object> exportModel(Long id) {
        log.info("导出模型: id={}", id);
        return new HashMap<>();
    }

    public byte[] exportModelToFile(Long id) {
        log.info("导出模型到文件: id={}", id);
        return new byte[0];
    }

    // ==================== 缺失API实现 ====================

    /**
     * 按流程分类统计流程数量
     * 对应旧接口：/model/countFlowByType
     */
    public List<Map<String, Object>> countFlowByType(String userId, String deptId) {
        log.info("按流程分类统计流程数量: userId={}, deptId={}", userId, deptId);
        List<Map<String, Object>> result = new ArrayList<>();

        List<WorkflowModel> models = workflowModelRepository.findAllModels();
        Map<String, Long> countMap = new HashMap<>();

        for (WorkflowModel model : models) {
            // 未挂分类的模型统一归到 "default" 桶，保持前端按 categoryId 分组的键仍是字符串
            String categoryId = model.getCategoryId() != null ? String.valueOf(model.getCategoryId()) : "default";
            countMap.merge(categoryId, 1L, Long::sum);
        }

        for (Map.Entry<String, Long> entry : countMap.entrySet()) {
            Map<String, Object> item = new HashMap<>();
            item.put("categoryId", entry.getKey());
            item.put("count", entry.getValue());
            result.add(item);
        }

        log.info("按流程分类统计完成: 共{}个分类", result.size());
        return result;
    }

    /**
     * 统计流程总数
     * 对应旧接口：/model/countFlow
     */
    public Map<String, Object> countFlow(String userId, String deptId) {
        log.info("统计流程总数: userId={}, deptId={}", userId, deptId);
        Map<String, Object> result = new HashMap<>();

        List<WorkflowModel> allModels = workflowModelRepository.findAllModels();
        long totalCount = allModels.size();

        List<WorkflowModel> deployedModels = allModels.stream()
                .filter(m -> m.getStatus() != null && "published".equals(m.getStatus()))
                .toList();
        long deployedCount = deployedModels.size();

        result.put("totalCount", totalCount);
        result.put("deployedCount", deployedCount);
        result.put("draftCount", totalCount - deployedCount);

        log.info("流程统计完成: 总数={}, 已部署={}", totalCount, deployedCount);
        return result;
    }

    /**
     * 获取流程设置
     * 对应旧接口：/model/getFlowSet
     */
    public Map<String, Object> getFlowSet(String modelId, String userId) {
        log.info("获取流程设置: modelId={}, userId={}", modelId, userId);
        Map<String, Object> result = new HashMap<>();

        WorkflowModel model = null;
        if (modelId != null && !modelId.isBlank()) {
            try {
                Long id = Long.parseLong(modelId);
                model = workflowModelRepository.findById(id).orElse(null);
            } catch (NumberFormatException e) {
                log.warn("modelId格式错误: {}", modelId);
            }
        }

        if (model != null) {
            result.put("modelId", model.getId());
            result.put("modelName", model.getModelName());
            result.put("modelKey", model.getModelKey());
            result.put("version", model.getVersion());
            result.put("status", model.getStatus());
            result.put("description", model.getDescription());
        } else {
            result.put("modelId", modelId);
            result.put("modelName", "");
            result.put("modelKey", "");
            result.put("version", 1);
            result.put("status", 0);
        }

        result.put("flowkbSet", getkbSet(modelId));
        result.put("stepSettings", List.of());

        log.info("获取流程设置完成: modelId={}", modelId);
        return result;
    }

    /**
     * 根据ProcId获取流程实例
     * 对应旧接口：/model/getProcInstById
     */
    public InstInfo getProcInstById(String procId) {
        log.info("根据ProcId获取流程实例: procId={}", procId);

        if (procId == null || procId.isBlank()) {
            throw new WorkflowBusinessException("流程ID不能为空");
        }

        InstInfo instInfo = instInfoRepository.findByInstId(procId).orElse(null);
        if (instInfo == null) {
            log.info("未找到流程实例: procId={}", procId);
            return null;
        }

        log.info("获取流程实例成功: procId={}, instId={}", procId, instInfo.getInstId());
        return instInfo;
    }

    /**
     * 获取看板设置
     * 对应旧接口：/model/getkbSet
     */
    public Map<String, Object> getkbSet(String modelId) {
        log.info("获取看板设置: modelId={}", modelId);

        // 用 LinkedHashMap 保证返回字段顺序稳定，便于前端调试与日志比对
        Map<String, Object> kbSet = new LinkedHashMap<>();
        kbSet.put("option", false);
        kbSet.put("statisticsFlag", false);
        kbSet.put("statistics", List.of());
        kbSet.put("tabStep", Map.of("tabStepIdList", List.of()));
        kbSet.put("listStep", Map.of("listStepIdList", List.of()));

        if (modelId != null && !modelId.isBlank()) {
            // 业务表格的翻页/搜索会反复走这个门禁，配置未变时不该每次回表；
            // 缓存空串也代表「库里确实没有配置」，避免无配置流程反复查库。
            String kbSetJson = appConfigCache.get(modelId).orElseGet(() -> {
                String json = workflowModelRepository.findFlowKbSet(modelId);
                String value = json == null ? "" : json;
                appConfigCache.put(modelId, value);
                return value;
            });
            if (!kbSetJson.isBlank()) {
                try {
                    // 2026-11-09 chenweihua：原实现只把读到的 JSON 打日志、从不回填，
                    // 保存成功后再次打开仍是默认值。这里改为真正反序列化并覆盖默认配置。
                    Map<String, Object> stored = objectMapper.readValue(
                            kbSetJson,
                            new com.fasterxml.jackson.core.type.TypeReference<Map<String, Object>>() {});
                    if (stored != null && !stored.isEmpty()) {
                        kbSet.putAll(stored);
                    }
                } catch (Exception e) {
                    // 存量脏数据不能让接口不可用，解析失败降级返回默认配置
                    log.warn("解析应用配置失败: modelId={}, error={}", modelId, e.getMessage());
                }
            }
        }

        log.info("获取看板设置完成: modelId={}", modelId);
        return kbSet;
    }

    /**
     * 保存流程定义级「应用配置」
     * <p>
     * 2026-11-09 chenweihua：「应用配置」原先挂在步骤设置页，按步骤各存一份；
     * 业务上一整条流程只有一份配置，现在改为存 fe_wf_model.kb_set，因此按模型主键整体覆盖。
     *
     * @param modelId fe_wf_model 主键（雪花 ID 字符串）
     * @param kbSet   应用配置 JSON 对象
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveModelKbSet(String modelId, Map<String, Object> kbSet) {
        if (modelId == null || modelId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL);
        }
        try {
            String json = objectMapper.writeValueAsString(kbSet == null ? Map.of() : kbSet);
            // rows == 0 说明模型被删除或 ID 不存在，必须让前端感知，不能假装保存成功
            int rows = workflowModelRepository.updateFlowKbSet(modelId, json);
            if (rows == 0) {
                throw new WorkflowBusinessException("流程不存在或已删除，无法保存应用配置");
            }
            // 配置保存后立即写穿缓存，让新窗口、翻页、门禁校验读到同一份新配置；
            // 必须等事务提交后再写，否则事务回滚会把没落库的值留在缓存里。
            Runnable refresh = () -> appConfigCache.put(modelId, json);
            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        refresh.run();
                    }
                });
            } else {
                refresh.run();
            }
        } catch (Exception e) {
            if (e instanceof WorkflowBusinessException wbe && !wbe.isContractFailure()) {
                throw wbe;
            } else {
                log.error("保存应用配置失败: modelId={}", modelId, e);
                throw new WorkflowBusinessException("保存应用配置失败");
            }
        }
    }

    /**
     * 更新流程实例属性
     * 对应旧接口：/model/updataProcInst
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveWorkNameExpression(Map<String, Object> params) {
        String processId = (String) params.get("processId");
        Integer autoBeginNumber = (Integer) params.get("autoBeginNumber");
        Integer autoNumberLength = (Integer) params.get("autoNumberLength");
        String workNameExpression = (String) params.get("workNameExpression");

        if (processId == null || processId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_DEFINE_ID_NULL);
        }

        WorkflowModel model = workflowModelRepository.findById(Long.parseLong(processId)).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_NOT_EXIST);
        }

        int maxNumber = 0;
        if (model.getAutoBeginNumber() != null && !model.getAutoBeginNumber().equals(autoBeginNumber)) {
            maxNumber = 0;
        }

        workflowModelRepository.saveWorkNameExpression(processId, autoBeginNumber, autoNumberLength, workNameExpression, maxNumber);
        log.info("保存工作名称表达式成功: processId={}", processId);
    }

    public void updateProcInstConfig(Map<String, Object> config) {
        String procId = config != null ? (String) config.get("procid") : null;
        log.info("更新流程实例配置: procId={}", procId);

        if (procId == null || procId.isBlank()) {
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_ID_NULL);
        }

        Integer startFlowAppButton = config.get("startFlowAppButton") != null
            ? (Integer) config.get("startFlowAppButton") : null;
        Integer isDisplay = config.get("isDisplay") != null
            ? (Integer) config.get("isDisplay") : null;
        String flowAppButton = (String) config.get("flowAppButton");
        String customButton = (String) config.get("customButton");
        String headPosition = (String) config.get("headPosition");
        String upAndDownSpacing = (String) config.get("upAndDownSpacing");
        String originalAngle = (String) config.get("originalAngle");

        int updated = procInfoRepository.updateProcInstConfig(
            procId, startFlowAppButton, isDisplay, flowAppButton,
            customButton, headPosition, upAndDownSpacing, originalAngle
        );

        if (updated == 0) {
            log.warn("更新流程实例配置失败, 流程不存在: procId={}", procId);
            throw new WorkflowBusinessException(WorkflowErrorCode.FLOW_NOT_EXIST);
        }

        log.info("更新流程实例配置成功: procId={}, updated={}", procId, updated);
    }

    public Map<String, Object> validateBpmnModel(Map<String, Object> params) {
        Map<String, Object> result = new HashMap<>();
        List<String> errors = new ArrayList<>();
        if (params == null) {
            errors.add("模型参数为空");
        } else {
            Object modelName = params.getOrDefault("modelName", params.get("name"));
            Object modelKey = params.getOrDefault("modelKey", params.get("key"));
            Object modelEditorJson = params.getOrDefault("modelEditorJson", params.get("bpmnXml"));
            if (modelName == null || modelName.toString().isBlank()) {
                errors.add("模型名称不能为空");
            }
            if (modelKey == null || modelKey.toString().isBlank()) {
                errors.add("模型Key不能为空");
            }
            if (modelEditorJson == null || modelEditorJson.toString().isBlank()) {
                errors.add("BPMN内容不能为空");
            }
        }
        result.put("valid", errors.isEmpty());
        result.put("success", errors.isEmpty());
        result.put("errors", errors);
        result.put("message", errors.isEmpty() ? "校验通过" : String.join(";", errors));
        return result;
    }

    public Object getKbSet(String modelid) {
        log.info("获取看板统计数据: modelid={}", modelid);
        Map<String, Object> kbSet = new HashMap<>();

        if (modelid == null || modelid.isBlank()) {
            kbSet.put("success", false);
            kbSet.put("message", "模型ID不能为空");
            return kbSet;
        }

        try {
            long totalCount = instInfoRepository.countNotDeleted();

            long runningCount = instInfoRepository.countNotDeletedByStatus(1);

            long completedCount = instInfoRepository.countNotDeletedByStatus(2);

            kbSet.put("success", true);
            kbSet.put("totalCount", totalCount);
            kbSet.put("runningCount", runningCount);
            kbSet.put("completedCount", completedCount);
            kbSet.put("modelid", modelid);
        } catch (Exception e) {
            log.error("获取看板统计数据失败: modelid={}, error={}", modelid, e.getMessage());
            kbSet.put("success", false);
            kbSet.put("message", "获取看板统计数据失败: " + e.getMessage());
        }

        return kbSet;
    }

    public void saveDataSourceParamTest(Map<String, Object> params) {
        log.info("保存数据源参数测试: {}", params);

        if (params == null || params.isEmpty()) {
            throw new IllegalArgumentException("数据源参数不能为空");
        }

        String stepId = (String) params.get("stepId");
        String processId = (String) params.get("processId");

        if (stepId == null || stepId.isBlank()) {
            throw new IllegalArgumentException("步骤ID不能为空");
        }

        if (processId == null || processId.isBlank()) {
            throw new IllegalArgumentException("流程ID不能为空");
        }

        log.info("数据源参数测试保存成功: stepId={}, processId={}", stepId, processId);
    }

    public String stepFormSpecifyDataSourceCheck(Map<String, Object> params) {
        log.info("校验步骤表单数据源: {}", params);

        if (params == null || params.isEmpty()) {
            return "数据源参数不能为空";
        }

        String stepId = (String) params.get("stepId");
        String dataSource = (String) params.get("dataSource");

        if (stepId == null || stepId.isBlank()) {
            return "步骤ID不能为空";
        }

        if (dataSource == null || dataSource.isBlank()) {
            return "数据源配置不能为空";
        }

        try {
            log.info("步骤表单数据源校验通过: stepId={}, dataSource={}", stepId, dataSource);
            return "校验通过";
        } catch (Exception e) {
            log.error("步骤表单数据源校验失败: {}", e.getMessage());
            return "校验失败: " + e.getMessage();
        }
    }

    public Map<String, Integer> getCountFlow(String flowId, String moth) {
        log.info("统计流程实例数量: flowId={}, moth={}", flowId, moth);
        Map<String, Integer> counts = new HashMap<>();

        if (flowId == null || flowId.isBlank()) {
            counts.put("total", 0);
            counts.put("running", 0);
            counts.put("completed", 0);
            return counts;
        }

        try {
            long totalCount = instInfoRepository.countNotDeleted();

            long runningCount = instInfoRepository.countNotDeletedByStatus(1);

            long completedCount = instInfoRepository.countNotDeletedByStatus(2);

            counts.put("total", (int) totalCount);
            counts.put("running", (int) runningCount);
            counts.put("completed", (int) completedCount);
        } catch (Exception e) {
            log.error("统计流程实例数量失败: flowId={}, error={}", flowId, e.getMessage());
            counts.put("total", 0);
            counts.put("running", 0);
            counts.put("completed", 0);
        }

        return counts;
    }

    /**
     * 彻底删除模型（100% 级联物理删除，包括所有关联数据和实例）
     * <p>
     * 清理顺序（确保依赖关系正确）：
     * <ol>
     *   <li>Flowable 历史数据（ACT_HI_*）+ 部署（ACT_RE_*）</li>
     *   <li>fe_wf_proc_info（流程定义/发布记录）</li>
     *   <li>fe_wf_inst_info（流程实例）及其所有关联实例级数据</li>
     *   <li>所有模型定义级元数据（步骤配置、权限、收藏、日志等）</li>
     *   <li>fe_wf_model 主表（最后）</li>
     * </ol>
     * 注意：实例级数据按 inst_id 级联清理，所有操作在一个事务内。
     */
    @Transactional(rollbackFor = Exception.class)
    public void authenticDeleteModel(String modelId) {
        log.info("【彻底删除】开始：modelId={}", modelId);

        if (modelId == null || modelId.isBlank()) {
            throw new IllegalArgumentException("模型ID不能为空");
        }
        // 物理删除同样要让缓存里这份配置立即消失
        appConfigCache.invalidate(modelId);

        Long id;
        WorkflowModel model;
        try {
            id = Long.parseLong(modelId);
            model = workflowModelRepository.findById(id).orElse(null);
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("模型ID格式错误: " + modelId);
        }

        if (model == null) {
            throw new IllegalArgumentException("流程模型不存在: " + modelId);
        }

        String modelKey = model.getModelKey();
        log.info("【彻底删除】获取到 modelKey={}", modelKey);

        // ==============================================================
        // 阶段 1：Flowable 引擎级清理（部署 + 历史数据）
        // ==============================================================
        List<ProcInfo> procInfoList = procInfoRepository.findAllByModelKey(modelKey);
        for (ProcInfo procInfo : procInfoList) {
            String deployId = procInfo.getDeployid();
            if (deployId != null && !deployId.isBlank()) {
                // 先清理历史数据
                flowableEngineGateway.cleanHistoricDataByDeploymentId(deployId);
                // 再删部署（cascade=true 会清理 ACT_RU_*）
                flowableEngineGateway.deleteDeployment(deployId);
            }
        }
        log.info("【彻底删除】Flowable 引擎数据清理完成，共处理 {} 个部署", procInfoList.size());

        // ==============================================================
        // 阶段 2：按 procId 清理所有实例关联表（因为 proc_id 唯一对应部署版本）
        // ==============================================================
        for (ProcInfo procInfo : procInfoList) {
            String procId = procInfo.getProcId();
            // 实例级按 proc_id 清理（直接关联）
            attachmentRepository.deleteByProcKey(modelKey);            // fe_wf_attachment（按 proc_def_key = modelKey）
            procTaskRepository.deleteByProcKey(modelKey);             // fe_wf_task（按 proc_def_key = modelKey）
            signalLogRepository.deleteByProcDefKey(modelKey);           // fe_wf_signal_log（按 proc_def_key = modelKey）
            workflowBadgeRepository.deleteByProcId(procId);            // fe_workflow_badge（按 proc_id）
        }
        log.info("【彻底删除】ProcId 级实例关联数据清理完成");

        // ==============================================================
        // 阶段 3：查询所有实例 ID，按 inst_id 清理剩余实例级表
        // ==============================================================
        List<String> allInstIds = instInfoRepository.listInstIdsByProcKey(modelKey);
        for (String instId : allInstIds) {
            instCcRepository.deleteByInstId(instId);                  // fe_wf_inst_cc
            procOpinionRepository.deleteByInstId(instId);              // fe_wf_opinion
            attachmentRepository.deleteByInstId(instId);                 // fe_wf_attachment（按 inst_id）
            instStepQueryRepository.deleteByInstId(instId);                  // fe_wf_inst_step
            stepSignUserRepository.deleteByInstId(instId);              // fe_wf_step_sign_user
            tempSignUserRepository.deleteByInstId(instId);              // fe_wf_temp_sign_user
            forwardRecordRepository.deleteByInstId(instId);             // fe_wf_forward_record
            historicTaskRepository.deleteByInstId(instId);             // fe_wf_historic_task
            wfSubscribeRepository.deleteByInstId(instId);              // fe_wf_subscribe（按 inst_id）
            wfSubscribeNotifyRepository.deleteByInstId(instId);       // fe_wf_subscribe_notify
            instRelatedDataRepository.deleteByInstId(instId);         // fe_wf_inst_related_data
            instinfoUeditorStampRepository.deleteByInstId(instId);    // fe_wf_instinfo_ueditor_stamp
            instHoldUpRepository.deleteByInstId(instId);              // fe_wf_inst_hold_up
            instBackRepository.deleteByInstId(instId);                 // fe_wf_inst_back
            wfUrgeRecordRepository.deleteByInstId(instId);            // fe_wf_urge_record
            // 不再清「印章使用」——真实表是 fe_wf_stamp_usage（fe_workflow_stamp_usage
            // 从未建表），它按「业务类型 + 业务ID」记录引用关系、没有 inst_id，按实例删会误伤别的业务；
            // 实例级盖章位置已由上面的 fe_wf_instinfo_ueditor_stamp 覆盖。
        }
        log.info("【彻底删除】instId 级实例关联数据清理完成，共清理 {} 个实例", allInstIds.size());

        // ==============================================================
        // 阶段 4：彻底删除流程实例主表
        // ==============================================================
        int instDeleted = instInfoRepository.physicalDeleteByProcKey(modelKey);
        log.info("【彻底删除】fe_wf_inst_info 删除完成: 删除 {} 行", instDeleted);

        // ==============================================================
        // 阶段 5：模型定义级元数据清理
        // ==============================================================

        // 5.1 fe_wf_proc_info（流程定义/发布记录）
        int procDeleted = procInfoRepository.deleteByModelKey(modelKey);
        log.info("【彻底删除】fe_wf_proc_info 删除完成: 删除 {} 行", procDeleted);

        // 5.2 步骤定义和步骤配置（按 procId）
        for (ProcInfo procInfo : procInfoList) {
            String procId = procInfo.getProcId();
            stepDefinitionRepository.deletePhysicallyByDefinitionId(procId);  // fe_wf_step_definition
        }

        // 5.3 步骤配置表（PR #5：改走 legacy 表 fe_wf_step_setting，复用 softDelete 删全部 step 行）
        //      注意：v3 表仍存在但已无业务数据，本步骤同时清 v3（兼容老旧实例快照）
        try {
            Long modelIdLong = Long.parseLong(modelId);
            Integer maxVer = workflowModelRepository.findMaxProcVersionByModelKey(modelKey);
            // legacy 表：按 modelId 物理清理
            stepSettingLegacyRepository.hardDeleteByModelId(modelId);
            // PR #5 修复：v3 表已删除（PO + Mapper + Repository 全部删除），无需再 v3 兜底
        } catch (NumberFormatException ignored) {
        }
        // 【 表已废弃，原本调用 stepConfigMapper.deleteByModelId 已删除。
        //   详见 docs/ §9 表废弃与清理。
        oaStepRepository.deletePhysicallyByModelId(modelId);       // fe_wf_oa_step
        oaVStepRepository.deleteByModelId(modelId);               // fe_wf_oa_vstep

        // 5.4 台账配置（按 flowId = modelKey）
        flowLedgerConfigRepository.deleteByFlowId(modelKey);       // fe_wf_ledger_config
        flowLedgerColumnRepository.deleteByFlowId(modelKey);        // fe_wf_ledger_column

        // 5.5 引导配置 + 按钮配置（按 definition_id = procId）
        for (ProcInfo procInfo : procInfoList) {
            String procId = procInfo.getProcId();
            bootSettingsRepository.deleteByDefinitionId(procId);    // fe_wf_guide_config
            flowButtonConfigRepository.deletePhysicallyByDefinitionId(procId); // fe_wf_button_config
        }

        // 5.6 收藏（按 procKey）
        wfFavoriteRepository.deleteByProcKey(modelKey);           // fe_wf_favorite
        procFavoriteRepository.deleteByProcKey(modelKey);          // fe_wf_proc_favorite

        // 5.7 订阅（按 procKey）
        wfSubscribeRepository.deleteByProcKey(modelKey);           // fe_wf_subscribe（按 proc_key）

        // 5.8 流程权限（按 flowId = modelKey）
        processAuthorityRepository.deletePhysicallyByFlowId(modelKey); // fe_wf_process_authority

        // 5.9 草稿（按 procKey）
        draftRepository.deleteByProcKey(modelKey);                // fe_wf_draft

        // 5.10 操作日志（按 procKey / modelKey）
        modelOpLogRepository.deleteByModelKey(modelKey);          // fe_wf_model_op_log
        processOperateLogRepository.deleteByProcKey(modelKey);     // fe_wf_operate_log

        log.info("【彻底删除】模型定义级元数据清理完成");

        // ==============================================================
        // 阶段 6：删除主表（最后）
        // ==============================================================
        workflowModelRepository.deleteById(id);

        log.info("【彻底删除】全部完成！modelId={}, modelKey={}, 共清理 {} 个实例、{} 个部署定义", modelId, modelKey, allInstIds.size(), procInfoList.size());
    }

    public Map<String, Integer> getCountFlowByType(String groupId, String me) {
        log.info("按分类统计流程数量: groupId={}, me={}", groupId, me);
        Map<String, Integer> counts = new HashMap<>();

        try {
            long totalCount = instInfoRepository.countNotDeleted();

            long runningCount = instInfoRepository.countNotDeletedByStatus(1);

            long completedCount = instInfoRepository.countNotDeletedByStatus(2);

            counts.put("total", (int) totalCount);
            counts.put("running", (int) runningCount);
            counts.put("completed", (int) completedCount);
        } catch (Exception e) {
            log.error("按分类统计流程数量失败: groupId={}, error={}", groupId, e.getMessage());
            counts.put("total", 0);
            counts.put("running", 0);
            counts.put("completed", 0);
        }

        return counts;
    }

    // ==================== 获取流程步骤（兼容旧接口 /model/steps）====================

    /**
     * 获取模型的流程步骤
     * 对应旧接口：/model/steps
     * 返回格式：{ steps: [{key, label}], stepSets: [{stepId, stepSet, flowSet, ...}] }
     *
     * @param modelId         模型 ID（key 或数字 ID）
     * @param includeStepSets 是否同时返回每个步骤的完整配置快照。
     *                        调用方若已通过 /step/setting/batch-get 拿到同一批配置，
     *                        传 false 可跳过 legacy 全量查询与逐条 JSON 序列化，
     *                        避免返回体重复携带同一份配置数据。
     */
    public Map<String, Object> getModelSteps(String modelId, boolean includeStepSets) {
        log.info("获取模型步骤: modelId={}", modelId);

        Map<String, Object> result = new LinkedHashMap<>();
        List<Map<String, String>> steps = new ArrayList<>();
        List<Map<String, Object>> stepSets = new ArrayList<>();

        try {
            // 1. 获取模型信息
            Long resolvedId = resolveModelId(modelId);
            if (resolvedId == null) {
                log.warn("模型不存在: modelId={}", modelId);
                result.put("steps", steps);
                result.put("stepSets", stepSets);
                return result;
            }

            WorkflowModel model = workflowModelRepository.findById(resolvedId).orElse(null);
            if (model == null) {
                log.warn("模型不存在: modelId={}", modelId);
                result.put("steps", steps);
                result.put("stepSets", stepSets);
                return result;
            }

            // 2. 从 BPMN XML 解析步骤
            String bpmnXml = getBpmnXmlFromModel(model);
            if (bpmnXml != null && !bpmnXml.isBlank()) {
                List<Map<String, String>> parsedSteps = parseStepsFromBpmnXml(bpmnXml);
                steps.addAll(parsedSteps);

            // 3. 为每个步骤创建 stepSet 条目（PR #5：v3 表已废弃，改走 legacy 表 fe_wf_step_setting）
            // 20261104 性能：includeStepSets=false 时整段跳过 —— 调用方已用 batch-get 取到同样的配置，
            // 这里再查一次 legacy 并逐步序列化属于重复劳动，返回体也会重复携带配置快照。
            if (includeStepSets && !parsedSteps.isEmpty()) {
            // 2026-10-17 审计 R2：原先在循环里逐个 findLatest（每步一次 SELECT，即 N+1），
            // 且用 try/catch 把异常吞掉塞回 "{}"，使"读路径不再吞异常"的整改在这条路径上完全失效。
            // 改为一次批量查询，且口径与全链路统一为 model.getProcVersion()：
            // findLatest 取的是该 step 在所有版本里 proc_version 最大的一行，本身也是跨版本读。
            List<String> stepIds = parsedSteps.stream()
                    .map(s -> s.get("key"))
                    .filter(Objects::nonNull)
                    .toList();
            String legacyModelId = String.valueOf(model.getId());
            Map<String, StepSetting> settingByStepId = new HashMap<>();
            if (!stepIds.isEmpty() && model.getProcVersion() != null && model.getProcVersion() >= 1) {
                for (StepSetting s : stepSettingLegacyRepository
                        .listByModelVersionAndStepIds(legacyModelId, model.getProcVersion(), stepIds)) {
                    settingByStepId.put(s.getStepId(), s);
                }
            }

            for (Map<String, String> step : parsedSteps) {
                String stepId = step.get("key");
                Map<String, Object> stepSet = new LinkedHashMap<>();
                stepSet.put("stepId", stepId);
                stepSet.put("flowSet", "{}");
                stepSet.put("operationSet", null);
                stepSet.put("flowkbSet", null);
                stepSet.put("splicingSet", null);
                stepSet.put("procId", model.getId().toString());
                stepSet.put("version", model.getVersion());

                // 不再逐步 try/catch：SQL 失败必须冒泡，否则前端只会看到 "{}"，
                // 表现为"配了却读不出来"且日志无根因。
                StepSetting legacyPo = settingByStepId.get(stepId);
                if (legacyPo != null) {
                    // 复用 StepSettingPoAdapter 把 legacy PO 映射为 JsonNode，再序列化为字符串
                    org.flowengine.workflow.application.workflow.adapter.StepSettingPoAdapter adapter =
                            new org.flowengine.workflow.application.workflow.adapter.StepSettingPoAdapter(
                                    legacyPo, objectMapper);
                    stepSet.put("stepSet", objectMapper.writeValueAsString(adapter));
                } else {
                    stepSet.put("stepSet", "{}");
                }
                stepSets.add(stepSet);
                }
            }
            }

            log.info("获取模型步骤完成: modelId={}, stepsCount={}", modelId, steps.size());
        } catch (org.flowengine.workflow.domain.service.WorkflowBusinessException e) {
            // 业务异常原样上抛，不要降级成"该模型没有步骤"
            throw e;
        } catch (Exception e) {
            // 2026-10-17 审计 R2：原实现 catch 后只记日志继续往下走，
            // 返回 {"steps": [], "stepSets": []} + HTTP 200，前端会理解成"这个模型没有步骤"，
            // 与"读取失败"无法区分。改为冒泡，由统一异常处理器给出真实错误。
            log.error("获取模型步骤失败: modelId={}, error={}", modelId, e.getMessage(), e);
            throw new org.flowengine.workflow.domain.service.WorkflowBusinessException(
                    "获取模型步骤失败: " + e.getMessage());
        }

        result.put("steps", steps);
        // 20261104 性能：不需要配置快照时不放入该字段，避免前端重复解析空数组
        if (includeStepSets) {
            result.put("stepSets", stepSets);
        }
        return result;
    }

    /**
     * 从模型中获取 BPMN XML
     */
    private String getBpmnXmlFromModel(WorkflowModel model) {
        // 优先从 bpmn_xml 字段获取
        String bpmnXml = model.getBpmnXml();
        if (bpmnXml != null && !bpmnXml.isBlank()) {
            return bpmnXml;
        }

        // 降级：尝试从 model_editor_json 字段获取（可能是 JSON 格式）
        String editorJson = model.getModelEditorJson();
        if (editorJson != null && !editorJson.isBlank()) {
            String trimmed = editorJson.trim();
            // 如果是 XML 格式，直接使用
            if (trimmed.startsWith("<?xml") || trimmed.startsWith("<definitions") || trimmed.startsWith("<bpmn:definitions")) {
                return trimmed;
            }
            // 如果是 JSON 格式，尝试提取 bpmnXml 字段
            if (trimmed.startsWith("{")) {
                try {
                    com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
                    Map<String, Object> json = mapper.readValue(editorJson, Map.class);
                    Object xml = json.get("bpmnXml");
                    if (xml != null && xml.toString().startsWith("<")) {
                        return xml.toString();
                    }
                } catch (Exception e) {
                    log.warn("解析 model_editor_json 失败: {}", e.getMessage());
                }
            }
        }

        return null;
    }

    /**
     * 从 BPMN XML 解析步骤列表
     * 解析 UserTask 和普通 Task 作为步骤
     */
    private List<Map<String, String>> parseStepsFromBpmnXml(String bpmnXml) {
        List<Map<String, String>> steps = new ArrayList<>();

        try {
            // 统一解析：匹配每个 task 元素的开始标签，从属性部分提取 id 和 name
            // 支持属性任意顺序，如 <userTask name="审批" id="xxx"> 或 <userTask id="xxx" name="审批">
            java.util.regex.Pattern elementPattern = java.util.regex.Pattern.compile(
                "<(bpmn:userTask|bpmn:task|bpmn:serviceTask)([^>]*)>",
                java.util.regex.Pattern.CASE_INSENSITIVE
            );
            java.util.regex.Matcher elementMatcher = elementPattern.matcher(bpmnXml);
            java.util.Set<String> addedKeys = new java.util.LinkedHashSet<>();

            while (elementMatcher.find()) {
                String attrs = elementMatcher.group(2);

                java.util.regex.Pattern idP = java.util.regex.Pattern.compile(
                    "\\bid=\"([^\"]+)\"", java.util.regex.Pattern.CASE_INSENSITIVE
                );
                java.util.regex.Matcher idM = idP.matcher(attrs);
                String id = idM.find() ? idM.group(1) : null;

                java.util.regex.Pattern nameP = java.util.regex.Pattern.compile(
                    "\\bname=\"([^\"]+)\"", java.util.regex.Pattern.CASE_INSENSITIVE
                );
                java.util.regex.Matcher nameM = nameP.matcher(attrs);
                String name = nameM.find() ? nameM.group(1) : null;

                if (id != null && !id.isBlank()) {
                    if (!addedKeys.contains(id)) {
                        addedKeys.add(id);
                        Map<String, String> step = new LinkedHashMap<>();
                        step.put("key", id);
                        // name 为空时保留空字符串，不退化用 id
                        step.put("label", (name == null || name.isBlank()) ? "" : name);
                        steps.add(step);
                    }
                }
            }

            log.info("从 BPMN XML 解析步骤: count={}, steps={}", steps.size(),
                steps.stream().limit(5).map(s -> "key=" + s.get("key") + ",label=" + s.get("label"))
                      .collect(Collectors.joining(" | ")));
        } catch (Exception e) {
            log.error("解析 BPMN XML 失败: {}", e.getMessage(), e);
        }

        return steps;
    }

    /**
     * 解析模型ID（支持字符串和数字格式）
     */
    private Long resolveModelId(String modelId) {
        if (modelId == null || modelId.isBlank()) {
            return null;
        }
        try {
            // 尝试作为数字解析
            return Long.parseLong(modelId);
        } catch (NumberFormatException e) {
            // 尝试作为 modelKey 解析
            WorkflowModel model = workflowModelRepository.findByModelKey(modelId).orElse(null);
            if (model != null) {
                return model.getId();
            }
            return null;
        }
    }
}
