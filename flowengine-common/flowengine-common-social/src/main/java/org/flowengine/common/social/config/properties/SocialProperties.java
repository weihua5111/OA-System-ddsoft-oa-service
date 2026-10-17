package org.flowengine.common.social.config.properties;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.Map;

/**
 * Social 配置属性
 *
 * <p><b>20261017-修复启动失败</b>：本类原先同时标注 {@code @Component}，
 * 而 {@link org.flowengine.common.social.config.SocialAutoConfiguration} 上有
 * {@code @EnableConfigurationProperties(SocialProperties.class)}
 * （且该自动配置已在 {@code META-INF/spring/...AutoConfiguration.imports} 中注册），
 * 于是同一个类型被注册成<b>两个</b> Bean。
 * {@code AuthController} 与 {@code SocialAuthStrategy} 都用
 * {@code @RequiredArgsConstructor} 按类型构造器注入它，
 * 一旦走到这里就会抛 {@code NoUniqueBeanDefinitionException}。
 *
 * <p><b>修法</b>：去掉 {@code @Component}，只保留 {@code @ConfigurationProperties}，
 * 交由 {@code SocialAutoConfiguration} 的 {@code @EnableConfigurationProperties} 唯一注册。
 * 所有注入点都是按类型注入，Bean 改名不影响。
 *
 * @author thiszhc
 */
@Data
@ConfigurationProperties(prefix = "justauth")
public class SocialProperties {

    /**
     * 授权类型
     */
    private Map<String, SocialLoginConfigProperties> type;

}
