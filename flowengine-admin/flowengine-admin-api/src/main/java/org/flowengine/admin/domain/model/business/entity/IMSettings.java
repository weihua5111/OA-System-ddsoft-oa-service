package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;
import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - IM设置配置实体（小助手/开场白/快捷回复/输入提示）
 */
@Data
@Accessors(chain = true)
@TableName("sys_im_settings")
public class IMSettings implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String configType;
    private String configName;
    private String isEnabled;

    private Integer backgroundType;
    private String backgroundImage;
    private String backgroundColor;
    private String leftBubbleColor;
    private String leftBubbleText;
    private String rightBubbleColor;
    private String rightBubbleText;
    private String logoImage;
    private String robotImage;
    private String receptionList;
    private Integer helpEnabled;
    private String selectedApp;
    private String originMarking;
    private Integer isOpenColumn;
    private String columnId;
    private String columnName;
    private Integer isHistory;
    private Integer isNoLogin;
    private String virtualUserId;
    private String virtualPhoto;

    private Integer sendMax;
    private Integer respMax;
    private Integer conditionType;
    private Integer conditionDay;
    private Integer conditionTalk;
    private Integer judgeType;
    private String wordContent;
    private String menus;
    private String datas;
    private String applications;
    private String flows;
    private String articles;
    private String files;
    private String meeting;
    private String functions;

    private Integer matchType;
    private String matchKeyword;
    private Integer replyType;
    private Integer clickCount;
    private Integer statCount;
    private Integer againstCount;
    private Integer priorityLevel;
    private String replyContent;
    private String replyExpand;

    private String promptKeyword;
    private String promptContent;
    private Integer promptEnabled;

    private String effectiveUser;
    private String effectiveDept;
    private String effectiveRole;

    /** 窗体右边显示类型：userInfo-个人信息，app-应用信息（IM设置 8.1 使用） */
    private String xianshi;
    /** 窗体右边显示权限配置（JSON 字符串，IM设置 8.1 使用） */
    private String authorityManagement;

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

    public static final String CONFIG_TYPE_ASSISTANT = "assistant";
    public static final String CONFIG_TYPE_PROLOGUE = "prologue";
    public static final String CONFIG_TYPE_REPLY = "reply";
    public static final String CONFIG_TYPE_PROMPT = "prompt";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

