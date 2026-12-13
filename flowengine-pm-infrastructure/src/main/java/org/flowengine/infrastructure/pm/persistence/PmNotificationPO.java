package org.flowengine.infrastructure.pm.persistence;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;
import lombok.experimental.Accessors;

/** pm_notification 持久化对象（M4 pm P2b：表映射注解只允许出现在基础设施侧，列集与纯化前实体逐字一致）。 */
@Data
@Accessors(chain = true)
@TableName("pm_notification")
public class PmNotificationPO {
    

    @TableId(type = IdType.ASSIGN_ID)
    
    private Long id;

    private Long userId;
    private Long projectId;
    private String eventType;
    private String title;
    private String content;
    private String targetType;
    private Long targetId;
    private String isRead;

    private String tenantId;

    private String createBy;

    private LocalDateTime createTime;

    private String updateBy;

    private LocalDateTime updateTime;

    private String delFlag;
}
