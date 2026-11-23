package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 发票命令对象。
 * 20261026-chenweihua：字段对齐 fe_crm_invoice 的业务列（审计列由框架填充，前端不提交）。
 *
 * <p>status 服务端不采信前端传值 —— 已开具的发票只能通过「作废」动作变成已作废，
 * 直接改 status 会让作废动作失去唯一入口，统计口径随即失真。
 */
@Data
public class InvoiceCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 发票号码 */
    private String invoiceNo;

    /** 发票代码 */
    private String invoiceCode;

    /** 客户 id */
    private Long customerId;

    /** 客户名称 */
    private String customerName;

    /** 订单 id */
    private Long orderId;

    /** 订单号 */
    private String orderNo;

    /** 价税合计金额 */
    private BigDecimal amount;

    /** 税额 */
    private BigDecimal taxAmount;

    /** 发票类型 */
    private String invoiceType;

    /** 开票日期 */
    private LocalDate invoiceDate;

    /** 状态（服务端忽略前端传值） */
    private String status;

    /** 负责人 id */
    private Long ownerId;

    /** 负责人姓名 */
    private String ownerName;

    /** 备注 */
    private String remark;

    /**
     * 备注信息（原型列表里的独立列，与「票据内容」remark 并列）。
     *
     * <p>20261123-chenweihua：实体/表有列、Cmd 没收 —— 表单一填就会丢。
     */
    private String remarkInfo;
}
