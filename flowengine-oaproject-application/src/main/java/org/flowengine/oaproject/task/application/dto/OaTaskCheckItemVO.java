package org.flowengine.oaproject.task.application.dto;

/**
 * 检查事项VO
 *
 * <p>20261023-chenweihua：追加关联子任务（subTaskId/subTaskTitle）与检查周期字段；
 * assigneeName 不做联表，由前端用已有的用户映射表解析，保持列表查询单表。
 *
 * @param content       兼容历史字段，等于 title
 * @param subTaskId     关联的直接子任务 id
 * @param subTaskTitle  关联子任务标题
 * @param checkCycle    检查周期 ONCE/DAILY/WEEKLY/BIWEEKLY/MONTHLY
 * @param nextCheckDate 下次检查日期 yyyy-MM-dd，到期未检查由前端提示
 * @param dueDate       事项截止日期 yyyy-MM-dd
 * @param assigneeId    责任人 id
 * @param createBy      新建人 id（20261120：前端据此控制「编辑」按钮仅新建人可见）
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCheckItemVO(
        Long id,
        String content,
        Boolean checked,
        Long taskId,
        String title,
        Integer sortOrder,
        Long subTaskId,
        String subTaskTitle,
        String checkCycle,
        String nextCheckDate,
        String dueDate,
        Long assigneeId,
        Long createBy
) {
}
