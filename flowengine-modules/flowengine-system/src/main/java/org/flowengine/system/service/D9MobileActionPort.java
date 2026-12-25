package org.flowengine.system.service;

import java.util.Map;

/** 移动端/响应式/企微工作台同源治理入口。 */
public interface D9MobileActionPort {

    Map<String, Object> workbench(String channel, String deviceId, String entryType, String syncCursor);

    Map<String, Object> verifyWecomTicket(String ticket, String timestamp, String nonce, String signature, String secret);

    Map<String, Object> ackSync(String deviceId, String syncCursor, String requestKey);
}
