package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - APP页面配置实体
 */
@Data
@Accessors(chain = true)
@TableName("sys_app_page_config")
public class AppPageConfig implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String configName;
    private String effectPage;
    private String configType;
    private String isEnabled;

    private String pageTitle;
    private String titleColor;
    private String titleAlign;

    private String copywritingTitle;
    private String copywritingContent;
    private String copywritingColor;

    private Integer showUserAvatar;
    private Integer showUserName;
    private Integer showUserDept;
    private String avatarUrl;

    private Integer moduleNewsEnabled;
    private Integer moduleScheduleEnabled;
    private Integer moduleApprovalEnabled;
    private Integer moduleMessageEnabled;
    private Integer moduleContactEnabled;
    private Integer moduleServiceEnabled;

    private String layoutType;
    private Integer columnsCount;
    private Integer itemSpacing;
    private String backgroundColor;
    private String backgroundImage;
    private Integer borderRadius;

    private String effectiveUser;
    private String effectiveDept;
    private String effectiveRole;

    private String content;
    private Integer sort;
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

    public static final String EFFECT_PAGE_HOME = "home";
    public static final String EFFECT_PAGE_SIDEBAR = "sidebar";
    public static final String EFFECT_PAGE_CONTACT = "contact";
    public static final String EFFECT_PAGE_MINE = "mine";

    public static final String CONFIG_TYPE_TITLE = "title";
    public static final String CONFIG_TYPE_COPYWRITING = "copywriting";
    public static final String CONFIG_TYPE_USER_INFO = "userInfo";
    public static final String CONFIG_TYPE_MODULE_SWITCH = "moduleSwitch";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

