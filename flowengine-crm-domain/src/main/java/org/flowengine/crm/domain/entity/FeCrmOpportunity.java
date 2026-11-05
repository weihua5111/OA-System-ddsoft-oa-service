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
 * CRM 商机。
 * 20261026-chenweihua：商机是销售管道的唯一载体，客户、联系人、产品报价都挂在它下面；
 * 订单由商机转出（转出后商机置赢单），所以商机一旦赢单就不再是「还在谈的单子」。
 *
 * <p><b>金额用 BigDecimal</b>：报价要按分累加，double 的二进制误差会在多产品汇总时
 * 出现 0.01 级别的偏差，前端展示与合同金额对不上。
 *
 * <p><b>客户名 / 联系人名冗余落库</b>：列表页要展示客户与联系人，逐行回查关联表就是 N+1，
 * 关联表一多就把列表页拖垮；冗余列在写入那一刻取一次，之后直接读。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>，表映射在 infrastructure 侧的
 * FeCrmOpportunityPO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmOpportunity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 里按字符串输出，避免 JS number 丢精度后「按 id 查不到记录」 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 商机编号 */
    private String oppNo;

    /** 商机名称 */
    private String oppName;

    /** 所属客户 */
    private Long customerId;

    /** 客户名称（冗余列，列表页直接读，不回查客户表） */
    private String customerName;

    /** 联系人 */
    private Long contactId;

    /** 联系人姓名（冗余列） */
    private String contactName;

    /** 商机金额 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal amount;

    /** 销售阶段：initial / need / quote / negotiate / won / lost */
    private String stage;

    /** 赢率百分比 0~100 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer probability;

    /** 商机状态：open 进行中 / won 赢单 / lost 输单 */
    private String status;

    /**
     * 产品报价，jsonb 文本（契约 §2.1 形状：productId / productName / price / quantity / amount）。
     * 20261026-chenweihua：出参用 JsonbTextSerializer 还原成数组，前端按契约形状直接用。
     */
    @JsonSerialize(using = JsonbTextSerializer.class)
    private String products;

    /** 预计成交日期 */
    private LocalDate expectedCloseDate;

    /** 实际成交日期 */
    private LocalDate actualCloseDate;

    /** 输单原因 */
    private String lossReason;

    /**
     * 商机来源。
     * 20261030-chenweihua（BP-09）：口径与线索 / 客户来源一致
     * （visit / phone / online / referral / exhibition / other）——
     * 原型《全部商机》的主筛选行与高级搜索面板都有这一位，此前库上没有对应列。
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

    /** 最后跟进时间（由写跟进回写，不做统计回填） */
    private LocalDateTime lastFollowupTime;

    /** 下次跟进时间 */
    private LocalDateTime nextFollowupTime;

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
     * 未跟进天数。
     *
     * <p>20261030-chenweihua（BP-09）：原型的商机列表默认列里有「最后跟进」与「未跟进天数」，
     * 它是「距上次跟进过了多少天」算出来的，不是库里的一列 ——
     * 放在这里算，表格与导出文件里的数字必然一致。
     *
     * <p>口径与客户 / 线索一致：从未跟进过时以创建时间为起点算；
     * 连创建时间都没有（理论上不可能）时返回 0 而不是 null，
     * 因为「未跟进天数」为空会让用户以为是数据缺失。
     */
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

    @JsonSerialize(using = CrmNumberSerializer.class)
    public Integer getNoFollowupDays() {
        LocalDateTime since = lastFollowupTime != null ? lastFollowupTime : createTime;
        if (since == null) {
            return 0;
        }
        long days = java.time.Duration.between(since, LocalDateTime.now()).toDays();
        return (int) Math.max(days, 0);
    }
}
