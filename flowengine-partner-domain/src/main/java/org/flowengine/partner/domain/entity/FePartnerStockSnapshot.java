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
 * 渠道库存快照（契约 04 卷通用资源 stockSnapshot / 附录 A.53，真源 demo/incentive.ts StockSnapshot）。
 * 20261116-chenweihua：owner 档独立归属；value 映射 stock_value 列（避开 SQL 保留字）。
 */
@Data
@Accessors(chain = true)
public class FePartnerStockSnapshot implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;

    /** 期间 yyyy-MM */
    private String period;

    private String sku;

    private String product;

    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer qty;

    /** 库存金额（万元，映射 stock_value） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal value;

    /** 库龄（天） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer agedDays;

    /** 渠道层级描述 */
    private String channelLevel;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    private String ownerName;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    private String deptName;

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
