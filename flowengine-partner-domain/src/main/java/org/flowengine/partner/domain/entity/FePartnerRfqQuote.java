package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 询价报价（寻源域，契约 02 §2.3 / 附录 A.100.1，真源 demo/sourcing.ts RfqQuote）。
 *
 * <p>lines 为 JSON 数组 [{itemId,price}]（price 元/件）。taxRate 0-1 小数，score 0-100。
 * 状态枚举以 demo 真源为准：quoted/shortlisted/awarded/rejected/expired。
 */
@Data
@Accessors(chain = true)
public class FePartnerRfqQuote implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long rfqId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    /** 报价时间 yyyy-MM-dd HH:mm:ss */
    private String quotedAt;
    /** 报价行 JSON 数组 [{itemId,price}]，price 元/件 */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String lines;
    /** 税率（0-1 小数） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal taxRate;
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer leadDays;
    private String paymentTerm;
    /** 报价有效期 yyyy-MM-dd */
    private String validUntil;
    /** quoted/shortlisted/awarded/rejected/expired */
    private String status;
    /** 综合评分 0-100 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal score;
    private String note;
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