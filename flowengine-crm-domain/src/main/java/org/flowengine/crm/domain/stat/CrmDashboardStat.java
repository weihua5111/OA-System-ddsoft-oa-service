package org.flowengine.crm.domain.stat;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 工作台概览的原始聚合结果。
 * 20261026-chenweihua：这一层刻意不带任何展示口径 ——
 * 「部门级还是个人级」「按哪个状态算成交」这些口径放在应用层，
 * 领域层只负责把库里的数取回来，口径一改不用动取数逻辑。
 */
@Data
public class CrmDashboardStat implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 客户总数 */
    private Long customerCount;

    /** 线索总数 */
    private Long leadCount;

    /** 商机总数 */
    private Long opportunityCount;

    /** 订单总数 */
    private Long orderCount;

    /** 成交额 */
    private BigDecimal dealAmount;

    /** 回款额 */
    private BigDecimal receivedAmount;

    /** 待办任务数（当前登录人名下） */
    private Long pendingTaskCount;

    /** 待审批数（当前登录人为当前审批人） */
    private Long pendingApprovalCount;
}
