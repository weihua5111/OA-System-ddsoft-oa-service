package org.flowengine.hr.domain.talent.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.fasterxml.jackson.annotation.JsonIgnore;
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
import java.time.LocalDateTime;

/**
 * 绩效任务（表 hr_perf_task，V20261117_11）。
 * 20261117-chenweihua：方案×员工×期间；自评→上级评→校准→确认状态机
 * pending/selfDone/managerDone/calibrated/confirmed；同期间同人生成去重由应用层保证；
 * grade 阈值 S≥90/A≥80/B≥70/C≥60/D&lt;60 冻结（gradeOf 由应用层），未评 DTO 空串原样存取不转 null；
 * 本人自助查看页面/接口侧强制本人。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_perf_task")
public class HrPerfTask implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 所属绩效方案 hr_perf_plan.id（契约 planId） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long planId;

    /** 被考核员工 sys_user.user_id（契约 userId；本人自助查看页面/接口侧强制本人） */
    @JsonSerialize(using = ToStringSerializer.class)
    private Long userId;

    /** 考核期间（契约 period：季度 yyyy-Qn 如 2026-Q4 / 月度 yyyy-MM；period 为 PG 非保留字保留原名） */
    private String period;

    /** 指标明细快照 JSON 文本 [{indicatorId, target, actual, score, weight}]（契约 items），整块读写；score/weight 百分数口径 */
    @JsonSerialize(using = JsonBlockSerializer.class)
    @JsonDeserialize(using = JsonBlockDeserializer.class)
    private String items;

    /** 自评总分（百分数 0~100 一位小数，契约 selfScore；未自评 0） */
    private BigDecimal selfScore;

    /** 上级评总分（百分数 0~100 一位小数，契约 managerScore；=Σscore×weight/100 由应用层算，未评 0） */
    private BigDecimal managerScore;

    /** 绩效等级（契约 grade：S/A/B/C/D，gradeOf 阈值冻结由应用层判；未评 DTO 空串原样存取不转 null） */
    private String grade;

    /** 状态机（契约逐字）：pending 待自评 / selfDone 已自评 / managerDone 已上级评 / calibrated 已校准 / confirmed 已确认 */
    private String status;

    /** OKR 引用标识（契约 okrRef，如 OKR-U1-2026-Q4；无引用空串原样存取） */
    private String okrRef;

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
