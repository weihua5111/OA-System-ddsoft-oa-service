package org.flowengine.okr.infrastructure.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;
import java.time.LocalDateTime;

/**
 * 20261010-chenweihua
 * OKR 任务关联持久化对象（fe_okr_task_link）。
 * 规范 §5.3：表映射注解只允许出现在 infrastructure 侧 PO，领域实体保持纯 POJO。
 *
 * <p>规范 §5.7：主键用雪花 ID（@TableId(type = IdType.ASSIGN_ID)）；
 * 条件查询全走 LambdaQueryWrapper，零 XML、零裸 SQL。
 */
@Data
@Accessors(chain = true)
@TableName("fe_okr_task_link")
public class FeOkrTaskLinkPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long keyResultId;

    /**
     * 任务支撑的计划，NULL 表示仅挂 KR（历史数据兼容）。
     * 开发时间：2026-11-10 作者：chenweihua
     */
    private Long planId;

    private Long objectiveId;

    private Long cycleId;

    private Long taskId;

    private String linkType;

    private String milestoneFlag;

    private Integer sortOrder;

    private String delFlag;

    private String tenantId;

    private Integer version;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;
}
