package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * 订单命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略 —— 前端能改审计列的话，
 * 「谁在什么时候建的这条订单」就成了可以被伪造的东西。
 *
 * <p><b>products / team 用 Object 承接</b>：前端按契约 §2.1 提交的是数组，
 * 但历史数据里也可能已是 JSON 文本。用 Object 承接后由应用层统一序列化，
 * 两种提交形态都能落库；写成 String 的话数组会在反序列化阶段直接报错。
 */
@Data
public class OrderCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 订单编号，留空由服务端按雪花 id 生成 */
    private String orderNo;

    /** 订单名称 */
    private String orderName;

    /** 所属客户 */
    private Long customerId;

    /** 客户名称（冗余列） */
    private String customerName;

    /** 来源商机 */
    private Long opportunityId;

    /** 来源商机名称（冗余列） */
    private String opportunityName;

    /** 订单金额 */
    private BigDecimal amount;

    /** 产品明细（契约 §2.1 形状的数组，或 JSON 文本） */
    private Object products;

    /** 订单状态：unsubmitted / approving / approved / revoked / rejected / returned */
    private String orderStatus;

    /** 付款状态：unpaid / partial / paid */
    private String payStatus;

    /** 交付状态：undelivered / delivering / delivered */
    private String deliveryStatus;

    /** 下单日期 */
    private LocalDate orderDate;

    /** 交付日期 */
    private LocalDate deliveryDate;

    /** 负责人 */
    private Long ownerId;

    /** 负责人姓名（冗余列） */
    private String ownerName;

    /** 归属部门 */
    private Long deptId;

    /** 协作人（契约 §2.1 形状的数组，或 JSON 文本） */
    private Object team;

    /** 备注 */
    private String remark;
}
