package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM设置 - 全局禁言配置（设置页 8.5）
 * <p>对应前端 im-config.vue 的 msgjinYanSet 配置项，前端通过 /admin/imMsgJinyanSetting/* 读写。</p>
 *
 * @author WorkBuddy
 */
@Data
@Accessors(chain = true)
@TableName("im_msg_jinyan_setting")
public class ImMsgJinyanSetting implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    /** 主键（前端以 msgJinyanId 作为删除主键） */
    @TableId(type = IdType.ASSIGN_ID)
    private Long msgJinyanId;

    private Integer msgJinyanType;
    private String msgJinyanTypeId;
    private String msgJinyanTypeName;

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
