package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 资源清理历史记录实体
 */
@Data
@Accessors(chain = true)
@TableName("sys_monitor_cleanup_history")
public class SysMonitorCleanupHistory implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String cleanupType;
    private Integer beforeThreadCount;
    private Integer afterThreadCount;
    private Integer cleanedCount;
    private Long beforeMemory;
    private Long afterMemory;
    private Long cleanedMemory;
    private String triggerMethod;
    private String status;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableLogic
    private String delFlag;

    public static final String TYPE_AUTO = "AUTO";
    public static final String TYPE_MANUAL = "MANUAL";
}
