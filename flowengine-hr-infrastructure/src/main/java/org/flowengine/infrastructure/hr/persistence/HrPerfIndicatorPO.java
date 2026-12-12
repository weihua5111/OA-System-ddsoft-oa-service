package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 绩效指标持久化对象（表 hr_perf_indicator）。
 *
 * <p>规范 R1/R2（ADR-0006）：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 * 列集与剥离前域实体逐字一致：仅 @TableName + @TableId(ASSIGN_ID)，无 fill/@TableLogic/@Version，
 * 逻辑删与乐观锁由仓储实现显式处理。
 */
@Data
@Accessors(chain = true)
@TableName("hr_perf_indicator")
public class HrPerfIndicatorPO {

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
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
    private String delFlag;

    /** 租户 id */
    private String tenantId;

    /** 乐观锁版本号：修改必带，仓储显式 WHERE revision 且 SET revision+1（不用 @Version） */
    private Integer revision;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
