package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 到货通知单 ASN 列表查询条件（契约 02 卷 §2.3，owner/dept 随订单继承）。
 */
@Data
@Accessors(chain = true)
public class FePartnerAsnQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** ASN 单号模糊 */
    private String asnNo;
    /** 所属订单精确 */
    private Long poId;
    /** 供应商伙伴精确 */
    private Long partnerId;
    /** 状态精确 */
    private String status;

    /** 排序字段（白名单：asnNo/shipDate/eta/status） */
    private String sort;
    private String orderDirection;
}
