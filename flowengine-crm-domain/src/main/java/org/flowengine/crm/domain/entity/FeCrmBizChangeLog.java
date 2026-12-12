package org.flowengine.crm.domain.entity;

import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 业务变更流水。
 *
 * <p>：订单转移要写操作日志；
 * 客户详情的「归属记录」「操作日志」两个页签要按业务对象查历史；
 * 客户动态要输出「跟进 / 资料 / 商机 / 订单 / 联系人」五类条目 ——
 * 这三件事要的是同一种数据，落在同一张 fe_crm_biz_change_log 表上。
 *
 * <p>各建一张同义表的后果是「查变更记录要查两张表」，
 * 而且两张表的字段形状会慢慢分叉，最后没人说得清哪张才是权威。
 *
 * <p><b>只增不改</b>：流水一旦写下就不改写。改了就没有审计价值了。
 *
 * <p>本实体为纯 POJO，<b>不带任何 MyBatis 注解</b>；
 * 表映射在 infrastructure 侧的 FeCrmBizChangeLogPO + Converter。
 */
@Data
@Accessors(chain = true)
public class FeCrmBizChangeLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 里按字符串输出，避免 JS number 丢精度 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 业务对象类型：customer / lead / contact / opportunity / order */
    private String bizType;

    /** 业务对象主键 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 业务对象名称（冗余，列表直接显示） */
    private String bizName;

    /** 变更类型：transfer / owner_change / field_change / followup / create / other */
    private String changeType;

    /** 变更的字段名（资料变更时填，如 ownerName） */
    private String changeField;

    /** 变更前的值（文本化） */
    private String oldValue;

    /** 变更后的值（文本化） */
    private String newValue;

    /** 变更原因（转移时必填） */
    private String reason;

    /** 操作人 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long operatorId;

    /** 操作人姓名（冗余） */
    private String operatorName;

    /** 操作人部门 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 逻辑删除标记：0 有效 / 1 已删除 */
    private String delFlag;

    /** 租户号 */
    private String tenantId;

    /** 变更时间 */
    private LocalDateTime createTime;

    /** 更新时间 */
    private LocalDateTime updateTime;
}
