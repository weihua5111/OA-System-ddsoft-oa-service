package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.model.definition.ProcessDefinitionVersion;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.ProcessDefinitionPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * 流程模型仓储适配器实现
 *
 * 开发时间：2026-09-04
 * 职责：将领域模型与持久化模型互转，通过 WorkflowModelMapper 操作数据库
 */
@Component
@RequiredArgsConstructor
public class WorkflowModelRepositoryAdapter implements WorkflowModelRepository {

    private final WorkflowModelMapper workflowModelMapper;

    @Override
    public Optional<WorkflowModel> findById(Long id) {
        WorkflowModelPO po = workflowModelMapper.selectById(id);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public Optional<WorkflowModel> findByIdIncludeDeleted(Long id) {
        WorkflowModelPO po = workflowModelMapper.selectByIdIncludeDeleted(id);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public Optional<WorkflowModel> findByModelKey(String modelKey) {
        WorkflowModelPO po = workflowModelMapper.selectByModelKey(modelKey);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public Optional<WorkflowModel> findByModelKeyIncludeDeleted(String modelKey) {
        WorkflowModelPO po = workflowModelMapper.selectByModelKeyIncludeDeleted(modelKey);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public Optional<WorkflowModel> findByModelKeyAndVersion(String modelKey, Integer procVersion) {
        WorkflowModelPO po = workflowModelMapper.selectByModelKeyAndVersion(modelKey, procVersion);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public Optional<WorkflowModel> findLatestByModelKey(String modelKey) {
        WorkflowModelPO po = workflowModelMapper.selectLatestByModelKey(modelKey);
        return Optional.ofNullable(toDomain(po));
    }

    @Override
    public List<WorkflowModel> findByCategoryId(Long categoryId) {
        List<WorkflowModelPO> list = workflowModelMapper.selectByCategoryId(categoryId);
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<WorkflowModel> findAll() {
        List<WorkflowModelPO> list = workflowModelMapper.selectAll();
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public List<WorkflowModel> findPage(String keyword, Long categoryId, int offset, int limit) {
        List<WorkflowModelPO> list = workflowModelMapper.selectModelsPage(keyword, categoryId, offset, limit);
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public long countByKeywordAndCategory(String keyword, Long categoryId) {
        return workflowModelMapper.countModels(keyword, categoryId);
    }

    @Override
    public List<WorkflowModel> findDeletedList() {
        List<WorkflowModelPO> list = workflowModelMapper.selectDeletedList();
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    @Override
    public Integer findMaxProcVersionByModelKey(String modelKey) {
        return workflowModelMapper.selectMaxProcVersionByModelKey(modelKey);
    }

    @Override
    public WorkflowModel save(WorkflowModel model) {
        WorkflowModelPO po = toPO(model);
        workflowModelMapper.insert(po);
        model.setId(po.getId());
        return model;
    }

    @Override
    public WorkflowModel update(WorkflowModel model) {
        WorkflowModelPO po = toPO(model);
        workflowModelMapper.updateById(po);
        return model;
    }

    @Override
    public int updateBpmnXmlWithRev(Long id, Integer rev, String xml, String hash,
                                     String editorJson, String svg, String updateBy) {
        return workflowModelMapper.updateBpmnXmlWithRev(id, rev, xml, hash, editorJson, svg, updateBy);
    }

    /**
     * 原子抢号插入新部署版本行，返回新行主键；冲突未写行返回 null。
     *
     * <p>：主键必须从 po 读回，不能用 Mapper 的返回值。
     * 原实现直接 return {@code workflowModelMapper.insertNewVersionIfAbsent(po)}，
     * 而 Mapper 声明的是 "INSERT ... DO NOTHING RETURNING id" 返回 Long ——
     * MyBatis 对 @Insert 只返回 JDBC update count，带 RETURNING 的语句在 PgJDBC 下
     * update count 恒为 -1，于是"抢号成功"会被上层当成 id=-1 使用，
     * 造成新版本 step 配置写成 model_id='-1'、latest_version 被全量清空。
     * 详见 {@code WorkflowModelMapper#insertNewVersionIfAbsent} 的注释。
     *
     * <p>这里 id 列在 SQL 里显式取 {@code #{po.id}}，值为 null 时由 MyBatis-Plus
     * 主键填充器在绑定参数阶段写入雪花 ID，因此执行后 po.getId() 即真实主键；
     * 返回值语义改为影响行数（1=写行成功，0=唯一键冲突未写行），与原 null 判定一致。
     */
    @Override
    public Long insertNewVersionIfAbsent(WorkflowModel model) {
        WorkflowModelPO po = toPO(model);
        return workflowModelMapper.insertNewVersionIfAbsent(po) > 0 ? po.getId() : null;
    }

    @Override
    public int clearLatestVersion(String modelKey, Long exceptModelId) {
        return workflowModelMapper.clearLatestVersion(modelKey, exceptModelId);
    }

    @Override
    public int clearBpmnXmlHash(Long id) {
        return workflowModelMapper.clearBpmnXmlHash(id);
    }

    @Override
    public int logicDeleteById(Long id) {
        return workflowModelMapper.logicDeleteById(id);
    }

    @Override
    public int restoreById(Long id) {
        return workflowModelMapper.restoreById(id);
    }

    @Override
    public int deleteById(Long id) {
        return workflowModelMapper.deleteById(id);
    }

    @Override
    public Long insertReturningId(WorkflowModel model) {
        return workflowModelMapper.insertReturningId(toPO(model));
    }

    @Override
    public int updateStatus(Long modelId, String status, String operatorId) {
        return workflowModelMapper.updateStatus(modelId, status, operatorId);
    }

    @Override
    public int insertProcessDefinitionSnapshot(ProcessDefinitionVersion snapshot) {
        return workflowModelMapper.insertProcessDefinition(toProcessDefinitionPO(snapshot));
    }

    // ====================  AD-002 第四批新增（BpmnStepNameResolver 注入端口化） ====================

    /**
     * {@inheritDoc}
     * <p>Wrapper 逐字沿用迁移前 BpmnStepNameResolver.findModel 的直拼：
     * eq(model_key) + last("LIMIT 1")，无 ORDER BY；取首行，null/空列表返回 Optional.empty。
     */
    @Override
    public Optional<WorkflowModel> findFirstByModelKey(String modelKey) {
        List<WorkflowModelPO> byKey = workflowModelMapper.selectList(
                new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<WorkflowModelPO>()
                        .eq(WorkflowModelPO::getModelKey, modelKey)
                        .last("LIMIT 1"));
        return byKey == null || byKey.isEmpty()
                ? Optional.empty()
                : Optional.ofNullable(toDomain(byKey.get(0)));
    }

    /**
     * 快照领域模型转 fe_wf_process_definition 持久化对象
     * <p>
     * 逐字段手写，不用反射/BeanUtils；未在快照中赋值的列保持 null，与原
     * {@code new ProcessDefinitionPO()} 直接赋值的口径一致（insertProcessDefinition
     * 只读取列清单里的那几个属性）。
     */
    private ProcessDefinitionPO toProcessDefinitionPO(ProcessDefinitionVersion snapshot) {
        if (snapshot == null) {
            return null;
        }
        ProcessDefinitionPO po = new ProcessDefinitionPO();
        po.setId(snapshot.getId());
        po.setDefinitionId(snapshot.getDefinitionId());
        po.setDefinitionKey(snapshot.getDefinitionKey());
        po.setName(snapshot.getName());
        po.setVersion(snapshot.getVersion());
        po.setCategoryId(snapshot.getCategoryId());
        po.setDescription(snapshot.getDescription());
        po.setBpmnResourceName(snapshot.getBpmnResourceName());
        po.setDiagramResourceName(snapshot.getDiagramResourceName());
        po.setFormKey(snapshot.getFormKey());
        po.setFormType(snapshot.getFormType());
        po.setSuspensionState(snapshot.getSuspensionState());
        po.setStartableInTaskList(snapshot.getStartableInTaskList());
        po.setDeploymentTime(snapshot.getDeploymentTime());
        po.setTenantId(snapshot.getTenantId());
        po.setModelId(snapshot.getModelId());
        po.setModelKey(snapshot.getModelKey());
        po.setDeploymentId(snapshot.getDeploymentId());
        po.setBpmnXmlSnapshot(snapshot.getBpmnXmlSnapshot());
        po.setStepSettingsSnapshot(snapshot.getStepSettingsSnapshot());
        po.setStepDefinitionsSnapshot(snapshot.getStepDefinitionsSnapshot());
        po.setFormConfigsSnapshot(snapshot.getFormConfigsSnapshot());
        po.setButtonConfigsSnapshot(snapshot.getButtonConfigsSnapshot());
        po.setParticipantRulesSnapshot(snapshot.getParticipantRulesSnapshot());
        po.setTimingRulesSnapshot(snapshot.getTimingRulesSnapshot());
        po.setGuideConfigSnapshot(snapshot.getGuideConfigSnapshot());
        po.setSnapshotHash(snapshot.getSnapshotHash());
        po.setPublishedTime(snapshot.getPublishedTime());
        po.setPublishedBy(snapshot.getPublishedBy());
        po.setInstanceCount(snapshot.getInstanceCount());
        po.setCreateTime(snapshot.getCreateTime());
        po.setUpdateTime(snapshot.getUpdateTime());
        po.setCreateBy(snapshot.getCreateBy());
        po.setUpdateBy(snapshot.getUpdateBy());
        po.setDelFlag(snapshot.getDelFlag());
        return po;
    }

    /**
     * 持久化对象转领域模型
     */
    private WorkflowModel toDomain(WorkflowModelPO po) {
        if (po == null) {
            return null;
        }
        return WorkflowModel.builder()
                .id(po.getId())
                .modelKey(po.getModelKey())
                .modelName(po.getModelName())
                .version(po.getVersion())
                .procVersion(po.getProcVersion())
                .procDefinitionDbId(po.getProcDefinitionDbId())
                .procDeploymentId(po.getProcDeploymentId())
                .parentModelId(po.getParentModelId())
                .latestVersion(po.getLatestVersion())
                .isDraft(po.getIsDraft())
                .rev(po.getRev())
                .categoryId(po.getCategoryId())
                .description(po.getDescription())
                .modelEditorJson(po.getModelEditorJson())
                .bpmnXml(po.getBpmnXml())
                .bpmnXmlHash(po.getBpmnXmlHash())
                .modelSvgXml(po.getModelSvgXml())
                .formJson(po.getFormJson())
                .formType(po.getFormType())
                .status(po.getStatus())
                .delFlag(po.getDelFlag())
                .modelStepJson(po.getModelStepJson())
                .tenantId(po.getTenantId())
                .createBy(po.getCreateBy())
                .createTime(po.getCreateTime())
                .updateBy(po.getUpdateBy())
                .updateTime(po.getUpdateTime())
                .publishedBy(po.getPublishedBy())
                .publishedTime(po.getPublishedTime())
                .remark(po.getRemark())
                .introduce(po.getIntroduce())
                .cover(po.getCover())
                .preview(po.getPreview())
                .createImage(po.getCreateImage())
                .pricing(po.getPricing())
                .pricingTime(po.getPricingTime())
                .canTry(po.getCanTry())
                .externalUse(po.getExternalUse())
                .marketGroup(po.getMarketGroup())
                .industry(po.getIndustry())
                .type(po.getType())
                .shelvesMarket(po.getShelvesMarket())
                .recommend(po.getRecommend())
                .boutique(po.getBoutique())
                .selectedMark(po.getSelectedMark())
                .useMost(po.getUseMost())
                .justIn(po.getJustIn())
                .dept(po.getDept())
                .autoBeginNumber(po.getAutoBeginNumber())
                .autoNumberLength(po.getAutoNumberLength())
                .workNameExpression(po.getWorkNameExpression())
                .maxNumber(po.getMaxNumber())
                .build();
    }

    /**
     * 领域模型转持久化对象
     */
    private WorkflowModelPO toPO(WorkflowModel model) {
        if (model == null) {
            return null;
        }
        WorkflowModelPO po = new WorkflowModelPO();
        po.setId(model.getId());
        po.setModelKey(model.getModelKey());
        po.setModelName(model.getModelName());
        po.setVersion(model.getVersion());
        po.setProcVersion(model.getProcVersion());
        po.setProcDefinitionDbId(model.getProcDefinitionDbId());
        po.setProcDeploymentId(model.getProcDeploymentId());
        po.setParentModelId(model.getParentModelId());
        po.setLatestVersion(model.getLatestVersion());
        po.setIsDraft(model.getIsDraft());
        po.setRev(model.getRev());
        po.setCategoryId(model.getCategoryId());
        po.setDescription(model.getDescription());
        po.setModelEditorJson(model.getModelEditorJson());
        po.setBpmnXml(model.getBpmnXml());
        po.setBpmnXmlHash(model.getBpmnXmlHash());
        po.setModelSvgXml(model.getModelSvgXml());
        po.setFormJson(model.getFormJson());
        po.setFormType(model.getFormType());
        po.setStatus(model.getStatus());
        po.setDelFlag(model.getDelFlag());
        po.setModelStepJson(model.getModelStepJson());
        po.setTenantId(model.getTenantId());
        po.setCreateBy(model.getCreateBy());
        po.setCreateTime(model.getCreateTime());
        po.setUpdateBy(model.getUpdateBy());
        po.setUpdateTime(model.getUpdateTime());
        po.setPublishedBy(model.getPublishedBy());
        po.setPublishedTime(model.getPublishedTime());
        po.setRemark(model.getRemark());
        po.setIntroduce(model.getIntroduce());
        po.setCover(model.getCover());
        po.setPreview(model.getPreview());
        po.setCreateImage(model.getCreateImage());
        po.setPricing(model.getPricing());
        po.setPricingTime(model.getPricingTime());
        po.setCanTry(model.getCanTry());
        po.setExternalUse(model.getExternalUse());
        po.setMarketGroup(model.getMarketGroup());
        po.setIndustry(model.getIndustry());
        po.setType(model.getType());
        po.setShelvesMarket(model.getShelvesMarket());
        po.setRecommend(model.getRecommend());
        po.setBoutique(model.getBoutique());
        po.setSelectedMark(model.getSelectedMark());
        po.setUseMost(model.getUseMost());
        po.setJustIn(model.getJustIn());
        po.setDept(model.getDept());
        po.setAutoBeginNumber(model.getAutoBeginNumber());
        po.setAutoNumberLength(model.getAutoNumberLength());
        po.setWorkNameExpression(model.getWorkNameExpression());
        po.setMaxNumber(model.getMaxNumber());
        return po;
    }

    // ==================== AD-002 第五批新增（ProcessDefinitionApplicationService 注入端口化，薄委托） ====================

    /** {@inheritDoc} 三参原样转交自定义 SQL，返回值不做加工。 */
    @Override
    public long countDraftModels(String keyword, Long categoryId, Collection<String> excludeKeys) {
        return workflowModelMapper.countDraftModels(keyword, categoryId, excludeKeys);
    }

    /** {@inheritDoc} 五参原样转交自定义 SQL（过滤/排序/分页由 Mapper 承载），逐字段转换。 */
    @Override
    public List<WorkflowModel> findDraftModelsPage(String keyword, Long categoryId, Collection<String> excludeKeys,
                                                   int offset, int limit) {
        List<WorkflowModelPO> poList = workflowModelMapper.selectDraftModelsPage(keyword, categoryId, excludeKeys, offset, limit);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} 自定义 SQL 原样转发（含软删行，ORDER BY latest_version/proc_version/id DESC）。 */
    @Override
    public List<WorkflowModel> findByModelKeyIncludeDeletedBatch(Collection<String> modelKeys) {
        List<WorkflowModelPO> poList = workflowModelMapper.selectByModelKeyIncludeDeletedBatch(modelKeys);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }

    /** {@inheritDoc} BaseMapper.selectBatchIds 按主键批量查原样转交，逐字段转换。 */
    @Override
    public List<WorkflowModel> findByIds(Collection<Long> ids) {
        List<WorkflowModelPO> poList = workflowModelMapper.selectBatchIds(ids);
        if (poList == null) {
            return List.of();
        }
        return poList.stream()
                .map(this::toDomain)
                .collect(Collectors.toList());
    }
    // ==================== AD-002 第八批新增（TaskNextStep/ProcessAdvanced/Model 注入端口化，薄委托） ====================

    /** {@inheritDoc} selectAllModels 自定义 SQL 原样转交（无 LIMIT），逐字段转换。 */
    @Override
    public List<WorkflowModel> findAllModels() {
        List<WorkflowModelPO> list = workflowModelMapper.selectAllModels();
        return list.stream().map(this::toDomain).collect(Collectors.toList());
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，无配置返回 null，不做空串兜底。 */
    @Override
    public String findFlowKbSet(String modelId) {
        return workflowModelMapper.getFlowKbSet(modelId);
    }

    /** {@inheritDoc} 自定义 SQL 原样转交，影响行数不做加工。 */
    @Override
    public int updateFlowKbSet(String modelId, String kbSet) {
        return workflowModelMapper.updateFlowKbSet(modelId, kbSet);
    }

    /** {@inheritDoc} 五参原样转交 XML SQL，返回值不做加工。 */
    @Override
    public int saveWorkNameExpression(String modelId, Integer autoBeginNumber, Integer autoNumberLength,
                                      String workNameExpression, int maxNumber) {
        return workflowModelMapper.saveWorkNameExpression(modelId, autoBeginNumber, autoNumberLength,
                workNameExpression, maxNumber);
    }

    /** {@inheritDoc} 两参原样转交定向更新 SQL（只落 external_use + update_time）。 */
    @Override
    public int updateModelExternalUse(Long modelId, String externalUse) {
        return workflowModelMapper.updateModelExternalUse(modelId, externalUse);
    }
}
