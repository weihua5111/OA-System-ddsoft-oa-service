package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 价格政策新增/修改入参（契约 03 卷通用资源 pricePolicy / 附录 A.36，company 档）。
 * 20261116-chenweihua：价格政策跨分公司统一，无归属列；五档价格万元，缺省 0。
 */
@Data
public class PartnerPricePolicyCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    /** 产品（必填） */
    private String product;

    /** 出厂价（万元，缺省 0） */
    private BigDecimal factory;

    /** 批发价（万元，缺省 0） */
    private BigDecimal wholesale;

    /** 分销价（万元，缺省 0） */
    private BigDecimal distribution;

    /** 零售价（万元，缺省 0） */
    private BigDecimal retail;

    /** 最低限价（万元，缺省 0） */
    private BigDecimal minPrice;

    /** 乐观锁版本号：修改必带 */
    private Integer version;
}
