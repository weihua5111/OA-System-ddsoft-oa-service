package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM 聊天回复（is_default=1 表示不匹配回复）
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_im_helper_reply")
public class ImHelperReply implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Integer pattern;
    private String patternType;
    private String selectedId;
    private String selectedName;
    private String priorityLevel;
    private String statisticsSwitch;
    private String wordContent;
    private String menus;
    private String datas;
    private String applactions;
    private String flows;
    private String articles;
    private String files;
    /** 0-普通 1-不匹配回复 */
    private String isDefault;
    private Long tenantId;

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