package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * CRM 客户归属变更流水。
 *
 * <p>：客户详情的「归属记录」页签要展示
 * 「目前归属 / 原来归属 / 客户类型 / 客户状态 / 所属行业 / 保护起始 / 保护截止 /
 * 操作方式 / 操作人 / 操作时间」——
 * 其中客户类型 / 状态 / 行业 / 保护期是变更当时的快照，
 * 不是客户现在的值（客户现在是什么状态，跟三个月前那次归属变更时是什么状态是两件事）。
 *
 * <p><b>与 fe_crm_biz_change_log 不是同一张表的两种用途</b>：
 * 那张表是字段级差异流水（一个字段一条，服务「操作日志」页签），
 * 这张表是一次归属变更一条的快照流水。列形状不同，合并会两边都做不好。
 *
 * <p><b>只增不改</b>：归属流水是审计材料，改写就没有审计价值了。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>；
 * 表映射在 infrastructure 侧的 FeCrmCustomerOwnershipPO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmCustomerOwnership implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 里按字符串输出，避免 JS number 丢精度 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 客户主键 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long customerId;

    /** 客户名称（冗余，列表直接显示） */
    private String customerName;

    /** 变更当时的客户类型快照 */
    private String customerType;

    /** 变更当时的客户状态快照 */
    private String customerStatus;

    /** 变更当时的所属行业快照 */
    private String industry;

    /** 目前归属人主键（变更后） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long ownerId;

    /** 目前归属人姓名（变更后） */
    private String ownerName;

    /** 原来归属人主键（变更前） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long previousOwnerId;

    /** 原来归属人姓名（变更前） */
    private String previousOwnerName;

    /** 变更后是否在公海：1 是 */
    private String isPublic;

    /** 变更当时的保护期起始日 */
    private LocalDate protectStart;

    /** 变更当时的保护期截止日 */
    private LocalDate protectEnd;

    /** 操作方式：create / claim / transfer / to_public / trash / restore / merge */
    private String actionType;

    /** 原因 / 备注 */
    private String reason;

    /** 操作人主键 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 操作人姓名 */
    private String operatorName;

    /** 操作人部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 操作时间 */
    private LocalDateTime operateTime;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
