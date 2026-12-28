package org.flowengine.studio.application.ai.url;

/**
 * 20261227-chenweihua STUDIO-AI-22：URL 抓取请求（worker 子进程输入）。
 */
public record UrlCaptureRequest(String runId, String tenantId, Long userId, String url) {
}
