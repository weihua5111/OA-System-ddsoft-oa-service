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
 * CRM 业绩目标。
 * 20261026-chenweihua：目标回答「这段时间要做出多少业绩」，
 * 范围决定这条目标算谁的账，周期决定目标落在哪一段时间。
 *
 * <p><b>已达成两列是冗余快照而不是录入项</b>：达成情况由统计口径按目标周期回算后回填，
 * 落库只为让列表页不用每次实时聚合。新增目标时随手写一个达成值，
 * 完成率从第一秒起就是假的，而且这类假数据一旦入库就没法与真实成交对账。
 *
 * <p><b>本实体是纯 JavaBean</b>：不带任何表映射注解，表映射与持久化对象都放在基础设施侧。
 */
@Data
@Accessors(chain = true)
public class FeCrmTarget implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 目标编号，留空时由服务端按雪花 id 生成 */
    private String targetNo;

    /** 目标名称 */
    private String targetName;

    /** 目标范围：member 成员目标 / dept 部门目标 / company 公司目标 */
    private String scope;

    /** 指标：amount 成交金额 / customer 新增客户 / opportunity 新增商机 / followup 跟进次数 */
    private String metric;

    /** 目标金额（指标为成交金额时有效） */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal targetAmount;

    /** 目标数量（指标为新增客户/新增商机/跟进次数时有效） */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer targetCount;

    /** 已达成金额：统计口径回填的冗余快照，不是录入项 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private BigDecimal achievedAmount;

    /** 已达成数量：统计口径回填的冗余快照，不是录入项 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer achievedCount;

    /** 目标周期：month 月 / quarter 季 / year 年 */
    private String period;

    /** 目标年份 */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer year;

    /** 目标月份（周期为月时有效，其余为 0） */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer month;

    /** 目标季度（周期为季时有效，其余为 0） */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer quarter;

    /**
     * 归属人 id：范围为成员时是成员本人，范围为部门/公司时是该部门或公司的代表 id。
     * 序列化成字符串，避免前端拿 19 位雪花 id 当 number 用时丢精度。
     */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 归属人姓名（冗余列，列表页直接读，不回查用户表） */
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
