package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM 提示词日志
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_im_helper_reply_log")
public class ImHelperReplyLog implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long imAutoReplyExpandSettingId;
    private Long userId;
    private String userName;
    private String inputContent;
    private String content;
    private String selectedUrl;

    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    @TableLogic
    private String delFlag;
}