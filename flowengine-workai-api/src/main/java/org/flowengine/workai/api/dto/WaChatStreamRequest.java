package org.flowengine.workai.api.dto;

import lombok.Data;

import java.util.List;

/**
 * 对话流式请求体。
 *
 * <p>P0 阶段的会话仍是前端内存态（尚未接会话持久化），因此 history 由浏览器随请求带上；
 * 接上 {@code wa_conversation} 之后 history 改为服务端按 conversationId 读取，
 * 这个字段可以保留为「本次请求额外注入的上下文」。
 */
@Data
public class WaChatStreamRequest {

    /** 前端会话 id（当前仅用于 meta 回传，便于前端把流挂回对应气泡） */
    private String conversationId;

    /** 供应商键，例如 aliyun-dev；留空则用默认连接 */
    private String providerKey;

    /** 模型名，例如 qwen3.8-flash；留空则用默认模型 */
    private String modelKey;

    /** 本轮用户输入 */
    private String content;

    /** 本轮之前的历史消息（时间正序） */
    private List<HistoryMessage> history;

    /** 当前选中的技能名称，拼入系统提示 */
    private String skillLabel;

    /** 一条历史消息 */
    @Data
    public static class HistoryMessage {
        /** user / assistant / system */
        private String role;
        /** 正文 */
        private String content;
    }
}
