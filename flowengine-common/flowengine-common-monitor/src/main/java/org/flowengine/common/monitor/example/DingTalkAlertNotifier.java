package org.flowengine.common.monitor.example;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.monitor.AlertNotification;
import org.flowengine.common.monitor.AlertNotifier;
import org.flowengine.common.monitor.SlowQueryAspect.AlertLevel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

/**
 * 钉钉群机器人告警通知实现
 *
 * <p>将慢查询告警发送到钉钉群聊
 *
 * <p>配置示例（application.yml）：
 * <pre>
 * flowengine:
 *   alert:
 *     dingtalk:
 *       enabled: true
 *       webhook-url: https://oapi.dingtalk.com/robot/send?access_token=xxx
 *       secret: xxx  # 签名密钥（可选）
 *       at-mobiles:
 *         - 13800138000
 *       secret-enabled: false
 * </pre>
 *
 * @author 陈伟华
 * @see AlertNotifier
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DingTalkAlertNotifier implements AlertNotifier {

    private final RestTemplate restTemplate;

    @Value("${flowengine.alert.dingtalk.webhook-url:}")
    private String webhookUrl;

    @Value("${flowengine.alert.dingtalk.enabled:false}")
    private boolean enabled;

    @Value("${flowengine.alert.dingtalk.at-mobiles:}")
    private String[] atMobiles;

    @Override
    public void sendAlert(AlertNotification notification) {
        if (!enabled || webhookUrl == null || webhookUrl.isBlank()) {
            log.warn("[DingTalkAlert] 钉钉告警未启用或未配置 webhook-url");
            return;
        }

        try {
            DingTalkRequest request = buildRequest(notification);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);

            HttpEntity<DingTalkRequest> entity = new HttpEntity<>(request, headers);
            restTemplate.postForEntity(webhookUrl, entity, String.class);

            log.info("[DingTalkAlert] 告警发送成功: {}", notification.getSummary());
        } catch (Exception e) {
            log.error("[DingTalkAlert] 告警发送失败: {}", e.getMessage(), e);
        }
    }

    @Override
    public boolean supports(AlertLevel level) {
        // 仅发送严重级告警到钉钉
        return level == AlertLevel.CRITICAL;
    }

    private DingTalkRequest buildRequest(AlertNotification notification) {
        StringBuilder content = new StringBuilder();
        content.append("### 🛑 FlowEngine 慢查询告警\n\n");
        content.append("> **告警级别**: ").append(notification.getLevel().name()).append("\n\n");
        content.append("---\n\n");
        content.append("| 项目 | 值 |\n");
        content.append("|------|-----|\n");
        content.append("| **描述** | ").append(notification.getDescription()).append(" |\n");
        content.append("| **方法** | ").append(notification.getClassName())
                .append(".").append(notification.getMethodName()).append(" |\n");
        content.append("| **执行时间** | ").append(notification.getExecutionTimeMs()).append("ms |\n");
        content.append("| **阈值** | ").append(notification.getThresholdMs()).append("ms |\n");
        content.append("| **超额** | +")
                .append(notification.getExecutionTimeMs() - notification.getThresholdMs())
                .append("ms |\n");
        content.append("| **时间** | ").append(notification.getOccurTime()).append(" |\n");

        DingTalkRequest request = new DingTalkRequest();
        request.setMsgtype("markdown");
        DingTalkRequest.Markdown markdown = new DingTalkRequest.Markdown();
        markdown.setTitle("FlowEngine 慢查询告警");
        markdown.setText(content.toString());
        request.setMarkdown(markdown);

        if (atMobiles != null && atMobiles.length > 0) {
            DingTalkRequest.At at = new DingTalkRequest.At();
            at.setAtMobiles(java.util.Arrays.asList(atMobiles));
            at.setIsAtAll(false);
            request.setAt(at);
        }

        return request;
    }

    @Override
    public String getName() {
        return "DingTalkAlertNotifier";
    }
}

/**
 * 钉钉请求体
 */
class DingTalkRequest {

    private String msgtype;
    private Markdown markdown;
    private At at;

    public String getMsgtype() {
        return msgtype;
    }

    public void setMsgtype(String msgtype) {
        this.msgtype = msgtype;
    }

    public Markdown getMarkdown() {
        return markdown;
    }

    public void setMarkdown(Markdown markdown) {
        this.markdown = markdown;
    }

    public At getAt() {
        return at;
    }

    public void setAt(At at) {
        this.at = at;
    }

    static class Markdown {
        private String title;
        private String text;

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public String getText() {
            return text;
        }

        public void setText(String text) {
            this.text = text;
        }
    }

    static class At {
        private java.util.List<String> atMobiles;
        private boolean isAtAll;

        public java.util.List<String> getAtMobiles() {
            return atMobiles;
        }

        public void setAtMobiles(java.util.List<String> atMobiles) {
            this.atMobiles = atMobiles;
        }

        public boolean isAtAll() {
            return isAtAll;
        }

        public void setIsAtAll(boolean isAtAll) {
            this.isAtAll = isAtAll;
        }
    }
}
