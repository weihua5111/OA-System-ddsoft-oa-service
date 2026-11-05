package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import org.flowengine.crm.domain.support.CrmFlagSerializer;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.common.JsonbTextSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 订单。
 * 20261026-chenweihua：订单由商机转出或手工创建，是「钱与货」的载体，
 * 因此把订单状态拆成三条互不干涉的线：审批线（order_status）、付款线（pay_status）、
 * 交付线（delivery_status）。三者混在一个状态字段里，改一次付款就会冲掉审批结果。
 *
 * <p><b>order_status 与审批单 status 必须一致</b>：审批单是订单审批的流水凭证，
 * 两边各存一份状态必然出现「审批已通过、订单还在审批中」的分裂，
 * 所以订单状态的取值直接复用审批结果的编码，不另造一套映射。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>，表映射在 infrastructure 侧的
 * FeCrmOrderPO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmOrder implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 里按字符串输出，避免 JS number 丢精度后「按 id 查不到记录」 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 订单编号 */
    private String orderNo;

    /** 订单名称 */
    private String orderName;

    /** 所属客户 */
    private Long customerId;

    /** 客户名称（冗余列，列表页直接读，不回查客户表） */
    private String customerName;

    /** 来源商机 */
    private Long opportunityId;

    /** 来源商机名称（冗余列） */
    private String opportunityName;

    /** 订单金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /**
     * 产品明细，jsonb 文本（契约 §2.1 形状：productId / productName / price / quantity / amount）。
     * 20261026-chenweihua：出参用 JsonbTextSerializer 还原成数组，前端按契约形状直接用。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String products;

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

    /** 协作人，jsonb 文本（契约 §2.1 形状：userId / name） */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String team;

    /** 备注 */
    private String remark;

    /**
     * 已回款金额。
     *
     * <p>20261030-chenweihua（BP-09）：<b>不是订单表上的列</b> —— 订单表只存订单总金额，
     * 回款单在 fe_crm_payment，两者不在一张表里。这个值由应用层按本页订单 id
     * 一次性汇总回填（两次查询，不逐行回查）。
     *
     * <p>没有回款单时是 null 而不是 0：「还没回过款」与「回款 0 元」是两件事，
     * 填 0 会让页面显示成「已回款 ¥0」，看着像已结清。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal paidAmount;

    /**
     * 已开票金额。
     *
     * <p>20261030-chenweihua（BP-09）：同 {@link #paidAmount}，由 fe_crm_invoice 汇总。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal invoicedAmount;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 版本号 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer version;

    private Long createBy;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    /**
     * 1 置顶。
     *
     * <p>20261105-chenweihua（BP-14）：原型《客户列表》《销售线索》《公共线索》《全部商机》
     * 《全部订单》《回款管理》《公海客户》《垃圾客户》的行内动作与底栏「更多操作」里都有
     * 「置顶 / 置顶记录」，此前因库里没有对应字段只能如实提示「后端未接入」。
     * 现在补上 is_top 标记列：置顶的记录在列表里排最前（与 is_key 重点客户同性质的标志位）。
     */
    @JsonSerialize(using = CrmFlagSerializer.class)
    private String isTop;

}
