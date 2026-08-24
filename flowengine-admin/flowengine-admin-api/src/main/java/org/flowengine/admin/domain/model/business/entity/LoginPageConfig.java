package org.flowengine.admin.domain.model.business.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.experimental.Accessors;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 个人设置 - 登录页配置实体
 * 
 * @author ChenWeihua
 */
@Data
@Accessors(chain = true)
@TableName("sys_login_page_config")
public class LoginPageConfig implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    // ==================== 主键 ====================
    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    // ==================== 配置信息 ====================
    /** 配置名称 */
    private String configName;

    /** 配置类型，style-样式，background-背景，info-公司信息 */
    private String configType;

    // ==================== 启用状态 ====================
    /** 是否启用，0-禁用，1-启用 */
    private String isEnabled;

    // ==================== 登录方式配置 ====================
    /** 账户登录是否启用 */
    private Integer accountLoginEnabled;

    /** 手机登录是否启用 */
    private Integer mobileLoginEnabled;

    /** 微信登录是否启用 */
    private Integer wxLoginEnabled;

    /** QQ登录是否启用 */
    private Integer qqLoginEnabled;

    // ==================== 样式配置 ====================
    /** 登录样式风格 */
    private String loginStyle;

    /** 背景图片URL */
    private String backgroundPicture;

    /** 背景视频URL */
    private String backgroundVideo;

    /** 背景颜色 */
    private String backgroundColor;

    /** Logo图片URL */
    private String logoUrl;

    /** 小图标URL */
    private String smallLogoUrl;

    // ==================== 标题配置 ====================
    /** 标题1 */
    private String title1;

    /** 标题2 */
    private String title2;

    /** 标题3 */
    private String title3;

    /** 标题1对齐方式 */
    private String title1Align;

    /** 标题2对齐方式 */
    private String title2Align;

    // ==================== 颜色配置 ====================
    /** 颜色1 */
    private String color1;

    /** 颜色2 */
    private String color2;

    /** 颜色3 */
    private String color3;

    // ==================== 公司信息配置 ====================
    /** 公司名称 */
    private String companyName;

    /** 公司Logo */
    private String companyLogo;

    /** 公司简介 */
    private String companyIntro;

    /** 公司链接 */
    private String companyLink;

    // ==================== 版权信息 ====================
    /** 版权信息文本 */
    private String copyrightText;

    /** ICP备案号 */
    private String icpNumber;

    // ==================== 安全配置 ====================
    /** 验证码是否启用 */
    private Integer captchaEnabled;

    /** 记住我是否启用 */
    private Integer rememberMeEnabled;

    /** 忘记密码是否启用 */
    private Integer forgetPasswordEnabled;

    /** 注册是否启用 */
    private Integer registerEnabled;

    // ==================== 通用字段 ====================
    /** 内容/备注 */
    private String content;

    /** 排序 */
    private Integer sort;

    /** 租户ID */
    private Long tenantId;

    /** 创建者 */
    @TableField(fill = FieldFill.INSERT)
    private String createBy;

    /** 创建时间 */
    @TableField(fill = FieldFill.INSERT)
    private LocalDateTime createTime;

    /** 更新者 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private String updateBy;

    /** 更新时间 */
    @TableField(fill = FieldFill.INSERT_UPDATE)
    private LocalDateTime updateTime;

    /** 删除标志，0-未删除，1-已删除 */
    @TableLogic
    private String delFlag;

    // ==================== 常量定义 ====================
    public static final String CONFIG_TYPE_STYLE = "style";
    public static final String CONFIG_TYPE_BACKGROUND = "background";
    public static final String CONFIG_TYPE_INFO = "info";

    public static final String ENABLED = "1";
    public static final String DISABLED = "0";
}

