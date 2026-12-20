package org.flowengine.meeting.application.vo;

/**
 * 就绪探测响应，轻量无 DB 查询。
 */
public record InfoVO(String module, String version, boolean ready) {
}
