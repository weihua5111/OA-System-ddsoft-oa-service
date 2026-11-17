package org.flowengine.hr.domain.talent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.Data;
import lombok.experimental.Accessors;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 招聘需求（表 hr_recruit_demand，V20261117_11）。
 * 20261117-chenweihua：部门×岗位×人数；超编需 overReason 特批说明（与 hr_headcount 编制比对由应用层判）；
 * 状态机 draft/pending/recruiting/closed；审批预留对接 Flowable；
 * 契约 createBy/createTime 落公共列（实体公共列照 B1/B2 加 @JsonIgnore，出参由应用层组装）。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_recruit_demand")
public class HrRecruitDemand implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 用人部门 sys_dept.dept_id（契约 deptId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 招聘岗位 sys_post.post_id（契约 postId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /** 需求人数（契约 headcount；与 hr_headcount 编制比对判超编由应用层） */
    private Integer headcount;

    /** 期望到岗截止日 yyyy-MM-dd（契约 deadline） */
    private LocalDate deadline;

    /** 招聘原因（契约 reason，如：业务扩张补充人手/离职补员） */
    private String reason;

    /** 超编特批说明（契约 overReason；超编时必填由应用层校验，未超编空串原样存取） */
    private String overReason;

    /** 状态机（契约逐字）：draft 草稿 / pending 待审批 / recruiting 招聘中 / closed 已关闭 */
    private String status;

    /** 审批流程实例 id（契约 processInstanceId；审批预留，对接 Flowable 前恒空，DTO 空串与 null 应用层互映射） */
    private String processInstanceId;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    @JsonIgnore
    private String delFlag;

    /** 租户 id */
    @JsonIgnore
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    @JsonIgnore
    private String createBy;

    @JsonIgnore
    private LocalDateTime createTime;

    @JsonIgnore
    private String updateBy;

    @JsonIgnore
    private LocalDateTime updateTime;
}
