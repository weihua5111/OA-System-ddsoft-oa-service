package org.flowengine.crm.application.cmd;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 商机命令对象。
 * 20261026-chenweihua：只承载业务列，审计列（createBy/createTime/updateBy/updateTime/
 * delFlag/tenantId/version）由服务端维护，前端提交一律忽略 —— 前端能改审计列的话，
 * 「谁在什么时候建的这条商机」就成了可以被伪造的东西。
 *
 * <p><b>products / team 用 Object 承接</b>：前端按契约 §2.1 提交的是数组，
 * 但历史数据里也可能已是 JSON 文本。用 Object 承接后由应用层统一序列化，
 * 两种提交形态都能落库；写成 String 的话数组会在反序列化阶段直接报错。
 */
@Data
public class OpportunityCmd {

    /** 主键，修改时必填 */
    private Long id;

    /** 商机编号，留空由服务端按雪花 id 生成 */
    private String oppNo;

    /** 商机名称 */
    private String oppName;

    /** 所属客户 */
    private Long customerId;

    /** 客户名称（冗余列） */
    private String customerName;

    /** 联系人 */
    private Long contactId;

    /** 联系人姓名（冗余列） */
    private String contactName;

    /** 商机金额 */
    private BigDecimal amount;

    /** 销售阶段：initial / need / quote / negotiate / won / lost */
    private String stage;

    /** 赢率百分比 0~100 */
    private Integer probability;

    /** 商机状态：open / won / lost */
    private String status;

    /** 产品报价（契约 §2.1 形状的数组，或 JSON 文本） */
    private Object products;

    /** 预计成交日期 */
    private LocalDate expectedCloseDate;

    /** 实际成交日期 */
    private LocalDate actualCloseDate;

    /** 输单原因 */
    private String lossReason;

    /**
     * 商机来源。
     * 20261030-chenweihua（BP-09）：口径与线索 / 客户来源一致
     * （visit / phone / online / referral / exhibition / other）。
     */
    private String source;

    /**
     * 商机分类。
     * 20261030-chenweihua（BP-09）：new_customer / old_customer / channel / inquiry。
     */
    private String category;

    /**
     * 商机类型。
     * 20261030-chenweihua（BP-09）：product / service / renew。
     */
    private String oppType;

    /** 最后跟进时间（由写跟进回写，也可由表单显式指定） */
    private LocalDateTime lastFollowupTime;

    /** 下次跟进时间 */
    private LocalDateTime nextFollowupTime;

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
