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
 * CRM 费用。
 * 20261026-chenweihua：费用是被报销单「吃掉」的单据，
 * reimbursementId 回填的是审批通过后的报销单，status 随之从未报销变已报销，
 * 两者必须同时写入 —— 只改其中一个会出现「费用显示已报销但找不到对应报销单」。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmExpense implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，序列化成字符串避免 JS 精度丢失 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 费用单号 */
    private String expenseNo;

    /** 客户 id */
    private Long customerId;

    /** 客户名称（冗余落库） */
    private String customerName;

    /** 商机 id */
    private Long opportunityId;

    /** 商机名称（冗余落库） */
    private String opportunityName;

    /** 订单 id */
    private Long orderId;

    /** travel 差旅 / entertain 招待 / transport 交通 / gift 礼品 / other 其它，见 ExpenseTypeEnum */
    private String expenseType;

    /** 费用金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /** 费用发生日期 */
    private LocalDate expenseDate;

    /** unreimbursed 未报销 / reimbursed 已报销，见 ExpenseStatusEnum */
    private String status;

    /** 关联报销单 id */
    private Long reimbursementId;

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

    /** 费用名称（原型列表默认列） */
    private String expenseName;

    /** 费用描述（与 remark 备注并列） */
    private String description;

    /** 归属部门（财务域「下属」页签按此列收敛） */
    private Long deptId;

}
