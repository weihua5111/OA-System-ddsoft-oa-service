package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM设置 - 消息存储时长配置（设置页 8.2）
 * <p>对应前端 im-config.vue 的 msgSaveTime 配置项，前端通过 /admin/imMsgSaveSetting/* 读写。</p>
 *
 * @author WorkBuddy
 */
@Data
@Accessors(chain = true)
@TableName("im_msg_save_setting")
public class ImMsgSaveSetting implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（前端以 msgSaveId 作为删除主键） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long msgSaveId;

    private Integer msgSaveType;
    private String msgSaveTypeId;
    private String msgSaveTypeName;
    private Integer msgSaveLongTime;
    private Integer msgSaveUnit;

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
