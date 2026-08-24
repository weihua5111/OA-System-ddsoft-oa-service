package org.flowengine.admin.domain.model.recruit.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 招聘信息实体
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("fe_recruit_post")
public class RecruitPostEntity implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 岗位名称 */
    private String postName;

    /** 岗位编码 */
    private String postCode;

    /** 招聘人数 */
    private Integer recruitNum;

    /** 已投递人数 */
    private Integer applyNum;

    /** 薪资范围-最低 */
    private BigDecimal salaryMin;

    /** 薪资范围-最高 */
    private BigDecimal salaryMax;

    /** 薪资单位（月薪/年薪） */
    private String salaryUnit;

    /** 工作地点 */
    private String workAddress;

    /** 职位类型（全职/兼职/实习） */
    private String postType;

    /** 学历要求 */
    private String education;

    /** 工作经验 */
    private String workExperience;

    /** 年龄要求 */
    private String ageRequirement;

    /** 岗位描述 */
    private String postDescription;

    /** 任职要求 */
    private String requirements;

    /** 福利待遇 */
    private String benefits;

    /** 联系方式 */
    private String contact;

    /** 联系邮箱 */
    private String contactEmail;

    /** 联系电话 */
    private String contactPhone;

    /** 招聘状态（0-下架 1-招聘中 2-已招满） */
    private String status;

    /** 置顶状态（0-否 1-是） */
    private String isTop;

    /** 浏览次数 */
    private Integer viewCount;

    /** 发布开始时间 */
    private LocalDateTime publishStartTime;

    /** 发布结束时间 */
    private LocalDateTime publishEndTime;

    /** 备注 */
    private String remark;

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

    /** 招聘状态常量 */
    public static final String STATUS_OFFLINE = "0";
    public static final String STATUS_RECRUITING = "1";
    public static final String STATUS_FULL = "2";

    /** 置顶状态常量 */
    public static final String IS_TOP_NO = "0";
    public static final String IS_TOP_YES = "1";

    /** 职位类型常量 */
    public static final String POST_TYPE_FULL_TIME = "full_time";
    public static final String POST_TYPE_PART_TIME = "part_time";
    public static final String POST_TYPE_INTERN = "intern";

    /** 薪资单位常量 */
    public static final String SALARY_UNIT_MONTH = "month";
    public static final String SALARY_UNIT_YEAR = "year";
}

