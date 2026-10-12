package org.flowengine.workflow.application.step;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * BPMN 步骤真实名称解析器（读取侧兜底用）。
 *
 * <h3>为什么需要它</h3>
 * <p>步骤名称在系统里有三个可能来源，历史上各自写入、互不同步：
 * <ol>
 *   <li>{@code fe_wf_model.bpmn_xml} 里 {@code <bpmn:userTask name="申请填单" id="Activity_xxx"/>}
 *       —— <b>唯一权威来源</b>，用户在流程设计器里画节点时填的名字；</li>
 *   <li>{@code fe_wf_step_definition.step_name} —— 步骤定义表，落库时常常直接写 step_id
 *       （实测存量数据全是 {@code Activity_06zu5b0} 这种），拿不到人话名；</li>
 *   <li>{@code fe_wf_model.model_step_json} —— 步骤配置缓存，字段名是 {@code stepName}，
 *       内容相对完整（实测含「开始事件」等），但覆盖范围取决于历史上是否保存过配置。</li>
 * </ol>
 * <p>前端步骤设置页优先读 {@code /workflow/step/definition/list}（来源 2），
 * 于是 step_name 为 step_id 时，标签页就显示 {@code Activity_06zu5b0}；
 * 更糟的是虚拟补齐分支（见 {@code StepDefinitionApplicationService#list} 第 96 行
 * {@code virtual.setStepName(stepId)}）会主动写入 step_id 作为"名称"。
 *
 * <h3>本组件的职责</h3>
 * <p>按 definitionId（兼容 modelId / modelKey）读出 BPMN，解析出 {@code stepId -> 真实名称} 映射，
 * 供读取侧在 step_name 缺失或等于 step_id 时回填。<b>只读，不写库</b>——
 * 写库涉及多处入口与历史数据回填，风险与影响面都远大于收益，不在读取路径上做。
 *
 * <h3>命名匹配规则</h3>
 * <p>只有当 step_name 为空、或与 step_id 完全相同时才认为"这是 ID 不是名字"，
 * 用 BPMN 的 name 覆盖。用户真正自定义过的名字（如"财务复核"）会被保留。
 *
 * @author 陈伟华
 * @since 2026-10-12
 */
@Component
@RequiredArgsConstructor
public class BpmnStepNameResolver {

    private static final Logger log = LoggerFactory.getLogger(BpmnStepNameResolver.class);

    private final WorkflowModelMapper workflowModelMapper;

    /**
     * 匹配 BPMN 中的任务节点开始标签。
     * <p>必须带 {@code bpmn:} 前缀：流程设计器导出的 XML 全部是 {@code <bpmn:userTask .../>}，
     * 不带前缀的正则一条都匹配不到（这是历史上「解析出 0 个步骤」的根因）。
     */
    private static final Pattern TASK_ELEMENT =
        Pattern.compile("<(bpmn:userTask|bpmn:task|bpmn:serviceTask)([^>]*)>", Pattern.CASE_INSENSITIVE);

    private static final Pattern ID_ATTR =
        Pattern.compile("\\bid=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);

    private static final Pattern NAME_ATTR =
        Pattern.compile("\\bname=\"([^\"]+)\"", Pattern.CASE_INSENSITIVE);

    /**
     * 查询某流程定义下 BPMN 节点 id → 真实名称 的映射。
     *
     * @param definitionId 流程定义 ID / 模型 ID / 模型 Key（三种都能解析）
     * @return 映射表；查不到模型或 BPMN 为空时返回空 Map（<b>不返回 null</b>，调用方无需判空）
     */
    public Map<String, String> resolveStepNames(String definitionId) {
        if (!StringUtils.hasText(definitionId)) {
            return Map.of();
        }
        try {
            WorkflowModelPO model = findModel(definitionId.trim());
            if (model == null || !StringUtils.hasText(model.getBpmnXml())) {
                return Map.of();
            }
            return parseStepNames(model.getBpmnXml());
        } catch (Exception e) {
            // 兜底解析失败不能影响主流程（前端仍会退化显示 step_id）
            log.warn("[BpmnStepNameResolver] 解析步骤名称失败: definitionId={}, err={}", definitionId, e.getMessage());
            return Map.of();
        }
    }

    /**
     * 判断 step_name 是否"其实是个 ID"，需要用 BPMN 名称回填。
     *
     * @param stepId   节点 ID
     * @param stepName 当前步骤名（可能为空，也可能就是 stepId）
     * @return true=需要回填
     */
    public boolean needsBackfill(String stepId, String stepName) {
        if (!StringUtils.hasText(stepName)) {
            return StringUtils.hasText(stepId);
        }
        // 名字与 ID 完全一致 ⇒ 说明当初落库时直接把 ID 写进了名字字段
        return stepName.trim().equals(stepId == null ? null : stepId.trim());
    }

    /**
     * 按 definitionId 找模型：先按主键查，再退回按 model_key 查。
     */
    private WorkflowModelPO findModel(String definitionId) {
        WorkflowModelPO byId = null;
        try {
            byId = workflowModelMapper.selectById(Long.parseLong(definitionId));
        } catch (NumberFormatException ignored) {
            // 非数字 ID（如 model_key）走下面的 key 查询
        }
        if (byId != null) {
            return byId;
        }
        // model_key 兜底：definitionId 形如 "model_7fcc0acc336e4fbd"
        List<WorkflowModelPO> byKey = workflowModelMapper.selectList(
            new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<WorkflowModelPO>()
                .eq(WorkflowModelPO::getModelKey, definitionId)
                .last("LIMIT 1"));
        return byKey == null || byKey.isEmpty() ? null : byKey.get(0);
    }

    /**
     * 解析 BPMN XML，返回 id → name。
     * <p>只保留 name 非空的节点：空 name 对调用方等价于"没有权威名称"，
     * 与其塞一个空串进 Map，不如让调用方继续走 step_id 退化逻辑。
     */
    private Map<String, String> parseStepNames(String bpmnXml) {
        Map<String, String> result = new LinkedHashMap<>();
        Matcher matcher = TASK_ELEMENT.matcher(bpmnXml);
        while (matcher.find()) {
            String attrs = matcher.group(2);
            Matcher idM = ID_ATTR.matcher(attrs);
            if (!idM.find()) {
                continue;
            }
            String id = idM.group(1);
            Matcher nameM = NAME_ATTR.matcher(attrs);
            if (!nameM.find()) {
                continue;
            }
            String name = nameM.group(1);
            if (StringUtils.hasText(id) && StringUtils.hasText(name) && !result.containsKey(id)) {
                result.put(id, name);
            }
        }
        log.info("[BpmnStepNameResolver] 解析到 {} 个具名节点", result.size());
        return result;
    }
}
