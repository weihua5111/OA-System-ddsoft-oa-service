package org.flowengine.partner.application.cmd;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * 开票入参（契约 02 卷 §2.4 POST /partner/settlement/invoice，附录 A.100.2 Invoice）。
 *
 * <p>兼容两种命名：契约 {@code supplierId/price} 与前端 demo {@code partnerId/unitPrice}，
 * 二者皆可（supplierId 优先）。status/deductions/paymentSuspended/处理留痕为系统维护字段，
 * 不接受客户端入参。修改仅允许「待匹配」发票的基础信息（见服务实现）。</p>
 *
 * @author flowengine
 */
@Data
public class PartnerInvoiceCmd implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（修改必带） */
    private Long id;
    /** 乐观锁版本号（修改必带） */
    private Integer version;

    /** 发票号（必填，重复不可入账） */
    private String invoiceNo;
    /** 供应商伙伴 id（契约命名，优先） */
    private Long supplierId;
    /** 供应商伙伴 id（demo 命名） */
    private Long partnerId;
    /** 关联采购订单号（必填，须为已登记的参考 PO） */
    private String poNo;
    /** 关联收货单号（必填，须归属上述 PO） */
    private String receiptNo;
    private BigDecimal qty;
    /** 开票单价（万元/件，demo 命名，优先） */
    private BigDecimal unitPrice;
    /** 开票单价（契约命名） */
    private BigDecimal price;
    /** 税率（0–1，须在法定档位内） */
    private BigDecimal taxRate;
    /** 开票日期 yyyy-MM-dd（必填） */
    private String invoiceDate;
    /** 账期天数（不能为负，缺省 0） */
    private Integer termDays;
    private String remark;

    /** 归属（可选覆盖，缺省当前登录人/部门） */
    private Long ownerId;
    private String ownerName;
    private Long deptId;
    private String deptName;
}