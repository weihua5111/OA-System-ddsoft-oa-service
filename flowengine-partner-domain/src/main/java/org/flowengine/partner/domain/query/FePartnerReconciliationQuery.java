package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 对账单列表查询条件（契约 02 卷 §2.1 通用资源 reconciliation，独立 owner 档）。
 */
@Data
@Accessors(chain = true)
public class FePartnerReconciliationQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 对账单号模糊 */
    private String recNo;
    /** 供应商名称模糊 */
    private String supplier;
    /** 对账期间精确 yyyy-MM */
    private String period;
    /** 状态精确：draft/sent/confirmed/disputed */
    private String status;

    /** 排序字段（白名单：recNo/supplier/period/amount） */
    private String sort;
    private String orderDirection;
}