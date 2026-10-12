package org.flowengine.common.web.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 验证码 配置属性
 *
 * @author 陈伟华
 */
@Data
@ConfigurationProperties(prefix = "captcha")
public class CaptchaProperties {

    /**
     * 是否启用验证码。
     *
     * <p>20261012-chenweihua：默认 false（本地开发免读图），并允许配置缺失时降级为关闭。
     * 原字段为 {@code Boolean} 且无初始值，一旦 yml 漏写 {@code captcha.enable}
     * 就会是null，{@code captchaProperties.getEnable()} 在 if 判断中自动拆箱 → NPE，
     * 表现为登录接口 500 而不是「验证码关闭」，极难定位。
     * 改成 primitive boolean + 字段默认值后：配置缺项 = 关闭（安全的开发默认值），
     * 不会再出现拆箱异常。
     *
     * <p>⚠️ 副作用：Lombok 对 primitive boolean 生成的读取方法名是 {@code isEnable()} 而非
     * {@code getEnable()}。所有调用点必须用 {@code isEnable()}，照旧名写会编译失败。
     */
    private boolean enable = false;

    /**
     * 验证码类型
     */
    private String type;

    /**
     * 数字验证码位数
     */
    private Integer numberLength;

    /**
     * 字符验证码长度
     */
    private Integer charLength;
}
