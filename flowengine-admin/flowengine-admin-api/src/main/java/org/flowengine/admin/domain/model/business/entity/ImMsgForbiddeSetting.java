package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM设置 - 禁用IM配置（设置页 8.6）
 * <p>对应前端 im-config.vue 的 forbiddenSet 配置项，前端通过 /admin/imMsgForbiddeSetting/* 读写。</p>
 *
 * @author WorkBuddy
 */
@Data
@Accessors(chain = true)
@TableName("im_msg_forbidde_setting")
public class ImMsgForbiddeSetting implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（前端以 msgForbiddenId 作为删除主键） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long msgForbiddenId;

    private Integer msgForbiddenType;
    private String msgForbiddenTypeId;
    private String msgForbiddenTypeName;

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
