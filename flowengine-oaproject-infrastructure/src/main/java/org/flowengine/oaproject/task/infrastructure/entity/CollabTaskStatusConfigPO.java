package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskStatusConfig;

/**
 * 任务状态工作流配置（P2-02）
 *
 */
@Data
@TableName("collab_task_status_config")
public class CollabTaskStatusConfigPO implements CollabTaskStatusConfig, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long projectId;

    private Integer statusCode;

    private String statusName;

    private Integer sortOrder;

    private String transitions;

    private Integer enabled;
    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String tenantId;
}
