package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerTrainingPlanCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTrainingPlan;
import org.flowengine.partner.domain.query.FePartnerTrainingPlanQuery;

/**
 * 培训计划应用服务（契约 05 卷 §5.5 专项族 training）。
 * 20261116-chenweihua：状态机 planned→in_progress→completed/cancelled；完成须对应报名已结业（跨域门禁）。
 * create 回新 id；start/complete/cancel 回成功文案（业务失败抛 ServiceException 中文点名）。
 */
public interface FePartnerTrainingPlanService {

    /** 分页（派生逾期字段 isPlanOverdue/planOverdueDays 由后端填充） */
    PageResult<FePartnerTrainingPlan> page(int pageNum, int pageSize, FePartnerTrainingPlanQuery query);

    /** 新建计划，返回主键 */
    Long create(PartnerTrainingPlanCmd cmd);

    /** 启动计划（planned→in_progress），返回成功文案 */
    String start(Long id);

    /** 完成计划（须对应报名已结业），返回成功文案 */
    String complete(Long id);

    /** 取消计划（原因必填），返回成功文案 */
    String cancel(Long id, String reason);
}