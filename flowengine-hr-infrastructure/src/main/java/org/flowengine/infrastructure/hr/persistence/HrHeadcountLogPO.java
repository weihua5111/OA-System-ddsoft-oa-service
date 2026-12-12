package org.flowengine.infrastructure.hr.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 编制调整留痕持久化对象（表 hr_headcount_log）。
 *
 * <p>规范 R1/R2（ADR-0006）：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 JavaBean。
 * 列集与剥离前域实体逐字一致：仅 @TableName + @TableId(ASSIGN_ID)，无 fill/@TableLogic/@Version，
 * 逻辑删与乐观锁由仓储实现显式处理。
 */
@Data
@Accessors(chain = true)
@TableName("hr_headcount_log")
public class HrHeadcountLogPO {

    /** 主键（雪花 ID，应用层生成，序列化为字符串避免前端精度丢失） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** 所属编制 hr_headcount.id */
    private Long headcountId;

    /** 部门（冗余，编制删除后仍可追溯） */
    private Long deptId;

    /** 岗位（冗余） */
    private Long postId;

    /** 编制年度（冗余） */
    private Integer year;

    /** 调整前人数 */
    private Integer beforeCount;

    /** 调整后人数 */
    private Integer afterCount;

    /** 调整原因 */
    private String reason;

    /** 操作人姓名（展示用；登录账号在 create_by） */
    private String operator;

    /** 备注 */
    private String remark;

    /** 逻辑删除标志（0 存在 1 删除；显式 UPDATE，不用 @TableLogic） */
    private String delFlag;

    /** 租户 id */
    private String tenantId;

    /** 内部乐观锁列：只写不改，无对外修改路径，不暴露 */
    private Integer revision;

    private String createBy;

    /** 调整时间（业务字段，映射 create_time 列） */
    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;
}
