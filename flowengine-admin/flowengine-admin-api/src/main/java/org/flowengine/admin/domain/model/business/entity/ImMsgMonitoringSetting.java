package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM设置 - 聊天监控配置（设置页 8.4）
 * <p>对应前端 im-config.vue 的 monitoringSet 配置项，前端通过 /admin/imMsgMonitoringSetting/* 读写。</p>
 *
 * @author WorkBuddy
 */
@Data
@Accessors(chain = true)
@TableName("im_msg_monitoring_setting")
public class ImMsgMonitoringSetting implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（前端以 msgMonitoringId 作为删除主键） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long msgMonitoringId;

    private Integer msgMonitoringType;
    private String msgMonitoringTypeId;
    private String msgMonitoringTypeName;
    private Integer msgQuiltMonitoringType;
    private String msgQuiltMonitoringTypeId;
    private String msgQuiltMonitoringTypeName;
    private String msgMonitoringIsDalete;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;
    @TableLogic
    private String delFlag;
}
