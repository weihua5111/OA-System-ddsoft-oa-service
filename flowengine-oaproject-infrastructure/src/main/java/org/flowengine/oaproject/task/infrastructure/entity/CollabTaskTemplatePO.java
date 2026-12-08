package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskTemplate;

/**
 * 任务模板（P2-03，snapshot 含子树/检查项/默认值/日期偏移）
 *
 */
@Data
@TableName(value = "collab_task_template", autoResultMap = true)
public class CollabTaskTemplatePO implements CollabTaskTemplate, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String name;

    private String description;

    private Long projectId;
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String snapshot;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String tenantId;
}
