package org.flowengine.oaproject.task.infrastructure.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 任务事项/检查项持久化实体（collab_task_checklist）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Data
@TableName("collab_task_checklist")
public class CollabTaskChecklistPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long taskId;

    private String title;

    /** 0未勾/1已勾 */
    private Integer checked;

    private Integer sortOrder;

    private Long createBy;

    private LocalDateTime createTime;

    @TableLogic
    private Integer delFlag;
}