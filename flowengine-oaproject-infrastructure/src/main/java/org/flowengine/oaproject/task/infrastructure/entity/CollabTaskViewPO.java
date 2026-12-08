package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskView;

/**
 * 用户保存的筛选视图（P3-08）
 *
 */
@Data
@TableName(value = "collab_task_view", autoResultMap = true)
public class CollabTaskViewPO implements CollabTaskView, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long userId;

    private String name;
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String query;

    private LocalDateTime createTime;

    private LocalDateTime updateTime;

    private Integer delFlag;

    private String tenantId;
}
