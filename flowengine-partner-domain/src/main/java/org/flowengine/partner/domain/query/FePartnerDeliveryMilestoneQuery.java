package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 交付里程碑列表查询条件（契约 02 卷 §2.3，owner/dept 随订单继承）。
 */
@Data
@Accessors(chain = true)
public class FePartnerDeliveryMilestoneQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 所属订单精确 */
    private Long poId;
    /** 状态精确 */
    private String status;
    /** 名称模糊 */
    private String name;

    /** 排序字段（白名单：planDate/actualDate/status/name） */
    private String sort;
    private String orderDirection;
}
