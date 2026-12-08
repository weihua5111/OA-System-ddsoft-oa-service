package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskFieldDef;

/**
 * 任务自定义字段定义（P2-01）
 *
 */
@Data
@TableName(value = "collab_task_field_def", autoResultMap = true)
public class CollabTaskFieldDefPO implements CollabTaskFieldDef, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long projectId;

    private String fieldKey;

    private String fieldName;

    private String fieldType;

    private Integer required;

    private Integer sortOrder;

    private Integer enabled;
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String options;

    private Long createBy;

    private LocalDateTime createTime;

    private Long updateBy;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String tenantId;
}
