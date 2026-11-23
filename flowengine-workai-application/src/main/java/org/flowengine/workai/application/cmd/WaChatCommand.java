package org.flowengine.workai.application.cmd;

import org.flowengine.workai.domain.model.WaChatMessage;

import java.util.List;

/**
 * 一次对话请求的应用层入参。
 *
 * <p>history 只放「本轮之前」的消息，当前输入单独用 content 传 ——
 * 两者混在一个列表里，服务端就分不清「用户刚输入的那句」和「历史里的同一句」，
 * 上下文裁剪与幂等都会失去依据。
 */
public record WaChatCommand(
        String providerKey,
        String modelKey,
        String content,
        List<WaChatMessage> history,
        String skillLabel) {
}
