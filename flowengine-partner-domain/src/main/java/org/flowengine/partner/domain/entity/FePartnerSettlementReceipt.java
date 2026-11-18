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
 * 结算收货单参考（结算域，契约 02 §2.4 / 附录 A.100.2，真源 demo/settlement.ts Receipt）。
 *
 * <p>三单匹配的收货基准（实收数量/验收单价）。receiptNo 必须归属某 PO，独立 owner 档。
 */
@Data
@Accessors(chain = true)
public class FePartnerSettlementReceipt implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String receiptNo;
    private String poNo;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    /** 实收数量 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal qty;
    /** 验收单价（万元/件） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal unitPrice;
    /** 收货日期 yyyy-MM-dd */
    private String receiptDate;
    private String warehouse;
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