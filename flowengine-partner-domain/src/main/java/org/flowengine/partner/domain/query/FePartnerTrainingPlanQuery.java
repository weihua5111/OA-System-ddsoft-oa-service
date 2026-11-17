package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 培训计划列表查询条件（契约 05 卷 §5.5 专项族 training，training.vue 筛选）。
 * 20261116-chenweihua：治理视图跨伙伴（计划表无 owner_id/dept_id 列，不做 scope 收敛，同 service 工单）；
 * overdue=true 时收敛「未完成未取消且目标日期已过」（派生逾期，仓储按 target_date 算）。
 */
@Data
@Accessors(chain = true)
public class FePartnerTrainingPlanQuery {

    /** 伙伴主档过滤 */
    private Long partnerId;

    /** 课程目录过滤 */
    private Long courseId;

    /** 状态过滤：planned/in_progress/completed/cancelled */
    private String status;

    /** 专项筛选：true 仅看逾期计划（null/false 不裁剪） */
    private Boolean overdue;
}