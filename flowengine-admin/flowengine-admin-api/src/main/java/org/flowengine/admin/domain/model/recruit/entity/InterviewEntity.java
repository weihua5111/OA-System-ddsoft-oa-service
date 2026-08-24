package org.flowengine.admin.domain.model.recruit.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面试安排实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_interview")
public class InterviewEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 简历ID */
    private Long resumeId;

    /** 求职者姓名 */
    private String candidateName;

    /** 联系电话 */
    private String candidatePhone;

    /** 求职岗位 */
    private String targetPosition;

    /** 面试时间 */
    private LocalDateTime interviewTime;

    /** 面试地点 */
    private String interviewLocation;

    /** 面试官ID */
    private Long interviewerId;

    /** 面试官姓名 */
    private String interviewerName;

    /** 面试官联系方式 */
    private String interviewerContact;

    /** 面试类型（0-初试 1-复试 2-终面） */
    private String interviewType;

    /** 面试状态（0-待面试 1-已通过 2-未通过 3-已取消） */
    private String status;

    /** 面试结果 */
    private String result;

    /** 备注 */
    private String remark;

    /** 简历ID（冗余字段，方便查询） */
    private Long postId;

    /** 投递人ID */
    private Long userId;

    /** 租户ID */
    private Long tenantId;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    /** 面试类型常量 */
    public static final String INTERVIEW_TYPE_FIRST = "0";
    public static final String INTERVIEW_TYPE_SECOND = "1";
    public static final String INTERVIEW_TYPE_FINAL = "2";

    /** 面试状态常量 */
    public static final String STATUS_PENDING = "0";
    public static final String STATUS_PASSED = "1";
    public static final String STATUS_REJECTED = "2";
    public static final String STATUS_CANCELLED = "3";
}

