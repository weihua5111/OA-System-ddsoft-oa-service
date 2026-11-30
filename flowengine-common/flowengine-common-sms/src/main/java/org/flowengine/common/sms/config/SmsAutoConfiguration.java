package org.flowengine.common.sms.config;

import jakarta.annotation.PostConstruct;
import org.dromara.sms4j.api.dao.SmsDao;
import org.dromara.sms4j.provider.factory.BeanFactory;
import org.flowengine.common.sms.config.properties.SmsCaptchaProperties;
import org.flowengine.common.sms.core.SmsCaptchaSender;
import org.flowengine.common.sms.core.dao.PlusSmsDao;
import org.flowengine.common.sms.handler.SmsExceptionHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 短信配置类
 *
 * <p> {@link SmsCaptchaProperties} 与 {@link SmsCaptchaSender}，
 * 让短信验证码有可用的发送通道（此前 {@code GET /resource/sms/code} 直接返回「不支持」）。</p>
 *
 */
@AutoConfiguration
@EnableConfigurationProperties(SmsCaptchaProperties.class)
public class SmsAutoConfiguration {

    /**
     * 关闭 SMS4J 自带的开机 ASCII Banner（V 3.3.5 那段图形，System.out 直出）。
     *
     * <p>WHY 写在这里而不是 yml：SMS4J 3.3.5 的 {@code SmsConfig.isPrint} 没有配置绑定——
     * 该类无 {@code @ConfigurationProperties}，全仓库也没有从 Environment 调 setter 的路径，
     * {@code BeanFactory.getSmsConfig()} 是懒创建的默认 {@code true}。
     * 因此 {@code sms4j.is-print: false} 这类键不生效，必须在 {@code ContextRefreshedEvent}
     * （{@code SmsMainConfig#init} 打印 Banner 的时机）之前改内存值。</p>
     *
     * <p>@PostConstruct 在配置类 bean 创建阶段执行，早于 refresh 完成，时序满足要求。
     * 升级 SMS4J 后若其支持配置开关，可移除本方法并改回 yml。</p>
     */
    @PostConstruct
    void disableSms4jBanner() {
        BeanFactory.getSmsConfig().setIsPrint(false);
    }

    @Primary
    @Bean
    public SmsDao smsDao() {
        return new PlusSmsDao();
    }

    /**
     * 异常处理器
     */
    @Bean
    public SmsExceptionHandler smsExceptionHandler() {
        return new SmsExceptionHandler();
    }

    /**
     * 短信验证码发送器
     */
    @Bean
    @ConditionalOnMissingBean
    public SmsCaptchaSender smsCaptchaSender(SmsCaptchaProperties properties) {
        return new SmsCaptchaSender(properties);
    }

}
