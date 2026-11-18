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
 * 库存报表（契约 03 卷通用资源 stockReport / 附录 A.40，真源 demo/business.ts StockReport）。
 * 20261116-chenweihua：health 为数值型健康度（非枚举，不建字典）。owner 档独立归属。
 */
@Data
@Accessors(chain = true)
public class FePartnerStockReport implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    private String dealer;

    /** 期间（如 2026-11） */
    private String period;

    /** 库存额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal stock;

    /** 滞销额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal slowMoving;

    /** 库存健康度（数值） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal health;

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