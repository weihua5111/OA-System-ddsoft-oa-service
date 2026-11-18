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
 * 授标份额（寻源域，契约 02 §2.4 / 附录 A.100.1，真源 demo/sourcing.ts Award）。
 *
 * <p>share 0-1 小数，同一询价单合计 = 1（±0.0001）。amount 万元 = 该供应商报价总额 × share。
 * 每条 reason 必填。定标时旧 award 整体替换（逻辑删后重建）。
 */
@Data
@Accessors(chain = true)
public class FePartnerAward implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long rfqId;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    /** 授标份额（0-1 小数） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal share;
    /** 份额对应金额（万元） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal amount;
    private String reason;
    private String awardedBy;
    /** 定标时间 yyyy-MM-dd HH:mm:ss */
    private String awardedAt;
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