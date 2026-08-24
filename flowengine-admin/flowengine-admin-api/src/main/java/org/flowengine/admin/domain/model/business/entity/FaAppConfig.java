package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - FaApp配置实体（轮播/快捷方式/TabBar）
 */
@Data
@Accessors(chain = true)
@TableName("sys_faapp_config")
public class FaAppConfig implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String configName;
    private String configType;
    private String effectPage;
    private String isEnabled;

    private String carouselItems;
    private Integer carouselAutoPlay;
    private Integer carouselInterval;
    private Integer carouselHeight;
    private String carouselIndicator;
    private String carouselArrow;

    private String quickItems;
    private Integer quickColumns;
    private String quickStyle;
    private Integer quickShowLabel;

    private String tabbarItems;
    private String tabbarPosition;
    private Integer tabbarHeight;
    private String tabbarBgColor;
    private String tabbarActiveColor;
    private String tabbarInactiveColor;

    private String displayStyle;
    private Integer sort;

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

    public static final String CONFIG_TYPE_CAROUSEL = "carousel";
    public static final String CONFIG_TYPE_QUICK = "quick";
    public static final String CONFIG_TYPE_TABBAR = "tabbar";

    public static final String EFFECT_PAGE_HOME = "home";
    public static final String EFFECT_PAGE_SIDEBAR = "sidebar";
    public static final String EFFECT_PAGE_CONTACT = "contact";
    public static final String EFFECT_PAGE_MINE = "mine";
    public static final String EFFECT_PAGE_ARTICLE = "article";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

