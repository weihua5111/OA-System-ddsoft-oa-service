package org.flowengine.system.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 单个登录模板配置 VO
 *
 * @author 陈伟华
 * @date 2026-08-12
 */
@Data
public class LoginTemplateConfigVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 模板 ID */
    private String templateId;

    // ── 品牌区 ──
    private String logoUrl;
    private String logoLink;
    private String systemName;
    private String systemNameLink;

    /** 无 logo 图片时占位块显示的文字（各模板默认为 SOFT / S） */
    private String logoText;

    // ── 背景与配图 ──
    private String backgroundImageUrl;
    private String illustrationUrl;

    // ── 文案 ──
    private String welcomeText;
    private String usernamePlaceholder;
    private String passwordPlaceholder;
    private String loginButtonText;
    private String rememberMeText;
    private String forgetPasswordText;
    private String forgetPasswordLink;
    private String registerText;
    private String registerLink;

    /** 表单主标题（如「登录到您的账户」），空则不渲染该行 */
    private String formTitle;
    /** 表单副标题，空则不渲染该行 */
    private String formSubtitle;
    /** 品牌区标语后缀，拼在系统名之后 */
    private String brandTagline;
    /** 品牌区描述（\n 换行），现代分栏版 / 渐变玻璃版左侧展示 */
    private String heroDesc;
    /** 品牌区特性列表，空列表表示不渲染该区块 */
    private List<String> featureItems;
    /** 用户名输入框上方标签文字 */
    private String usernameLabel;
    /** 密码输入框上方标签文字 */
    private String passwordLabel;
    /** 注册行前缀文字（如「还没有账号？」） */
    private String registerPrefix;

    // ── 第三方登录 ──
    private String thirdPartyTitle;
    private Boolean wechatEnabled;
    private String wechatIcon;
    private String wechatLink;
    private String wechatText;
    private Boolean qqEnabled;
    private String qqIcon;
    private String qqLink;
    private String qqText;
    private Boolean weiboEnabled;
    private String weiboIcon;
    private String weiboLink;
    private String weiboText;

    // ── 页脚 ──
    private String footerText;
    private List<FooterLinkItemVo> footerLinks;
    /** 页脚「技术支持」文字，为空则不渲染 */
    private String techSupportText;
    /** 页脚「技术支持」跳转链接 */
    private String techSupportLink;

    // ── 主题色 ──
    private String primaryColor;

    // ── 京东风格版专属文案（templateId = darktech 时生效）──
    private String helpText;
    private String tabPasswordText;
    private String tabSmsText;
    private String qrTitle;
    private String qrDesc;
    private String qrTip;
    private String qrImageUrl;

    // ── 全自定义（templateId = custom 时生效，其余模板忽略）──
    /**
     * 自定义登录页路由（站内路径，如 /studio/preview/xxx/yyy）。
     * <p>20261013-chenweihua：未登录访问系统、或登录状态失效时直接落地到该路由，
     * 不经过内置 /login。为空字符串时前端回退内置登录页。</p>
     */
    private String customRoute;
}
