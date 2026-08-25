package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务协作者/成员持久化实体（collab_task_member）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_member")
public class CollabTaskMemberPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private Long userId;

    private String userName;

    /** teamworker/participant/cc/creator/owner */
    private String roleType;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}