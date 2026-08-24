package org.flowengine.common.mail.utils;

import cn.hutool.core.util.StrUtil;
import jakarta.mail.*;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.mail.config.properties.MailProperties;

import java.util.Properties;

/**
 * 邮件工具类
 *
 * @author 陈伟华
 */
@Slf4j
public class MailUtils {

    private static MailProperties mailProperties;

    public static void setMailProperties(MailProperties properties) {
        MailUtils.mailProperties = properties;
    }

    private MailUtils() {
    }

    /**
     * 发送文本邮件
     *
     * @param to      收件人邮箱
     * @param subject 主题
     * @param content 内容
     */
    public static void sendText(String to, String subject, String content) {
        send(to, subject, content, false);
    }

    /**
     * 发送HTML邮件
     *
     * @param to      收件人邮箱
     * @param subject 主题
     * @param content HTML内容
     */
    public static void sendHtml(String to, String subject, String content) {
        send(to, subject, content, true);
    }

    /**
     * 发送邮件
     *
     * @param to      收件人邮箱
     * @param subject 主题
     * @param content 内容
     * @param isHtml  是否为HTML格式
     */
    private static void send(String to, String subject, String content, boolean isHtml) {
        if (mailProperties == null || !mailProperties.isEnabled()) {
            log.warn("邮件功能未启用或未配置");
            return;
        }

        try {
            Properties props = new Properties();
            props.put("mail.smtp.host", mailProperties.getHost());
            props.put("mail.smtp.port", mailProperties.getPort());
            props.put("mail.smtp.auth", "true");

            if (mailProperties.isSsl()) {
                props.put("mail.smtp.ssl.enable", "true");
                props.setProperty("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
                props.setProperty("mail.smtp.socketFactory.port", String.valueOf(mailProperties.getPort()));
            }

            Session session = Session.getInstance(props, new Authenticator() {
                @Override
                protected PasswordAuthentication getPasswordAuthentication() {
                    return new PasswordAuthentication(mailProperties.getUsername(), mailProperties.getPassword());
                }
            });

            MimeMessage message = new MimeMessage(session);
            message.setFrom(new InternetAddress(mailProperties.getFrom()));
            message.setRecipients(Message.RecipientType.TO, InternetAddress.parse(to));
            message.setSubject(subject);

            if (isHtml) {
                message.setContent(content, "text/html;charset=" + mailProperties.getDefaultEncoding());
            } else {
                message.setText(content, mailProperties.getDefaultEncoding());
            }

            Transport.send(message);
            log.info("邮件发送成功: to={}, subject={}", to, subject);

        } catch (Exception e) {
            log.error("邮件发送失败: to={}, error={}", to, e.getMessage());
            throw new RuntimeException("邮件发送失败: " + e.getMessage(), e);
        }
    }

    /**
     * 发送文本邮件（简单版本）
     *
     * @param to      收件人邮箱
     * @param subject 主题
     * @param content 内容
     * @return 是否发送成功
     */
    public static boolean sendTextQuietly(String to, String subject, String content) {
        try {
            sendText(to, subject, content);
            return true;
        } catch (Exception e) {
            log.error("邮件发送失败: to={}, error={}", to, e.getMessage());
            return false;
        }
    }
}
