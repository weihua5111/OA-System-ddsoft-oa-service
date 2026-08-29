package org.flowengine.common.mail.config;

import org.flowengine.common.mail.config.properties.MailProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 邮件模块自动配置
 * <p>MailUtils 的初始化由 ruoyi-common-mail 的 MailConfig 负责，
 * 此类仅保留 flowengine MailProperties 的绑定。
 *
 * @author 陈伟华
 */
@Configuration
@EnableConfigurationProperties(MailProperties.class)
public class MailAutoConfiguration {
}
