package org.flowengine.system.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.flowengine.system.domain.vo.LoginTemplateConfigVo;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 单个登录模板配置 BO
 *
 * @author 陈伟华
 * @date 2026-08-12
 */
@Data
@AutoMapper(target = LoginTemplateConfigVo.class)
public class LoginTemplateConfigBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 模板 ID：system / default / feishu / modern / darktech / minimal / gradient / custom */
    private String templateId;

    // ── 品牌区 ──
    /** logo 图片 URL */
    private String logoUrl;
    /** logo 点击跳转链接 */
    private String logoLink;
    /** 系统名称 */
    private String systemName;
    /** 系统名称点击跳转 */
    private String systemNameLink;

    // ── 背景与配图 ──
    /** 背景图 URL */
    private String backgroundImageUrl;
    /** 装饰插画 URL */
    private String illustrationUrl;

    // ── 文案 ──
    /** 欢迎语 */
    private String welcomeText;
    /** 用户名占位文字 */
    private String usernamePlaceholder;
    /** 密码占位文字 */
    private String passwordPlaceholder;
    /** 登录按钮文字 */
    private String loginButtonText;
    /** 记住我文字 */
    private String rememberMeText;
    /** 忘记密码文字 */
    private String forgetPasswordText;
    /** 忘记密码跳转链接 */
    private String forgetPasswordLink;
    /** 注册文字 */
    private String registerText;
    /** 注册跳转链接 */
    private String registerLink;

    // ── 第三方登录 ──
    /** 「其他登录方式」标题 */
    private String thirdPartyTitle;
    /** 微信登录启用 */
    private Boolean wechatEnabled;
    /** 微信图标 URL */
    private String wechatIcon;
    /** 微信登录跳转链接 */
    private String wechatLink;
    /** QQ 登录启用 */
    private Boolean qqEnabled;
    /** QQ 图标 URL */
    private String qqIcon;
    /** QQ 登录跳转链接 */
    private String qqLink;
    /** 微博登录启用 */
    private Boolean weiboEnabled;
    /** 微博图标 URL */
    private String weiboIcon;
    /** 微博登录跳转链接 */
    private String weiboLink;

    // ── 页脚 ──
    /** 页脚文字 */
    private String footerText;
    /** 页脚链接数组 */
    private List<FooterLinkItem> footerLinks;

    // ── 主题色 ──
    /** 主题色（6 位 HEX，如 #165DFF），空字符串表示使用模板默认色 */
    private String primaryColor;

    // ── 全自定义（templateId = custom 时生效，其余模板忽略）──
    /**
     * 自定义登录页路由（站内路径，如 /studio/preview/xxx/yyy）。
     * <p>20261013-chenweihua：未登录访问系统、或登录状态失效时直接落地到该路由，
     * 不经过内置 /login。为空字符串时前端回退到内置登录页。</p>
     */
    private String customRoute;
}
