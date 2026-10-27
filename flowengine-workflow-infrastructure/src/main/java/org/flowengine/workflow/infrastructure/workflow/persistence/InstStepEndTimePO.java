package org.flowengine.workflow.infrastructure.workflow.persistence;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 20261026-chenweihua：流程实例「最后办理时间」的查询投影。
 *
 * <p>用途：日历视图需要把流程实例画成一条有起止的时间条，止点就是「审核结束时间」。
 * 实例表 {@code fe_wf_inst_info} 没有结束时间列（只有 start_time / create_time / update_time，
 * 且 update_time 在退回、挂起等路径下并不等于办结时刻），真正可靠的口径是
 * {@code fe_wf_inst_step.deal_time} —— 最后一步被办理掉的那一瞬间，就是审核结束的瞬间。
 *
 * <p>一个实例有多条步骤，这里只取 MAX(deal_time)，即该实例的审核结束时间。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Data
public class InstStepEndTimePO {

    /** 实例ID */
    private String instId;

    /** 该实例最后一个被办理步骤的办理时间（= 审核结束时间） */
    private LocalDateTime lastDealTime;
}
