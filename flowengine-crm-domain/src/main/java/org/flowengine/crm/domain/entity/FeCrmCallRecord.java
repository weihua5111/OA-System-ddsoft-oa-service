package org.flowengine.crm.domain.entity;

import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.crm.domain.support.CrmNumberSerializer;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * CRM 通话记录。
 * 20261026-chenweihua：通话记录回答「这件事跟谁通过电话沟通过」，
 * 关联的业务对象与对象名称都要冗余落库 —— 事后再回查业务表，
 * 对方改名或删单之后这条通话记录就指不回任何东西了。
 *
 * <p><b>call_time 不采信前端传值之外的任何来源</b>：它是这条记录的业务时刻，
 * 列表按时间倒序展示与「某段时间内的通话量」统计都落在这一列上。
 *
 * <p>本实体是纯 JavaBean，不带任何表映射注解（领域层红线 R1/R3）。
 */
@Data
@Accessors(chain = true)
public class FeCrmCallRecord implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 雪花主键，JSON 侧按字符串输出，避免 JS number 丢精度后按 id 查不到记录 */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 通话编号，留空时由服务端按雪花 id 生成 */
    private String callNo;

    /** 关联业务类型：lead / customer / opportunity / order，见 FollowBizTypeEnum */
    private String bizType;

    /** 关联业务对象 id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long bizId;

    /** 关联业务对象名称（冗余落库，不回查关联表） */
    private String bizName;

    /** 主叫人 id（系统内发起通话的人） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long callerId;

    /** 主叫人姓名 */
    private String callerName;

    /** 被叫号码 */
    private String calleePhone;

    /** 呼叫方向：in 呼入 / out 呼出，见 CallRecordDirectionEnum */
    private String direction;

    /** 通话时长（秒） */
    @JsonSerialize(using = CrmNumberSerializer.class)
    private Integer duration;

    /** 接通状态：connected 已接通 / no_answer 未接通，见 CallRecordStatusEnum */
    private String status;

    /** 录音地址 */
    private String recordUrl;

    /** 通话时间 */
    private LocalDateTime callTime;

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
