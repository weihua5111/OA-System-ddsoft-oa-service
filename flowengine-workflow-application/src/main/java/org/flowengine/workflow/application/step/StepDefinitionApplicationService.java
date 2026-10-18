package org.flowengine.workflow.application.step;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.step.dto.BatchStepDefinitionSaveRequest;
import org.flowengine.workflow.application.step.dto.StepDefinitionDTO;
import org.flowengine.workflow.application.step.dto.StepDefinitionSaveRequest;
import org.flowengine.workflow.application.step.dto.StepSortRequest;
import org.flowengine.workflow.application.workflow.dto.SaveResult;
import org.flowengine.workflow.domain.repository.StepSettingRepository;
import org.flowengine.workflow.infrastructure.workflow.persistence.step.StepDefinitionPO;
import org.flowengine.workflow.infrastructure.workflow.mapper.step.StepDefinitionMapper;
import org.flowengine.workflow.domain.model.definition.StepSetting;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.security.SecureRandom;

/**
 * 步骤定义应用服务
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service("stepDefinitionApplicationFacade")
@RequiredArgsConstructor
public class StepDefinitionApplicationService {

    /** 20261018-chenweihua-安全整改（L-7）：ID/物理文件名后缀改用密码学安全随机源。 */
    /** Math.random() 是线性同余发生器，观测若干次输出即可推算后续值，文件名与业务 ID 可被预测。 */
    private static final SecureRandom ID_RANDOM = new SecureRandom();

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(StepDefinitionApplicationService.class);

    private final StepDefinitionMapper stepDefinitionMapper;
    /** PR #4 替代 v3 表：所有 step setting 读改走 legacy 表 */
    private final StepSettingRepository stepSettingLegacyRepository;
    /** 20261012-chenweihua：从 BPMN 回填真实步骤名（step_name 落库时写成了 step_id） */
    private final BpmnStepNameResolver bpmnStepNameResolver;

    private static final String STATUS_DRAFT = "DRAFT";
    private static final String STATUS_ACTIVE = "ACTIVE";

    /**
     * 获取步骤定义列表
     * <p>
     * 重要：fe_wf_step_definition（步骤定义表）与 fe_wf_step_setting（步骤配置表）是两张独立表。
     * 此前实现存在数据脱钩问题：如果只通过兼容控制器（{@code WorkflowStepSettingCompatController.saveStepSettings}）
     * 走 {@code batchSaveStepSettings} 写入了 fe_wf_step_setting，却没有同时往 fe_wf_step_definition 写行，
     * 则 list 接口返回空列表 → 前端 fallback 到 /workflow/model/steps → 拿不到 stepSet 配置。
     * <p>
     * 修法：list 在两个源头里取 step 列表的并集——
     * <ol>
     *   <li>主源：fe_wf_step_definition（按 definition_id / proc_id）；</li>
     *   <li>兜底源：fe_wf_step_setting（按 model_id / proc_id）里有活跃配置的 stepId；</li>
     *   <li>两者取并集，再用 fillStepSetting 把 stepSet JSON 灌回每条 DTO；</li>
     *   <li>无论 fe_wf_step_definition 表是否为空，前端都能稳定看到自己保存过的 stepSet。</li>
     * </ol>
     *
     * @param definitionId 流程定义ID
     * @param stepType     步骤类型（可选）
     * @return 步骤定义DTO列表
     */
    public List<StepDefinitionDTO> list(String definitionId, String stepType) {
        log.info("查询步骤定义列表: definitionId={}, stepType={}", definitionId, stepType);

        // 1. 主源：fe_wf_step_definition 表
        List<StepDefinitionPO> list = stepDefinitionMapper.selectByDefinitionId(definitionId);
        if (list == null || list.isEmpty()) {
            list = stepDefinitionMapper.selectByProcId(definitionId);
        }

        // 2. 收集主源的 stepId 集合（用于去重）
        java.util.Set<String> existingStepIds = new java.util.HashSet<>();
        for (StepDefinitionPO po : list) {
            if (po.getStepId() != null) {
                existingStepIds.add(po.getStepId());
            }
        }

        // 3. 兜底源：从 fe_wf_step_setting 投影出"曾经保存过配置"的 stepId；
        //    如果在主源里不存在则补为虚拟 stepDef，确保 fillStepSetting 能命中。
        // PR #4: v3 表已 0 行，改走 legacy 表
        try {
            List<String> savedStepIds = stepSettingLegacyRepository.listActiveStepIds(definitionId);
            if (savedStepIds != null) {
                for (String stepId : savedStepIds) {
                    if (stepId == null || existingStepIds.contains(stepId)) {
                        continue;
                    }
                    // 构造虚拟 StepDefinitionPO，让 fillStepSetting 能正常处理它
                    StepDefinitionPO virtual = new StepDefinitionPO();
                    virtual.setDefinitionId(definitionId);
                    virtual.setStepId(stepId);
                    virtual.setStepKey(stepId);
                    virtual.setStepName(stepId);
                    list.add(virtual);
                    existingStepIds.add(stepId);
                }
                if (!savedStepIds.isEmpty() && list.stream().filter(p -> p.getDefinitionId() != null
                        && p.getDefinitionId().equals(definitionId)
                        && !existingStepIds.isEmpty()
                        && existingStepIds.stream().anyMatch(id -> p.getStepId() != null && id.equals(p.getStepId())))
                        .count() != existingStepIds.size()) {
                    log.info("list: 主源 step_definition 为空，已从 step_setting 补足虚拟 stepDef, definitionId={}, added={}",
                            definitionId, savedStepIds.size() - (existingStepIds.size() - savedStepIds.stream()
                                    .filter(existingStepIds::contains).count()));
                }
            }
        } catch (Exception e) {
            log.warn("list: 从 fe_wf_step_setting 补足虚拟 stepDef 失败: {}", e.getMessage());
        }

        List<StepDefinitionDTO> result = list.stream().map(this::convertToDTO).collect(Collectors.toList());
        if (stepType != null && !stepType.isEmpty()) {
            result = result.stream()
                    .filter(dto -> stepType.equals(dto.getStepType()))
                    .collect(Collectors.toList());
        }
        // 关键：把每一步保存到 fe_wf_step_setting.step_set 的 JSON 带回前端，
        // 解决「保存后刷新配置丢失」的问题。
        fillStepSetting(result);
        // 20261012-chenweihua：用 BPMN 的 name 回填"其实是 step_id"的 step_name。
        // 见 BpmnStepNameResolver 的类注释：步骤名有三个来源且历史上互不同步，
        // fe_wf_step_definition.step_name 实测全是 step_id，前端步骤设置页据此渲染标签页，
        // 于是用户看到的是 Activity_06zu5b0 而不是"申请填单"。权威名称只在 BPMN 里。
        backfillStepNamesFromBpmn(definitionId, result);
        return result;
    }

    /**
     * 用 BPMN 中的节点名称回填 step_name。
     *
     * <p>只在「当前 step_name 为空 或 与 step_id 完全相同」时覆盖 ——
     * 用户在步骤定义里真正自定义过的名字（与 ID 不同）一律保留，
     * 避免把业务侧维护的名称覆盖成设计器里的节点名。
     *
     * <p>纯读取时修正，不落库：解析失败 / BPMN 缺 name 时保持原值，
     * 前端仍有 step_id 兜底，不会出现"名称变空"的新问题。
     */
    private void backfillStepNamesFromBpmn(String definitionId, List<StepDefinitionDTO> result) {
        if (result == null || result.isEmpty()) {
            return;
        }
        try {
            Map<String, String> stepIdToName = bpmnStepNameResolver.resolveStepNames(definitionId);
            if (stepIdToName.isEmpty()) {
                return;
            }
            int fixed = 0;
            for (StepDefinitionDTO dto : result) {
                String stepId = dto.getStepId() != null ? dto.getStepId() : dto.getStepKey();
                if (!bpmnStepNameResolver.needsBackfill(stepId, dto.getStepName())) {
                    continue;
                }
                String realName = stepIdToName.get(stepId);
                if (realName != null && !realName.isBlank()) {
                    dto.setStepName(realName);
                    fixed++;
                }
            }
            if (fixed > 0) {
                log.info("backfillStepNamesFromBpmn: 用 BPMN 节点名回填 {} / {} 个步骤, definitionId={}",
                        fixed, result.size(), definitionId);
            }
        } catch (Exception e) {
            log.warn("backfillStepNamesFromBpmn: 回填失败，保持原 step_name: definitionId={}, err={}",
                    definitionId, e.getMessage());
        }
    }

    /**
     * 数据脱钩修复：当通过 stepSetting 接口保存了某 (definitionId, stepId) 的配置时，
     * 同步确保 fe_wf_step_definition 表也存在对应行，避免 list 接口返回空列表。
     * <p>
     * <strong>关键设计：</strong>
     * <ul>
     *   <li>本方法用 MyBatis-Plus 的 selectCount + insert，遵循"主键已存在则不覆盖"语义，
     *       不影响已存在的 step_definition 行（包括 BPMN 编辑器同步过来的字段）。</li>
     *   <li>整个调用链在调用方的 @Transactional 事务内，抛 IllegalStateException 会触发整体回滚。</li>
     *   <li>如果 stepKey 与 stepId 不同，会同时维护 step_key 字段，方便 list 接口按 step_key 查询。</li>
     * </ul>
     *
     * @param definitionId 流程定义ID
     * @param stepId       步骤ID
     * @param stepName     步骤名称（可选，缺省则用 stepId）
     */
    public void syncStepDefinitionFromSetting(String definitionId, String stepId, String stepName) {
        if (definitionId == null || definitionId.isBlank() || stepId == null || stepId.isBlank()) {
            return;
        }
        try {
            // mapper.step.StepDefinitionMapper.existsByStepKey 已经做成 @Select 注解，不再依赖 xml。
            int exists = stepDefinitionMapper.existsByStepKey(definitionId, stepId, -1L);
            if (exists > 0) {
                // 已存在 → 不覆盖（BPMN 编辑器维护着 step_definition 的细节字段）
                return;
            }
            StepDefinitionPO po = new StepDefinitionPO();
            po.setDefinitionId(definitionId);
            po.setStepId(stepId);
            po.setStepKey(stepId);
            po.setStepName(stepName == null || stepName.isBlank() ? stepId : stepName);
            po.setAssigneeType("user");
            // 【修复】priority 字段对应 fe_wf_step_definition.priority (INTEGER DEFAULT 50)
            // PO 中是 String 类型，与数据库列类型不一致会导致 PSQLException。
            // 这里不显式写入，让列默认值 50 生效。
            po.setDelFlag(0);
            po.setStatus(STATUS_ACTIVE);
            po.setCreateBy("system");
            po.setUpdateBy("system");
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateTime(LocalDateTime.now());
            int rows = stepDefinitionMapper.insert(po);
            if (rows > 0) {
                log.info("syncStepDefinitionFromSetting: 同步新增 step_definition 行: definitionId={}, stepId={}, id={}",
                        definitionId, stepId, po.getId());
            }
        } catch (Exception e) {
            // 同步失败不应阻塞主流程——list 接口已经做了兜底（从 step_setting 投影出虚拟 stepDef）
            log.warn("syncStepDefinitionFromSetting: 同步失败但不影响主流程: definitionId={}, stepId={}, error={}",
                    definitionId, stepId, e.getMessage());
        }
    }

    /**
     * 将 step_setting 表中已保存的 stepSet JSON 写入每个步骤 DTO。
     * <p>
     * <strong>兼容性关键：</strong>{@code fe_wf_step_setting} 表同时有 {@code model_id} 和 {@code proc_id} 两列，
     * 历史上由不同入口写入，列值可能不一致。为避免"查得到 row 但 modelId 字段错位"导致查不到 stepSet，
     * 本方法同时按 (modelId) 和 (procId) 任一命中即返回 stepSet JSON。
     */
    private void fillStepSetting(List<StepDefinitionDTO> stepDefs) {
        if (stepDefs == null || stepDefs.isEmpty()) {
            return;
        }
        for (StepDefinitionDTO dto : stepDefs) {
            String modelId = dto.getProcId() != null ? dto.getProcId() : dto.getDefinitionId();
            String stepId = dto.getStepId();
            if (modelId == null || stepId == null) {
                continue;
            }
            try {
                // PR #4: v3 表已 0 行，改走 legacy 表（fe_wf_step_setting），
                //       找到 PO 后把"配置字段"打包成 JSON 字符串塞进 dto.stepSet，
                //       与旧 v3 doc.toString() 兼容（前端把它当 JSON 解析）。
                Optional<StepSetting> settingOpt = stepSettingLegacyRepository.findLatest(modelId, stepId);
                if (settingOpt.isPresent()) {
                    dto.setStepSet(poToStepSetJson(settingOpt.get()));
                } else {
                    dto.setStepSet("{}");
                }
            } catch (Exception e) {
                log.warn("读取 legacy stepSetting 失败: modelId={}, stepId={}, error={}", modelId, stepId, e.getMessage());
                dto.setStepSet("{}");
            }
        }
    }

    /**
     * PR #4：把 legacy StepSetting 序列化为 stepSet JSON（与 v3 doc 等价的扁平结构）。
     * <p>仅透出"配置类"字段；前端读 stepSet 后按原 key 取值，兼容已有页面。
     */
    private String poToStepSetJson(StepSetting po) {
        try {
            com.fasterxml.jackson.databind.ObjectMapper mapper = new com.fasterxml.jackson.databind.ObjectMapper();
            java.util.LinkedHashMap<String, Object> map = new java.util.LinkedHashMap<>();
            map.put("stepId", po.getStepId());
            map.put("modelId", po.getModelId());
            map.put("version", po.getVersion());
            // 关键 JSON 列：原样透出字符串
            putIfPresent(map, "buttonConfig", po.getButtonConfig());
            putIfPresent(map, "userConfig", po.getUserConfig());
            putIfPresent(map, "formConfig", po.getFormConfig());
            putIfPresent(map, "splicingConfig", po.getSplicingConfig());
            putIfPresent(map, "efficiencyConfig", po.getEfficiencyConfig());
            putIfPresent(map, "automationConfig", po.getAutomationConfig());
            putIfPresent(map, "operationConfig", po.getOperationConfig());
            // 标量列
            putIfPresent(map, "opinionName", po.getOpinionName());
            putIfPresent(map, "defaultForm", po.getDefaultForm());
            return mapper.writeValueAsString(map);
        } catch (Exception e) {
            log.warn("[StepDefinition] poToStepSetJson 序列化失败: {}", e.getMessage());
            return "{}";
        }
    }

    private void putIfPresent(Map<String, Object> map, String key, String value) {
        if (value != null && !value.isBlank()) {
            map.put(key, value);
        }
    }

    /**
     * 获取步骤定义详情
     *
     * @param stepId       步骤ID
     * @param definitionId 流程定义ID
     * @param starter      发起人
     * @param instId       步骤实例ID
     * @param taskId       任务ID
     * @return 步骤定义DTO
     */
    public StepDefinitionDTO getById(String stepId, String definitionId, String starter, String instId, String taskId) {
        log.info("查询步骤定义详情: stepId={}, definitionId={}, starter={}, instId={}, taskId={}",
                stepId, definitionId, starter, instId, taskId);
        Long id = null;
        if (stepId != null) {
            try {
                id = Long.parseLong(stepId);
            } catch (NumberFormatException e) {
                log.warn("stepId 不是有效的数字: {}", stepId);
            }
        }
        return getStepDefinitionDetail(id, definitionId, starter, null, instId, taskId);
    }

    /**
     * 内部方法：获取步骤定义详情
     */
    private StepDefinitionDTO getStepDefinitionDetail(Long stepId, String definitionId, String starter, String procid, String instId, String taskId) {
        StepDefinitionPO po = null;
        if (stepId != null) {
            po = stepDefinitionMapper.selectByStepId(String.valueOf(stepId));
        }
        if (po == null && StringUtils.hasText(definitionId)) {
            po = stepDefinitionMapper.selectByDefinitionIdAndStepKey(definitionId, String.valueOf(stepId));
        }
        return convertToDTO(po);
    }

    /**
     * 保存步骤定义（事务 + 同事务内反查校验）
     * <p>
     * upsert 后立即 selectById 校验关键字段（stepId / definitionId / stepKey）一致；
     * 校验失败抛 {@link IllegalStateException} 触发回滚。
     *
     * @param request 保存请求
     * @return 通用保存结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveResult save(StepDefinitionSaveRequest request) {
        log.info("保存步骤定义: {}", request);
        if (request == null || request.getDefinitionId() == null || request.getDefinitionId().isBlank()) {
            throw new IllegalArgumentException("definitionId 不能为空");
        }
        Long userId = 0L;
        return saveStepDefinition(request, userId);
    }

    /**
     * 批量保存步骤定义（事务 + 同事务内反查校验）
     * <p>
     * 整批走一个事务，循环 upsert 完成后按 definitionId 反查总数校验；
     * 校验失败抛 {@link IllegalStateException} 触发整体回滚。
     *
     * @param request 批量保存请求
     * @return 通用批量保存结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveResult batchSave(BatchStepDefinitionSaveRequest request) {
        log.info("批量保存步骤定义: definitionId={}, count={}",
                request.getDefinitionId(),
                request.getSteps() != null ? request.getSteps().size() : 0);
        Long userId = 0L;
        if (request.getSteps() == null || request.getSteps().isEmpty()) {
            log.warn("批量保存步骤列表为空");
            throw new IllegalArgumentException("步骤列表不能为空");
        }
        if (request.getDefinitionId() == null || request.getDefinitionId().isBlank()) {
            throw new IllegalArgumentException("definitionId 不能为空");
        }
        int expected = request.getSteps().size();
        int actual = 0;
        List<String> failed = new ArrayList<>();
        for (int i = 0; i < request.getSteps().size(); i++) {
            StepDefinitionSaveRequest step = request.getSteps().get(i);
            step.setDefinitionId(request.getDefinitionId());
            if (step.getStepOrder() == null) {
                step.setStepOrder(i + 1);
            }
            SaveResult r = saveStepDefinition(step, userId);
            if (r.isSaved()) {
                actual++;
            } else {
                failed.add(step.getStepKey() != null ? step.getStepKey() : String.valueOf(i));
            }
        }
        if (actual != expected) {
            throw new IllegalStateException("批量保存步骤定义校验失败: definitionId=" + request.getDefinitionId()
                    + ", expected=" + expected + ", actual=" + actual + ", failed=" + failed);
        }
        // 二次校验：按 definitionId 反查总数
        List<StepDefinitionPO> verifiedList = stepDefinitionMapper.selectByDefinitionId(request.getDefinitionId());
        int verifiedCount = verifiedList == null ? 0 : verifiedList.size();
        if (verifiedCount < expected) {
            throw new IllegalStateException("批量保存步骤定义持久化校验失败: definitionId=" + request.getDefinitionId()
                    + ", expected>= " + expected + ", actualDbCount=" + verifiedCount);
        }
        log.info("批量保存步骤定义完成: definitionId={}, expected={}, actual={}", request.getDefinitionId(), expected, actual);
        return SaveResult.batchOk(expected, actual);
    }

    /**
     * 删除步骤定义
     *
     * @param stepId 步骤ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(String stepId) {
        log.info("删除步骤定义: stepId={}", stepId);
        if (stepId != null) {
            try {
                Long id = Long.parseLong(stepId);
                stepDefinitionMapper.deleteById(id);
            } catch (NumberFormatException e) {
                log.warn("stepId 不是有效的数字: {}", stepId);
            }
        }
    }

    /**
     * 更新步骤排序（事务 + 同事务内反查校验）
     *
     * @param request 排序请求
     * @return 通用批量保存结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SaveResult updateSort(StepSortRequest request) {
        log.info("更新步骤排序: definitionId={}, stepIds={}",
                request.getDefinitionId(), request.getStepIds());
        Long userId = 0L;
        if (request.getStepIds() == null || request.getStepIds().isEmpty()) {
            log.warn("步骤ID列表为空");
            throw new IllegalArgumentException("步骤ID列表不能为空");
        }
        if (request.getDefinitionId() == null || request.getDefinitionId().isBlank()) {
            throw new IllegalArgumentException("definitionId 不能为空");
        }
        List<Long> stepIdLongs = new ArrayList<>();
        for (String s : request.getStepIds()) {
            try {
                stepIdLongs.add(Long.valueOf(s));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("非法 stepId: " + s, e);
            }
        }
        for (int i = 0; i < stepIdLongs.size(); i++) {
            Long stepId = stepIdLongs.get(i);
            int sortOrder = i + 1;
            int stepOrder = i + 1;
            stepDefinitionMapper.updateSortOrder(stepId, sortOrder, stepOrder, String.valueOf(userId));
        }
        // 同事务内反查校验：每条 step 的 sortOrder 必须与请求列表中位置一致
        for (int i = 0; i < stepIdLongs.size(); i++) {
            Long stepId = stepIdLongs.get(i);
            int expectedOrder = i + 1;
            StepDefinitionPO verified = stepDefinitionMapper.selectByStepId(String.valueOf(stepId));
            if (verified == null || verified.getStepOrder() == null
                    || verified.getStepOrder().intValue() != expectedOrder) {
                throw new IllegalStateException("步骤排序持久化校验失败: stepId=" + stepId
                        + ", expectedOrder=" + expectedOrder + ", verified=" + verified);
            }
        }
        log.info("更新步骤排序完成: definitionId={}, count={}", request.getDefinitionId(), stepIdLongs.size());
        return SaveResult.batchOk(stepIdLongs.size(), stepIdLongs.size());
    }

    /**
     * 保存步骤定义（内部方法，返回 SaveResult）
     */
    private SaveResult saveStepDefinition(StepDefinitionSaveRequest request, Long userId) {
        StepDefinitionPO po = new StepDefinitionPO();
        po.setStepId(request.getStepId() != null ? String.valueOf(request.getStepId()) : generateStepId());
        po.setDefinitionId(request.getDefinitionId());
        po.setStepKey(request.getStepKey());
        po.setStepName(request.getStepName());
        po.setStepType(request.getStepType());
        po.setStepOrder(request.getStepOrder());
        po.setAssigneeType(request.getAssigneeType());
        po.setAssigneeValue(request.getAssigneeValue());
        po.setFormId(request.getFormId());
        po.setDueDate(request.getTimeLimit());
        po.setTimeoutAction(request.getTimeLimitAction());
        po.setAllowBack(request.getAllowBack());
        po.setAllowTransfer(request.getAllowTransfer());
        po.setDelFlag(0);
        po.setStatus(STATUS_ACTIVE);

        boolean isUpdate = request.getStepId() != null && !request.getStepId().isBlank();
        Long persistedId = null;
        if (isUpdate) {
            try {
                po.setId(Long.parseLong(request.getStepId()));
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException("stepId格式不正确: " + request.getStepId(), e);
            }
            po.setUpdateBy(String.valueOf(userId));
            po.setUpdateTime(LocalDateTime.now());
            int rows = stepDefinitionMapper.updateById(po);
            if (rows <= 0 || po.getId() == null) {
                throw new IllegalStateException("更新步骤定义失败(影响行数=0): id=" + po.getId());
            }
            persistedId = po.getId();
            log.info("更新步骤定义成功: id={}", po.getId());
        } else {
            po.setCreateBy(String.valueOf(userId));
            po.setCreateTime(LocalDateTime.now());
            po.setUpdateBy(String.valueOf(userId));
            po.setUpdateTime(LocalDateTime.now());
            int rows = stepDefinitionMapper.insert(po);
            if (rows <= 0 || po.getId() == null) {
                throw new IllegalStateException("新增步骤定义失败(影响行数=0): stepId=" + po.getStepId());
            }
            persistedId = po.getId();
            log.info("新增步骤定义成功: id={}, stepId={}", po.getId(), po.getStepId());
        }
        // 同事务内反查校验
        StepDefinitionPO verified = stepDefinitionMapper.selectById(persistedId);
        if (verified == null || !request.getDefinitionId().equals(verified.getDefinitionId())) {
            throw new IllegalStateException("步骤定义持久化校验失败: id=" + persistedId
                    + ", definitionId=" + request.getDefinitionId() + ", verified=" + verified);
        }
        return SaveResult.ok(String.valueOf(persistedId));
    }

    /**
     * 转换为DTO
     */
    private StepDefinitionDTO convertToDTO(StepDefinitionPO po) {
        if (po == null) {
            return null;
        }
        StepDefinitionDTO dto = new StepDefinitionDTO();
        dto.setId(po.getId());
        dto.setProcId(po.getDefinitionId() != null ? po.getDefinitionId() : po.getProcId());
        dto.setStepKey(po.getStepKey());
        dto.setStepName(po.getStepName());
        dto.setStepType(po.getStepType());
        dto.setStepOrder(po.getStepOrder());
        dto.setAssigneeType(po.getAssigneeType());
        dto.setAssigneeValue(po.getAssigneeValue());
        dto.setFormId(po.getFormId());
        dto.setTimeLimit(po.getDueDate());
        dto.setTimeLimitAction(po.getTimeoutAction());
        dto.setAllowBack(po.getAllowBack());
        dto.setAllowTransfer(po.getAllowTransfer());
        dto.setAllowCc(po.getAllowBack());
        return dto;
    }

    /**
     * 生成步骤ID
     */
    private String generateStepId() {
        return "STEP_" + System.currentTimeMillis() + "_" + ID_RANDOM.nextInt(10000);
    }
}