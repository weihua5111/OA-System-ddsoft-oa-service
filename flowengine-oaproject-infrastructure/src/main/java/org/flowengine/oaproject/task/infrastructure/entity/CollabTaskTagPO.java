package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;
import org.flowengine.oaproject.task.domain.model.CollabTaskTag;

/**
 * 任务-标签关联（P2-05）
 *
 */
@Data
@TableName("collab_task_tag")
public class CollabTaskTagPO implements CollabTaskTag, Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private Long tagId;
    private LocalDateTime createTime;

    private String tenantId;
}
