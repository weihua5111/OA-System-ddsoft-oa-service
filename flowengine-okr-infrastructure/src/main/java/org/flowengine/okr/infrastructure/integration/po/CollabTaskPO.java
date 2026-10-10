package org.flowengine.okr.infrastructure.integration.po;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.experimental.Accessors;

import java.time.LocalDateTime;

/**
 * 任务表只读投影（collab_task）。
 *
 * <p>20261010-chenweihua：<b>本 PO 是 OKR 域对 collab_task 的唯一触点</b>，
 * 且只声明 OKR 实际用到的列（collab_task 共 45 列，这里只取 13 列）。
 *
 * <p><b>为什么只取 13 列而不是全表</b>：任务域正在演进（9 态 / 聚合根 4 态并存），
 * 声明未使用的列等于给自己埋「任务域改字段名 → OKR 编译不过」的雷。
 * 按需投影，任务域动别的列时这里不受影响。
 *
 * <p><b>为什么放在 integration.po 而不是 persistence 包</b>：persistence 包放的是 OKR 自己的
 * fe_okr_* 表映射；本类映射的是<b>别的域</b>的表，物理上隔离，便于评审时一眼区分
 * 「这是外域依赖」。
 *
 * <p>字段类型严格对齐实测 DDL（F10 教训：不照抄任何现成 PO）：del_flag 是 integer（非 char），
 * 时间列是 timestamp without time zone，owner_id/dept_id/project_id 均为 bigint。
 */
@Data
@Accessors(chain = true)
@TableName("collab_task")
public class CollabTaskPO {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String taskNo;

    private String title;

    private String description;

    /** 任务状态，9 态整数码 */
    private Integer status;

    private Integer priority;

    private Integer progress;

    private Long ownerId;

    private Long deptId;

    private Long projectId;

    private LocalDateTime planStart;

    private LocalDateTime planEnd;

    private LocalDateTime dueDate;

    private LocalDateTime completeTime;

    private LocalDateTime createTime;

    /** 逻辑删除标记：integer 0/1，与 fe_okr_* 的 char '0' 不同 */
    @TableField("del_flag")
    private Integer delFlag;
}
