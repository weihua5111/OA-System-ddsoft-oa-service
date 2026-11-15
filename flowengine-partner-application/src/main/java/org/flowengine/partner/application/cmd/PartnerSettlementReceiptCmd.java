package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 结算收货单参考建档入参（契约 02 卷 §2.4，附录 A.100.2 Receipt）。
 *
 * <p>三单匹配的收货基准，receiptNo 必须归属某参考 PO。receiptNo 缺省按 SGR2026+序号 生成。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerSettlementReceiptCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    /** 收货单号（缺省系统生成） */
    private String receiptNo;
    /** 所属采购订单号（必选，须为已登记的参考 PO） */
    private String poNo;
    /** 供应商伙伴 id（缺省随 PO 继承） */
    private Long partnerId;
    private BigDecimal qty;
    /** 验收单价（万元/件） */
    private BigDecimal unitPrice;
    /** 收货日期 yyyy-MM-dd（缺省今天） */
    private String receiptDate;
    private String warehouse;
    private String remark;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
}