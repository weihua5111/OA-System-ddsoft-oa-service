package org.flowengine.oaproject.task.application.dto;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 成本汇总视图（B-P4-02，含超支预警）
 *
 * @param taskId       任务ID
 * @param totalAmount  实际总金额
 * @param totalEst     预估总金额
 * @param overrun      是否超支（实际>预估）
 * @param overrunBy    超支金额（负值=未超支时为0）
 * @param byCostType   按成本类型汇总 {labor: {amount, est}}
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskCostSummaryVO(
        Long taskId,
        BigDecimal totalAmount,
        BigDecimal totalEst,
        boolean overrun,
        BigDecimal overrunBy,
        Map<String, CostAmountVO> byCostType
) {
}