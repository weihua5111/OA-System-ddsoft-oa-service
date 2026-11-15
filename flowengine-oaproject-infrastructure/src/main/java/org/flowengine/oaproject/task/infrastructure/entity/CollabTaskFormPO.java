package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.baomidou.mybatisplus.annotation.TableField;
import org.flowengine.common.mybatis.handler.JsonbTypeHandler;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 公开任务收集表单（P2-15）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName(value = "collab_task_form", autoResultMap = true)
public class CollabTaskFormPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String name;

    private String token;

    private Long projectId;

    private Integer enabled;
    @TableField(typeHandler = JsonbTypeHandler.class)
    private String fieldMapping;

    private Long createBy;

    private LocalDateTime createTime;

    private Integer delFlag;

    private String tenantId;
}
