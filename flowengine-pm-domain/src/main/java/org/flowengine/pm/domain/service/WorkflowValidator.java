package org.flowengine.pm.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.config.PmConfigModel;

import java.util.List;
import java.util.Map;

/**
 * 工作流校验（
 * <p>
 * 跃迁存在性 + 角色权限 + 必填字段（含自定义字段）。状态类别四组固定，跨类型报表唯一口径。
 * 非法跃迁抛业务异常——看板拖卡回弹的依据。
 */
public class WorkflowValidator {

    public static final List<String> CATEGORIES = List.of("todo", "doing", "done", "closed");

    public PmConfigModel.Status statusOf(PmConfigModel config, String itemType, String statusKey) {
        PmConfigModel.Workflow wf = config.getWorkflow() == null ? null : config.getWorkflow().get(itemType);
        if (wf == null || wf.getStatuses() == null) {
            throw new ServiceException("项目未配置工作项类型 " + itemType + " 的工作流");
        }
        return wf.getStatuses().stream().filter(s -> s.getKey().equals(statusKey)).findFirst()
                .orElseThrow(() -> new ServiceException("未知状态：" + statusKey));
    }

    public String categoryOf(PmConfigModel config, String itemType, String statusKey) {
        String cat = statusOf(config, itemType, statusKey).getCategory();
        if (!CATEGORIES.contains(cat)) {
            throw new ServiceException("状态类别非法：" + cat);
        }
        return cat;
    }

    /**
     * 校验跃迁并返回目标状态。
     *
     * @param roleCode    操作者项目角色
     * @param extraValues 自定义字段当前值（key→value 字符串），必填校验用
     */
    public PmConfigModel.Status validateTransition(PmConfigModel config, String itemType, String from, String to,
                                                   String roleCode, Map<String, String> extraValues) {
        PmConfigModel.Workflow wf = config.getWorkflow().get(itemType);
        PmConfigModel.Status target = statusOf(config, itemType, to);
        PmConfigModel.Status source = statusOf(config, itemType, from);
        PmConfigModel.Transition tr = wf.getTransitions() == null ? null : wf.getTransitions().stream()
                .filter(t -> t.getFrom().equals(from) && t.getTo().equals(to)).findFirst().orElse(null);
        if (tr == null) {
            // 20261206-chenweihua：异常文案直接回显给用户，用状态显示名（进行中/已关闭）而不是配置 key（doing/closed）
            throw new ServiceException("不允许从「" + labelOf(source) + "」流转到「" + labelOf(target) + "」");
        }
        if (tr.getRoles() != null && !tr.getRoles().contains(roleCode) && !tr.getRoles().contains("*")) {
            throw new ServiceException("当前角色无权执行该状态流转");
        }
        if (tr.getRequired() != null) {
            for (String key : tr.getRequired()) {
                String v = extraValues == null ? null : extraValues.get(key);
                if (v == null || v.isBlank()) {
                    throw new ServiceException("流转到「" + target.getName() + "」前必须填写：" + key);
                }
            }
        }
        return target;
    }

    /**
     * 状态显示名：优先 name（前端展示的中文名），缺失时退回 key。
     * 20261206-chenweihua：校验异常文案要直接给用户看，不能出现 doing/closed 这类配置 key。
     */
    private String labelOf(PmConfigModel.Status status) {
        String name = status.getName();
        return name == null || name.isBlank() ? status.getKey() : name;
    }

    /** 初始状态 = 排序最小的 todo 类别状态 */
    public PmConfigModel.Status initialStatus(PmConfigModel config, String itemType) {        PmConfigModel.Workflow wf = config.getWorkflow().get(itemType);
        if (wf == null || wf.getStatuses() == null || wf.getStatuses().isEmpty()) {
            throw new ServiceException("项目未配置工作项类型 " + itemType + " 的工作流");
        }
        return wf.getStatuses().stream()
                .filter(s -> "todo".equals(s.getCategory()))
                .min((a, b) -> Integer.compare(a.getSort() == null ? 0 : a.getSort(), b.getSort() == null ? 0 : b.getSort()))
                .orElse(wf.getStatuses().get(0));
    }
}