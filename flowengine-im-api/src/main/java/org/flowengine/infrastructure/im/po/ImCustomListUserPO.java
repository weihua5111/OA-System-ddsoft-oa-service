package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM Custom List User PO
 *
 * @author 陈伟华
 */
@Data
@TableName("im_custom_list_user")
public class ImCustomListUserPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    /** Custom List ID */
    private String customListId;

    /** User ID */
    private Long userId;

    /** User Name */
    private String userName;

    /** User Avatar */
    private String userAvatar;

    /** Custom Nickname in List */
    private String nickName;

    /** Remark */
    private String remark;

    /** Member Order */
    private Integer memberOrder;

    /** Add Time */
    private LocalDateTime addTime;

    @TableLogic
    private String delFlag;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;
}
