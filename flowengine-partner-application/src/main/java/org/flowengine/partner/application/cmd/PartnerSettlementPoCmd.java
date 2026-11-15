package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 结算采购订单参考建档入参（契约 02 卷 §2.4，附录 A.100.2 Po）。
 *
 * <p>三单匹配的 PO 基准。poNo 缺省按 SPO2026+序号 生成；status 无（参考数据无状态机）。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerSettlementPoCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    /** 采购订单号（缺省系统生成） */
    private String poNo;
    /** 供应商伙伴 id（必选） */
    private Long partnerId;
    private String itemName;
    private BigDecimal qty;
    /** 采购单价（万元/件） */
    private BigDecimal unitPrice;
    /** 税率（0–1） */
    private BigDecimal taxRate;
    /** 下单日期 yyyy-MM-dd（缺省今天） */
    private String poDate;
    private String remark;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
}