package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM 开场白
 *
 * @author 陈伟华
 */
@Data
@Accessors(chain = true)
@TableName("sys_im_helper_welcome")
public class ImHelperWelcome implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Integer sendMax;
    private Integer conditionType;
    private Integer conditionDayMax;
    private Integer conditionTalkMax;
    private Integer judgeType;
    private String userPositions;
    private String roleList;
    private String deptList;
    private String userList;
    private String wordContent;
    private String menus;
    private String datas;
    private String applactions;
    private String flows;
    private String articles;
    private String files;
    private String meeting;
    private String functions;
    private String selectedId;
    private String selectedName;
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