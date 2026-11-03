package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * CRM 营销活动。
 * 20261026-chenweihua：活动是一次有起止时间、有预算的营销投放，
 * 状态只能经状态流转接口变更 —— 绕过状态机直接改状态，会留下「预算已花但状态还是未开始」的活动，
 * 事后对账时看不出这笔钱花在哪个阶段的投放上。
 *
 * <p><b>本实体是纯 JavaBean</b>：不带任何表映射注解，表映射与持久化对象都放在基础设施侧。
 */
@Data
@Accessors(chain = true)
public class FeCrmCampaign implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 活动编号，留空时由服务端按雪花 id 生成 */
    private String campaignNo;

    /** 活动名称 */
    private String campaignName;

    /** 活动类型（如线上活动 / 线下活动 / 渠道活动，契约未枚举故自由填写） */
    private String campaignType;

    /** 活动开始时间 */
    private LocalDateTime startTime;

    /** 活动结束时间 */
    private LocalDateTime endTime;

    /** 活动状态：not_started 未开始 / doing 进行中 / finished 已结束 / locked 已锁定 / void 已作废 */
    private String status;

    /** 活动预算 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal budget;

    /** 实际花费 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal actualCost;

    /** 目标触达人数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer targetCount;

    /** 实际触达人数 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer actualCount;

    /** 活动内容 */
    private String content;

    /** 活动小结（= 详情页「总结信息」里的总结描述） */
    private String summary;

    /** 活动地址 */
    private String address;

    /** 预计收入 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal expectedIncome;

    /**
     * 实际收入。
     * 20261030-chenweihua：只有负责人做了「总结活动」才有值，未总结时为 0；
     * 与实际花费一起算出实际回报率，页面上据此区分「还没总结」与「总结后收益为零」。
     */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal actualIncome;

    /** 参与人员姓名，逗号分隔（展示列，不参与筛选） */
    private String participants;

    /** 总结人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long summaryBy;

    /** 总结人姓名 */
    private String summaryByName;

    /** 总结时间；为空表示尚未总结 */
    private LocalDateTime summaryTime;

    /** 负责人 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 负责人姓名（冗余列，列表页直接读） */
    private String ownerName;

    /** 归属部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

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
}
