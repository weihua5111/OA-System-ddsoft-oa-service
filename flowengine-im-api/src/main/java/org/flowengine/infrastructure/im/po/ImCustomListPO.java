package org.flowengine.infrastructure.im.po;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM Custom List PO
 *
 * @author 陈伟华
 */
@Data
@TableName("im_custom_list")
public class ImCustomListPO implements Serializable {

    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_UUID)
    private String customListId;

    /** Owner User ID */
    private Long userId;

    /** List Name */
    private String listName;

    /** List Icon URL */
    private String listIcon;

    /** List Color */
    private String listColor;

    /** Sort Order */
    private Integer listOrder;

    /** Is Public */
    private Boolean isPublic;

    /** Allow Search */
    private Boolean allowSearch;

    /** Max Members */
    private Integer maxMembers;

    /** Current Member Count */
    private Integer memberCount;

    /** Photo URL（表无此列，仅领域扩展） */
    @TableField(exist = false)
    private String photo;

    /** Custom List URL */
    @TableField(exist = false)
    private String customListUrl;

    /** URL Type */
    @TableField(exist = false)
    private Integer urlType;

    /** URL Content */
    @TableField(exist = false)
    private String urlContent;

    /** Authority Management */
    @TableField(exist = false)
    private String authorityManagement;

    /** Authority Management Content */
    @TableField(exist = false)
    private String authorityManagementContent;

    /** Num */
    @TableField(exist = false)
    private String num;

    /** Create Time */
    private LocalDateTime createTime;

    /** Update Time */
    private LocalDateTime updateTime;

    @TableLogic
    private String delFlag;

    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    private String remark;
}
