package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskAutomationLog;

/**
 * 自动化执行日志（P2-12）
 *
 */
@Data
@TableName("collab_task_automation_log")
public class CollabTaskAutomationLogPO implements CollabTaskAutomationLog, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long ruleId;

    private Long taskId;

    private String result;

    private String message;
    private LocalDateTime createTime;

    private String tenantId;
}
