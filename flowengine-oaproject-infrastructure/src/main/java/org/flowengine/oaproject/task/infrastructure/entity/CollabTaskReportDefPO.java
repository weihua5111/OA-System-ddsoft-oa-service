package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskReportDef;

/**
 * 自定义报表定义持久化实体（collab_task_report_def，B-P4-01）
 *
 */
@Data
@TableName("collab_task_report_def")
public class CollabTaskReportDefPO implements CollabTaskReportDef, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /** 报表名称 */
    private String name;

    /** 报表配置JSON（图表/维度/指标） */
    private String configJson;

    /** 作用域 all/my/dept/project */
    private String scope;

    /** 关联项目（scope=project 时） */
    private Long projectId;

    /** 创建人 */
    private Long creatorId;

    /** 订阅调度cron（空=不订阅） */
    private String scheduleCron;

    /** 1启用/0停用 */
    private Integer enabled;

    /** 最近一次生成时间 */
    private LocalDateTime lastGenerateTime;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    @TableLogic
    private Integer delFlag;
}