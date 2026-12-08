package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskAutomation;

/**
 * 自动化规则（P2-12）
 *
 */
@Data
@TableName(value = "collab_task_automation", autoResultMap = true)
public class CollabTaskAutomationPO implements CollabTaskAutomation, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String name;

    private Long projectId;

    private String triggerType;

    private String actionType;

    private Integer enabled;
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String triggerConfig;

    @TableField(typeHandler = JsonbTypeHandler.class)
    private String actionConfig;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String tenantId;
}
