package org.flowengine.workai.application.cmd;

/**
 * 历史消息包装（应用层端口向前兼容用）。
 *
 * <p>没有直接复用 {@code WaChatMessage}：接口层收到的历史来自浏览器，
 * 需要 role 文本 → 枚举的容错转换，转换放在接口层做，应用层只接收已规范化的消息。
 */
public record WaHistorySlot(String role, String content) {
}
