package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 统一审批待办列表查询条件（契约 05 卷 §5.9 workflow 读面 / 附录 A.100.20，真源 demo/workflow.ts approvalTasks）。
 * 20261116-chenweihua：source/status/keyword 过滤；排序固定为 SLA 权重内存排序（超时→临期→常规→已处理，
 * 同级按剩余天数升序），跨 source 派生计算零裸 SQL，故 sort/orderDirection 仅占位绑定不参与排序。
 */
@Data
@Accessors(chain = true)
public class FePartnerApprovalTaskQuery {

    /** 业务来源精确：admission/sourcing/purchase_order/price_protection/incentive/tier/exit/contract */
    private String source;

    /** 状态精确：pending/in_progress/approved/rejected/delegated/withdrawn */
    private String status;

    /** 关键字：标题 / 业务单号 / 提交人模糊（OR） */
    private String keyword;

    /** 排序字段（占位：workflow 固定 SLA 内存排序，不使用白名单） */
    private String sort;
    /** 排序方向 asc / desc（占位） */
    private String orderDirection;
}