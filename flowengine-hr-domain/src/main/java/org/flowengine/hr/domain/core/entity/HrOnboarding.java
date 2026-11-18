package org.flowengine.hr.domain.core.entity;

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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 入职单（表 hr_onboarding，V20261117_01）。
 * 20261117-chenweihua：checklist/attachments 是 JSON 整块 text 列，实体用 String 整块读写。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_onboarding")
public class HrOnboarding implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 候选人 id（招聘域，可空：直接录入） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long candidateId;

    /** 候选人姓名 */
    private String name;

    /** 联系电话 */
    private String phone;

    /** 拟入职部门 sys_dept.dept_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long deptId;

    /** 拟入职岗位 sys_post.post_id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long postId;

    /** 拟定职级 hr_job_level.id */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long levelId;

    /** 拟入职日期 yyyy-MM-dd */
    private LocalDate plannedEntryDate;

    /** 工号（生效时回填，唯一性由服务端收敛） */
    private String employeeNo;

    /** 生效建档员工 sys_user.user_id（入职生效回写；草稿/未生效为空；V20261117_03 补列） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 试用期月数 */
    private Integer probationMonths;

    /** 定薪（元/月） */
    private BigDecimal salary;

    /** 入职清单 JSON 文本 [{item, done, owner}]，整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String checklist;

    /** 附件 JSON 文本 [{name, url}]，整块读写 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String attachments;

    /** 单据状态（契约 status 字段映射此列）：draft / pending / approved / rejected / cancelled / effected */
    // 20261117-chenweihua B4-T4：@JsonProperty("status") 对齐 core.ts HrDocBase.status 契约键（approvalStatus→status 出参别名）。
    @JsonProperty("status")
    private String approvalStatus;

    /** 审批流程实例 id（审批预留，对接 Flowable 前恒空） */
    private String processInstanceId;

    /** 审批人 */
    private String approvedBy;

    /** 审批时间 */
    private LocalDateTime approvedTime;

    /** 审批意见 */
    private String approvalComment;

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
