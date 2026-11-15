package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 请购单列表查询条件（契约 02 卷 §2.1 通用资源 requisition，独立 owner 档）。
 */
@Data
@Accessors(chain = true)
public class FePartnerRequisitionQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 需求单号模糊 */
    private String reqNo;
    /** 需求部门模糊 */
    private String dept;
    /** 物料/服务名称模糊 */
    private String material;
    /** 状态精确：draft/approved/sourced */
    private String status;

    /** 排序字段（白名单：reqNo/dept/material/needDate/budget） */
    private String sort;
    private String orderDirection;
}