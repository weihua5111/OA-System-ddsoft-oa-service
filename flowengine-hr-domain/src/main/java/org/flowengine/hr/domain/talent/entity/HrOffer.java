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
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 录用 Offer（表 hr_offer，V20261117_11）。
 * 20261117-chenweihua：薪资涉密仅 REC 码+定薪可见口径由应用层控制；薪资落职位 salary_min/salary_max
 * 区间内由应用层校验；accepted 触发入职投影（OFR4 双投影靶）；已过期禁接受按 expire_date（OFR6 过期门靶）；
 * 状态机 draft/pending/sent/accepted/rejected/expired；审批预留对接 Flowable。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_offer")
public class HrOffer implements Serializable {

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

    /** 拟录岗位 sys_post.post_id（契约 postId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /** 拟定职级 hr_job_level.id（契约 levelId；未定级 DTO 空串，落 null 应用层互映射） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long levelId;

    /** 拟定月薪（元/月，契约 salary；落职位 salary_min/salary_max 区间内由应用层校验） */
    private BigDecimal salary;

    /** 拟入职日期 yyyy-MM-dd（契约 entryDate；DTO 空串与 null 应用层互映射，照 B1 可空日期口径） */
    private LocalDate entryDate;

    /** Offer 有效期截止日 yyyy-MM-dd（契约 expireDate；已过期禁接受由应用层校验；DTO 空串与 null 应用层互映射） */
    private LocalDate expireDate;

    /** 状态机（契约逐字）：draft 草稿 / pending 待审批 / sent 已发出 / accepted 已接受 / rejected 已拒绝 / expired 已过期 */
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
