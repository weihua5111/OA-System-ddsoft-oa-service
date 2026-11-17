package org.flowengine.hr.domain.talent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.experimental.Accessors;
import org.flowengine.hr.domain.common.JsonBlockDeserializer;
import org.flowengine.hr.domain.common.JsonBlockSerializer;
import tools.jackson.databind.annotation.JsonDeserialize;
import tools.jackson.databind.annotation.JsonSerialize;
import tools.jackson.databind.ser.std.ToStringSerializer;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 面试记录（表 hr_interview，V20261117_11）。
 * 20261117-chenweihua：候选人×职位×轮次；契约 time 字段映射 interview_time 列
 * （time 为 SQL 类型名，照 B1 punch_time 先例，DTO 空串与 null 应用层互映射）；
 * 终面状态与 Offer 状态自洽由应用层保证；状态机 scheduled/done/passed/failed。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_interview")
public class HrInterview implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 候选人 hr_candidate.id（契约 candidateId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long candidateId;

    /** 应聘职位 hr_job_posting.id（契约 postingId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postingId;

    /** 面试轮次（契约 round，1~3；round 为 PG 非保留字照 B0 先例保留原名） */
    private Integer round;

    /** 面试官 sys_user.user_id（契约 interviewerId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long interviewerId;

    /**
     * 面试时刻 yyyy-MM-dd HH:mm:ss（契约 time 字段映射此列，time 为 SQL 类型名；DTO 空串与 null 应用层互映射）。
     * 20261117-chenweihua 修复轮 R1：@JsonProperty("time") 对齐 talent.ts 契约键——
     * 出参实体透传（HrInterviewController list/detail），无别名则出参 interviewTime 不符契约；
     * Jackson 3（tools.jackson）注解仍用 com.fasterxml.jackson.annotation 包（仓内 JsonIgnore 同先例）。
     */
    @JsonProperty("time")
    private LocalDateTime interviewTime;

    /** 面试地点（契约 location，如：线上面试/总部会议室） */
    private String location;

    /** 状态机（契约逐字）：scheduled 已排期 / done 已完成 / passed 已通过 / failed 未通过 */
    private String status;

    /** 评分数组 JSON 文本 [{dimension, score}]（契约 scores），整块读写；未面评空数组 [] */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String scores;

    /** 面试评价（契约 comment；comment 为 PG 非保留字保留原名；空串原样存取） */
    private String comment;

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
