package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 采购退货单列表查询条件（契约 02 卷 §2.1 通用资源 returnOrder，独立 owner 档）。
 */
@Data
@Accessors(chain = true)
public class FePartnerReturnOrderQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 退货单号模糊 */
    private String retNo;
    /** 关联采购订单号模糊 */
    private String poNo;
    /** 供应商名称模糊 */
    private String supplier;
    /** 状态精确：apply/approved/refunded */
    private String status;

    /** 排序字段（白名单：retNo/poNo/supplier/amount） */
    private String sort;
    private String orderDirection;
}