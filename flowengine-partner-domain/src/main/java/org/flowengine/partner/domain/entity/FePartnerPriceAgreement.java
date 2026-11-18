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
 * 价格协议（契约 02 卷 §2.1 通用资源 priceAgreement / 附录 A.20，真源 demo/business.ts）。
 *
 * <p>srm.vue 通用实体工作区消费的独立 owner 档。supplier 存供应商名称字符串
 * （demo 真源即名称，非伙伴 id）。金额万元、税率 0-1（00 卷铁律）。</p>
 */
@Data
@Accessors(chain = true)
public class FePartnerPriceAgreement implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    /** 物料名称 */
    private String material;
    /** 供应商名称 */
    private String supplier;
    /** 含税单价（万元/件） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal price;
    /** 税率（0-1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal taxRate;
    /** 币种（默认 CNY） */
    private String currency;
    /** 阶梯价说明（如 1000+ 阶梯） */
    private String tier;
    /** 生效日期 yyyy-MM-dd */
    private String validFrom;
    /** 有效期至 yyyy-MM-dd */
    private String validTo;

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