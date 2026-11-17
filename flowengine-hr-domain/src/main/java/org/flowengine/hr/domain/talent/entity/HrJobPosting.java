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
import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 职位发布（表 hr_job_posting，V20261117_11）。
 * 20261117-chenweihua：招聘需求对外发布；薪资区间 numeric(12,2) 元/月，
 * 展示侧薪资掩码（hr:payroll:salary:view）与 Offer 薪资落区间校验由应用层控制；
 * 状态机 open/paused/closed。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_job_posting")
public class HrJobPosting implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 来源招聘需求 hr_recruit_demand.id（契约 demandId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long demandId;

    /** 职位名称（契约 title，种子取岗位名投影） */
    private String title;

    /** 岗位职责 JD（契约 jd，长文本，不作查询过滤） */
    private String jd;

    /** 任职要求（契约 requirements，长文本，不作查询过滤） */
    private String requirements;

    /** 薪资区间下限（元/月，契约 salaryMin） */
    private BigDecimal salaryMin;

    /** 薪资区间上限（元/月，契约 salaryMax；Offer 薪资落区间内由应用层校验） */
    private BigDecimal salaryMax;

    /** 工作地（契约 location，如：北京） */
    private String location;

    /** 招聘渠道（契约 channel，种子中文枚举逐字）：内推 / 猎头 / 招聘网站 / 校园招聘 */
    private String channel;

    /** 状态机（契约逐字）：open 招聘中 / paused 已暂停 / closed 已关闭 */
    private String status;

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
