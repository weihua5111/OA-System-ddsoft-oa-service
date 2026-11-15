package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 自动化执行日志（P2-12）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_automation_log")
public class CollabTaskAutomationLogPO implements Serializable {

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
