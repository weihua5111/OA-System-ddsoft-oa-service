package org.flowengine.admin.domain.model.recruit.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 简历实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_resume")
public class ResumeEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 求职者姓名 */
    private String name;

    /** 性别 */
    private String sex;

    /** 年龄 */
    private Integer age;

    /** 联系电话 */
    private String phone;

    /** 邮箱 */
    private String email;

    /** 最高学历 */
    private String education;

    /** 毕业院校 */
    private String school;

    /** 所学专业 */
    private String major;

    /** 工作年限 */
    private Integer workYears;

    /** 当前公司 */
    private String currentCompany;

    /** 当前职位 */
    private String currentPosition;

    /** 期望薪资-最低 */
    private BigDecimal expectedSalaryMin;

    /** 期望薪资-最高 */
    private BigDecimal expectedSalaryMax;

    /** 期望职位 */
    private String expectedPosition;

    /** 期望工作地点 */
    private String expectedLocation;

    /** 简历文件路径 */
    private String resumeFile;

    /** 简历文件名称 */
    private String resumeFileName;

    /** 求职意向岗位ID */
    private Long targetPostId;

    /** 求职意向岗位名称 */
    private String targetPostName;

    /** 个人优势 */
    private String selfEvaluation;

    /** 工作经历 */
    private String workExperience;

    /** 项目经验 */
    private String projectExperience;

    /** 审核状态（0-待审核 1-通过 2-未通过） */
    private String auditStatus;

    /** 审核意见 */
    private String auditOpinion;

    /** 投递时间 */
    private LocalDateTime applyTime;

    /** 面试时间 */
    private LocalDateTime interviewTime;

    /** 备注 */
    private String remark;

    /** 投递用户ID */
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

    /** 审核状态常量 */
    public static final String AUDIT_STATUS_PENDING = "0";
    public static final String AUDIT_STATUS_PASSED = "1";
    public static final String AUDIT_STATUS_REJECTED = "2";
}

