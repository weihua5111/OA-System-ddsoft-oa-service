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
 * 发票（结算域，契约 02 §2.4 / 附录 A.100.2，真源 demo/settlement.ts Invoice）。
 *
 * <p>完整专项形：deductions 为 JSON 数组 [{type,amount,note}]。通用桥接 /partner/invoice
 * 由本表投影简化形（invNo/recNo/supplier/amount/taxRate/status/poOk/receiptOk/invoiceOk）。
 * 独立 owner 档；状态机 pending→matched/diff→posted→paid（异常出口 returned）。
 */
@Data
@Accessors(chain = true)
public class FePartnerInvoice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String invoiceNo;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    private String poNo;
    private String receiptNo;
    /** 开票数量 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal qty;
    /** 开票单价（万元/件） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal unitPrice;
    /** 税率（0-1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal taxRate;
    /** 开票日期 yyyy-MM-dd */
    private String invoiceDate;
    /** 账期天数 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private Integer termDays;
    /** pending/matched/diff/posted/returned/paid */
    private String status;
    /** 抵扣项 JSON 数组 [{type,amount,note}] */
    @JsonSerialize(using = JsonTextSerializer.class)
    private String deductions;
    /** 补票场景：挂账但付款挂起 */
    private Boolean paymentSuspended;
    /** 处理留痕动作 match/supplement/return/post */
    private String handleAction;
    private String handledBy;
    /** 处理日期 yyyy-MM-dd */
    private String handledAt;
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