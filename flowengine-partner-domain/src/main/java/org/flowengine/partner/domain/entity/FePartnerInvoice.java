package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.partner.domain.common.JsonTextSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import org.flowengine.partner.domain.enums.PartnerInvoiceStatusEnum;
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

    // ==================== 领域规则（原结算应用服务私有方法，行为与文案逐字不变） ====================

    /** 税率必填：与结算 PO 共用同一判定与文案（三单匹配税率口径单一真源） */
    public static BigDecimal requireTaxRate(BigDecimal taxRate) {
        return FePartnerSettlementPo.requireTaxRate(taxRate);
    }

    /** 单价缺省：unitPrice 优先，其次 price（前端旧字段），均缺按 0 */
    public static BigDecimal resolveUnitPrice(BigDecimal unitPrice, BigDecimal price) {
        BigDecimal value = unitPrice != null ? unitPrice : price;
        return value == null ? BigDecimal.ZERO : value;
    }

    /** 通用桥接状态映射（demo 口径）：待匹配→registered；已匹配/已挂账/已付款→matched；其余→mismatched */
    public String bridgeInvoiceStatus() {
        if (PartnerInvoiceStatusEnum.PENDING.getCode().equals(status)) {
            return "registered";
        }
        if (PartnerInvoiceStatusEnum.MATCHED.getCode().equals(status)
                || PartnerInvoiceStatusEnum.POSTED.getCode().equals(status)
                || PartnerInvoiceStatusEnum.PAID.getCode().equals(status)) {
            return "matched";
        }
        return "mismatched";
    }
}