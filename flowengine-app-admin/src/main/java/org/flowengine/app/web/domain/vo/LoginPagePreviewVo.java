package org.flowengine.app.web.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;
import java.util.Map;

/**
 * 登录页预览视图对象 login_page_preview_vo
 */
@Data
public class LoginPagePreviewVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 样式配置 */
    private StyleConfig style;

    /** 功能配置 */
    private FeatureConfig feature;

    /** HTML模板 */
    private String html;

    /** CSS样式 */
    private String css;

    /** JS脚本 */
    private String js;

    @Data
    public static class StyleConfig implements Serializable {
        private static final long serialVersionUID = 1L;

        /** 布局类型(1-左右分栏 2-居中卡片 3-全屏背景) */
        private Integer layoutType;

        /** 背景类型(1-纯色 2-渐变 3-图片 4-视频) */
        private Integer backgroundType;

        /** 背景颜色 */
        private String backgroundColor;

        /** 渐变起始颜色 */
        private String gradientFrom;

        /** 渐变结束颜色 */
        private String gradientTo;

        /** 背景图片URL */
        private String backgroundImage;

        /** 背景视频URL */
        private String backgroundVideo;

        /** Logo位置 */
        private String logoPosition;

        /** 自定义CSS */
        private String customCss;
    }

    @Data
    public static class FeatureConfig implements Serializable {
        private static final long serialVersionUID = 1L;

        /** 是否显示记住我 */
        private Integer showRememberMe;

        /** 是否显示忘记密码 */
        private Integer showForgotPassword;

        /** 是否显示注册 */
        private Integer showRegister;

        /** 是否显示用户协议 */
        private Integer showAgreement;

        /** 社交登录列表 */
        private List<String> socialLoginList;

        /** 是否启用二维码登录 */
        private Integer enableQrCode;

        /** 是否启用人脸登录 */
        private Integer enableFaceLogin;

        /** 用户协议URL */
        private String agreementUrl;

        /** 隐私政策URL */
        private String privacyUrl;
    }
}
