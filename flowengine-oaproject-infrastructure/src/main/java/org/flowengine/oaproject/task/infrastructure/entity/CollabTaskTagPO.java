package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务-标签关联（P2-05）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_tag")
public class CollabTaskTagPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private Long tagId;
    private LocalDateTime createTime;

    private String tenantId;
}
