package org.flowengine.common.mail.config;

import org.flowengine.common.mail.config.properties.MailProperties;
import org.flowengine.common.mail.utils.MailUtils;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 邮件模块自动配置
 *
 * @author 陈伟华
 */
@Configuration
@EnableConfigurationProperties(MailProperties.class)
public class MailAutoConfiguration {

    /**
     * 将 MailProperties 注入到 MailUtils 静态工具中
     */
    @Bean
    public MailPropertiesInitializer mailPropertiesInitializer(MailProperties mailProperties) {
        return new MailPropertiesInitializer(mailProperties);
    }

    /**
     * MailProperties 初始化器
     * <p>负责将 MailProperties 注入 MailUtils 静态工具
     */
    public static class MailPropertiesInitializer {
        public MailPropertiesInitializer(MailProperties mailProperties) {
            MailUtils.setMailProperties(mailProperties);
        }
    }
}
