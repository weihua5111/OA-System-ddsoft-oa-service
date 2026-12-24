package org.flowengine.system.domain;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/** D2-02-01 collab-task 任务生命周期：taskId 维度的一行受控记录。 */
@Data
@TableName("sys_collab_task_lifecycle")
public class SysD2CollabTaskLifecycle implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;
    private String tenantId;
    private Long ownerId;
    private String bizKey;
    private String status;
    private String payloadJson;
    private String cardsJson;
    private String requestKey;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
