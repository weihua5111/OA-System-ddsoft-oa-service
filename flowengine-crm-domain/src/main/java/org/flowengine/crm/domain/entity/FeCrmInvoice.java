package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 发票。
 * 20261026-chenweihua：发票只能作废不能删除（status='voided'），
 * 作废态与开具态必须分开存，否则统计口径无法区分「没开票」和「开了又废了」。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmInvoice implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，序列化成字符串避免 JS 精度丢失 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 发票号码 */
    private String invoiceNo;

    /** 发票代码 */
    private String invoiceCode;

    /** 客户 id */
    private Long customerId;

    /** 客户名称（冗余落库） */
    private String customerName;

    /** 订单 id */
    private Long orderId;

    /** 订单号（冗余落库） */
    private String orderNo;

    /** 价税合计金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /** 税额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal taxAmount;

    /** special 专用发票 / normal 普通发票 / electronic 电子发票，见 InvoiceTypeEnum */
    private String invoiceType;

    /** 开票日期 */
    private LocalDate invoiceDate;

    /** issued 已开具 / voided 已作废，见 InvoiceStatusEnum */
    private String status;

    /** 负责人 id */
    private Long ownerId;

    /** 负责人姓名（冗余落库） */
    private String ownerName;

    /** 备注 */
    private String remark;

    private String delFlag;

    private String tenantId;

    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    /** 备注信息（与 remark 票据内容并列） */
    private String remarkInfo;

    /** 订单归属人 id（原型「订单所属人员」列取订单的归属人） */
    private Long orderOwnerId;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

    /**
     * 订单归属人姓名。
     *
     * <p>20261030-chenweihua（BP-11）：按 order_owner_id 取订单归属人的姓名，由应用层回填。
     */
    private String orderOwnerName;

}
