package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - 应用分类/专业应用/快捷应用配置实体
 */
@Data
@Accessors(chain = true)
@TableName("sys_app_business_config")
public class AppBusinessConfig implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String configType;
    private String configName;
    private Long parentId;
    private String appName;
    private String appIcon;
    private String webIcon;
    private String appGroup;
    private String linkType;
    private String linkUrl;
    private String openMode;
    private String isShow;
    private Integer isDefault;
    private Integer sort;

    private String groupName;
    private String groupIcon;
    private String gridStyle;
    private String listStyle;
    private String pcShow;
    private String appShow;
    private String title;
    private String briefIntro;
    private String displayDiagram;
    private String backgroundImage;

    private String img;
    private String img1;
    private String img2;
    private String appList;
    private String userList;
    private String deptList;
    private String roleList;

    private String effectiveUser;
    private String effectiveDept;
    private String effectiveRole;

    private String content;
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

    public static final String CONFIG_TYPE_APP_CLASSIFY = "appClassify";
    public static final String CONFIG_TYPE_MAJOR_APP = "majorApp";
    public static final String CONFIG_TYPE_QUICKLY_APP = "quicklyApp";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

