package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 订单变更申请列表查询条件（契约 02 卷 §2.3，owner/dept 随订单继承）。
 */
@Data
@Accessors(chain = true)
public class FePartnerOrderChangeQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 所属订单精确 */
    private Long poId;
    /** 变更类型精确 */
    private String type;
    /** 审批状态精确 */
    private String status;

    /** 排序字段（白名单：appliedAt/status/type） */
    private String sort;
    private String orderDirection;
}
