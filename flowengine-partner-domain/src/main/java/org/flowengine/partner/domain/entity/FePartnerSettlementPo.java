package org.flowengine.partner.domain.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.common.core.exception.ServiceException;
import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.partner.domain.common.PartnerNumberSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 结算采购订单参考（结算域，契约 02 §2.4 / 附录 A.100.2，真源 demo/settlement.ts Po）。
 *
 * <p>三单匹配的 PO 基准（数量/单价/税率）。与履约域 fe_partner_purchase_order 形状不同，
 * 结算 Po 仅保留匹配所需的 qty/unitPrice/taxRate，独立 owner 档。
 */
@Data
@Accessors(chain = true)
public class FePartnerSettlementPo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;
    private String poNo;
    @JsonSerialize(using = ToStringSerializer.class)
    private Long partnerId;
    private String itemName;
    /** 采购数量 */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal qty;
    /** 采购单价（万元/件） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal unitPrice;
    /** 税率（0-1） */
    @JsonSerialize(using = PartnerNumberSerializer.class)
    private BigDecimal taxRate;
    /** 下单日期 yyyy-MM-dd */
    private String poDate;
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

    /** 三单匹配参考量价校验：null 视为未填跳过，负数报固定文案；先数量后单价，顺序不可换 */
    public static void validateReferenceNumbers(BigDecimal qty, BigDecimal unitPrice) {
        requireNonNegativeQty(qty);
        requireNonNegativeUnitPrice(unitPrice);
    }

    /** 采购数量不能为负（null 视为未填跳过） */
    public static void requireNonNegativeQty(BigDecimal qty) {
        if (qty != null && qty.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("采购数量不能为负");
        }
    }

    /** 采购单价不能为负（null 视为未填跳过） */
    public static void requireNonNegativeUnitPrice(BigDecimal unitPrice) {
        if (unitPrice != null && unitPrice.compareTo(BigDecimal.ZERO) < 0) {
            throw new ServiceException("采购单价不能为负");
        }
    }

    /** 税率必填（结算单据统一口径）；非空原样返回供调用方落库 */
    public static BigDecimal requireTaxRate(BigDecimal taxRate) {
        if (taxRate == null) {
            throw new ServiceException("请填写税率");
        }
        return taxRate;
    }
}