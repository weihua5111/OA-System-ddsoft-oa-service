package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 授标份额列表查询条件（契约 02 卷 §2.4，owner 档）。
 * 定标面板按 rfqId 拉某询价单的全部授标。
 */
@Data
@Accessors(chain = true)
public class FePartnerAwardQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 所属询价单 */
    private Long rfqId;
    /** 中标供应商 */
    private Long partnerId;

    private String sort;
    private String orderDirection;
}