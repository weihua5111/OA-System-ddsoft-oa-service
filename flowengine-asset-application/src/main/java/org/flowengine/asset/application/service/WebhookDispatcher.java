package org.flowengine.asset.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.asset.application.dto.AssetContext;
import org.flowengine.asset.application.vo.F0OperationVOs.WebhookResultVO;
import org.flowengine.asset.domain.model.entity.AssetWebhookSub;
import org.flowengine.asset.domain.model.repository.AssetWebhookSubRepository;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Webhook 事件推送。为什么用 JDK HttpClient：避免引入第三方 HTTP 客户端依赖，
 * 推送失败只记录失败次数不抛出，防止外部系统故障回滚本系统业务事务。
 */
@Component
@RequiredArgsConstructor
public class WebhookDispatcher {

    private final AssetWebhookSubRepository webhookRepository;
    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5)).build();

    /** 向订阅该事件的 Webhook 推送；返回成功/失败计数。 */
    public WebhookResultVO dispatch(AssetContext ctx, String eventType, String payload) {
        List<AssetWebhookSub> subs = webhookRepository.findByStatus(ctx.tenantId(), "ACTIVE");
        WebhookResultVO result = new WebhookResultVO();
        int total = 0, success = 0, failed = 0;
        for (AssetWebhookSub sub : subs) {
            if (!subscribes(sub.getEventTypes(), eventType)) {
                continue;
            }
            total++;
            try {
                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(sub.getEndpointUrl()))
                        .timeout(Duration.ofSeconds(10))
                        .header("Content-Type", "application/json")
                        .header("X-Webhook-Event", eventType == null ? "" : eventType)
                        .POST(HttpRequest.BodyPublishers.ofString(payload == null ? "{}" : payload))
                        .build();
                HttpResponse<String> resp = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() >= 200 && resp.statusCode() < 300) {
                    success++;
                    sub.setLastPushAt(LocalDateTime.now());
                    sub.setFailCount(0);
                } else {
                    failed++;
                    sub.setFailCount((sub.getFailCount() == null ? 0 : sub.getFailCount()) + 1);
                }
            } catch (Exception e) {
                failed++;
                sub.setFailCount((sub.getFailCount() == null ? 0 : sub.getFailCount()) + 1);
            }
            webhookRepository.save(sub);
        }
        result.setTotal(total);
        result.setSuccess(success);
        result.setFailed(failed);
        return result;
    }

    /** "*" 表示订阅全部事件，否则按逗号分隔精确匹配。 */
    private boolean subscribes(String eventTypes, String eventType) {
        if (eventTypes == null || eventTypes.isBlank() || "*".equals(eventTypes.trim())) {
            return true;
        }
        if (eventType == null) {
            return false;
        }
        for (String part : eventTypes.split(",")) {
            if (eventType.equalsIgnoreCase(part.trim())) {
                return true;
            }
        }
        return false;
    }
}
