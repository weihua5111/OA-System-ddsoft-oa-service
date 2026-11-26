package org.flowengine.pm.domain.service;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.config.PmConfigModel;

import java.util.List;
import java.util.Map;

/**
 * 工作流校验（20261127-chenweihua）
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
        statusOf(config, itemType, from);
        PmConfigModel.Transition tr = wf.getTransitions() == null ? null : wf.getTransitions().stream()
                .filter(t -> t.getFrom().equals(from) && t.getTo().equals(to)).findFirst().orElse(null);
        if (tr == null) {
            throw new ServiceException("不允许从「" + from + "」流转到「" + to + "」");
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

    /** 初始状态 = 排序最小的 todo 类别状态 */
    public PmConfigModel.Status initialStatus(PmConfigModel config, String itemType) {
        PmConfigModel.Workflow wf = config.getWorkflow().get(itemType);
        if (wf == null || wf.getStatuses() == null || wf.getStatuses().isEmpty()) {
            throw new ServiceException("项目未配置工作项类型 " + itemType + " 的工作流");
        }
        return wf.getStatuses().stream()
                .filter(s -> "todo".equals(s.getCategory()))
                .min((a, b) -> Integer.compare(a.getSort() == null ? 0 : a.getSort(), b.getSort() == null ? 0 : b.getSort()))
                .orElse(wf.getStatuses().get(0));
    }
}