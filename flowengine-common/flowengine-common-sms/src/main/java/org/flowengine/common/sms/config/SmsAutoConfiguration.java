package org.flowengine.common.sms.config;

import org.flowengine.common.sms.config.properties.SmsCaptchaProperties;
import org.flowengine.common.sms.core.SmsCaptchaSender;
import org.flowengine.common.sms.core.dao.PlusSmsDao;
import org.flowengine.common.sms.handler.SmsExceptionHandler;
import org.dromara.sms4j.api.dao.SmsDao;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

/**
 * 短信配置类
 *
 * <p>20261020-chenweihua-补 {@link SmsCaptchaProperties} 与 {@link SmsCaptchaSender}，
 * 让短信验证码有可用的发送通道（此前 {@code GET /resource/sms/code} 直接返回「不支持」）。</p>
 *
 * @author Feng
 */
@AutoConfiguration
@EnableConfigurationProperties(SmsCaptchaProperties.class)
public class SmsAutoConfiguration {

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
