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

    // ── 第三方登录 ──
    private String thirdPartyTitle;
    private Boolean wechatEnabled;
    private String wechatIcon;
    private String wechatLink;
    private Boolean qqEnabled;
    private String qqIcon;
    private String qqLink;
    private Boolean weiboEnabled;
    private String weiboIcon;
    private String weiboLink;

    // ── 页脚 ──
    private String footerText;
    private List<FooterLinkItemVo> footerLinks;

    // ── 主题色 ──
    private String primaryColor;

    // ── 全自定义（templateId = custom 时生效，其余模板忽略）──
    /**
     * 自定义登录页路由（站内路径，如 /studio/preview/xxx/yyy）。
     * <p>20261013-chenweihua：未登录访问系统、或登录状态失效时直接落地到该路由，
     * 不经过内置 /login。为空字符串时前端回退内置登录页。</p>
     */
    private String customRoute;
}
