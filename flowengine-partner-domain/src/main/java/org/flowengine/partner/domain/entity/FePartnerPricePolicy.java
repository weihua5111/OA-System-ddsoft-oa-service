package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 价格政策（契约 03 卷通用资源 pricePolicy / 附录 A.36，真源 demo/business.ts PricePolicy）。
 * 20261116-chenweihua：<b>company 档</b> —— 价格政策跨分公司统一（契约 §3.1 明示），
 * 无 owner/dept 列，列表与单条操作豁免 owner 收敛。五档价格＋最低限价，单位元。
 */
@Data
@Accessors(chain = true)
public class FePartnerPricePolicy implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String product;

    /** 出厂价 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal factory;

    /** 批发价 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal wholesale;

    /** 分销价 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal distribution;

    /** 零售价 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal retail;

    /** 最低限价 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal minPrice;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer version;

    private String remark;

    @JsonIgnore
    private String delFlag;

    @JsonIgnore
    private String tenantId;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}