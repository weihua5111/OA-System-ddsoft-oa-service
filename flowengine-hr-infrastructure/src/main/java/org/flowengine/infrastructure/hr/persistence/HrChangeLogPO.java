package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 人事变更留痕持久化对象（表 hr_change_log）。
 *
 * <p>规范 R1/R2（ADR-0006）：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 * 列集与剥离前域实体逐字一致：仅 @TableName + @TableId(ASSIGN_ID)，无 fill/@TableLogic/@Version，
 * 逻辑删与乐观锁由仓储实现显式处理。
 */
@Data
@Accessors(chain = true)
@TableName("hr_change_log")
public class HrChangeLogPO {

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 实体类型（employee / onboarding / contract 等） */
    private String entity;

    /** 实体 id */
    private Long entityId;

    /** 实体名称（冗余展示） */
    private String entityName;

    /** 变更字段名 */
    private String field;

    /** 变更前值（契约 before 字段，避开保留字；敏感字段写入侧掩码） */
    private String beforeValue;

    /** 变更后值（契约 after 字段） */
    private String afterValue;

    /** 来源单据标识（单号/id） */
    private String sourceDoc;

    /** 操作人姓名（展示用；登录账号在 create_by） */
    private String operator;

    /** 操作来源 IP */
    private String ip;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    private String delFlag;

    /** 租户 id */
    private String tenantId;

    /** 内部乐观锁列：只写不改，无对外修改路径，不暴露 */
    private Integer revision;

    private String createBy;

    /** 变更时间（契约 time 字段映射 create_time 列，照 partner follow 口径） */
    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
