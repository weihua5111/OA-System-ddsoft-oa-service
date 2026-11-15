package org.flowengine.partner.domain.query;

import lombok.Data;
import lombok.experimental.Accessors;

/**
 * 价格协议列表查询条件（契约 02 卷 §2.1 通用资源 priceAgreement，独立 owner 档）。
 */
@Data
@Accessors(chain = true)
public class FePartnerPriceAgreementQuery {

    private String scope;
    private Long ownerId;
    private Long deptId;

    /** 物料名称模糊 */
    private String material;
    /** 供应商名称模糊 */
    private String supplier;

    /** 排序字段（白名单：material/supplier/price/validTo） */
    private String sort;
    private String orderDirection;
}