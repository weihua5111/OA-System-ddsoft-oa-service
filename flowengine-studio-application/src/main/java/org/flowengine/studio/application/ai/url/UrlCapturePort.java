package org.flowengine.studio.application.ai.url;

/**
 * 20261227-chenweihua STUDIO-AI-22：受控 URL 抓取端口（生产实现为独立 node/Chromium 子进程，单测可替换 Fake）。
 */
public interface UrlCapturePort {

    UrlCaptureResult capture(UrlCaptureRequest request, UrlCancelHandle cancelHandle);
}
