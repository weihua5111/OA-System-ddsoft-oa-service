package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 质检记录列表查询条件（契约 02 卷 §2.3，owner/dept 随订单继承）。
 */
@Data
@Accessors(chain = true)
public class FePartnerQualityCheckQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 所属订单精确 */
    private Long poId;
    /** 所属 ASN 精确 */
    private Long asnId;
    /** 供应商伙伴精确 */
    private Long partnerId;
    /** 结论精确 */
    private String result;

    /** 排序字段（白名单：checkedAt/result/inspectedQty） */
    private String sort;
    private String orderDirection;
}
