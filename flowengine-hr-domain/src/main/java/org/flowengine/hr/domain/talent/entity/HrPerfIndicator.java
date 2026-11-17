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
 * 绩效指标（表 hr_perf_indicator，V20261117_11）。
 * 20261117-chenweihua：取数口径+权重上下限（百分数 0~100）；方案引用时权重须落区间且合计 100
 * 由应用层校验（PP2 权重 90 校验靶）；适用序列中文枚举照 B0 hr_job_level.sequence 逐字。
 *
 * <p>实体直映（@TableName/@TableId ASSIGN_ID，照模块脚手架口径）；
 * id 雪花 Long + ToStringSerializer 字符串出参（Long 外键同）；JSON 整块 text 列用 String；
 * date 列 LocalDate、timestamp 列 LocalDateTime、numeric 列 BigDecimal、boolean 列 Boolean。
 */
@Data
@Accessors(chain = true)
@TableName("hr_perf_indicator")
public class HrPerfIndicator implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    @JsonSerialize(using = ToStringSerializer.class)
    private Long id;

    /** 指标名称（契约 name，如：业绩目标/OKR 关键结果） */
    private String name;

    /** 取数与评分口径说明（契约 definition，长文本，不作查询过滤） */
    private String definition;

    /** 取数方式（契约 dataSource 逐字）：manual 手工录入 / system 系统取数 / okr OKR 引用 */
    private String dataSource;

    /** 权重下限（百分数 0~100，契约 weightMin，如 5/10） */
    private BigDecimal weightMin;

    /** 权重上限（百分数 0~100，契约 weightMax，如 60） */
    private BigDecimal weightMax;

    /** 适用序列（契约 sequence，中文枚举照 B0 hr_job_level 逐字）：管理 / 专业 / 技术 / 操作 */
    private String sequence;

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
