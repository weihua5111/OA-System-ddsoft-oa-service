package org.flowengine.application.im.port;

import org.flowengine.application.im.dto.MessageDTO;

/**
 * 20261027-chenweihua：跨端（移动端 appfa）实时推送出口。
 * <p>
 * 两端已统一到同一套原生 IM 表（im_message / im_session / im_group_member），
 * PC 发送后不需要任何写库桥接，只需要把同一条消息额外推给移动端的 SSE 通道。
 * 用「端口 + 实现」替代事件监听：发送主链路直接调用，链路清晰且无回环。
 * <p>
 * 实现方：flowengine-appfa-compat 的 FaAppfaPushAdapter（进程内无实现时自动跳过）。
 */
public interface ImAppfaPushPort {

    /**
     * 推送一条已入库的消息到移动端实时通道（不在线则静默跳过，移动端靠轮询兜底）。
     *
     * @param message  原生 IM 消息 DTO（msgId/content/contentType/fileUrl 等已归一）
     * @param chatType friend / group
     */
    void push(MessageDTO message, String chatType);

    /**
     * 20261027-chenweihua：推送一条「撤回事件」到移动端实时通道。
     * <p>
     * 移动端按 msgId 就地把原消息替换成撤回占位（不重新拉历史），因此撤回必须与发消息
     * 走同一套受众扇出：私聊推「对方 + 操作者其它端」，群聊推「全体群成员」。
     * 不在线用户静默跳过，由轮询/历史查询（withdraw_time）兜底。
     *
     * @param msgId      被撤回的消息 ID（im_message.id）
     * @param operatorId 执行撤回的用户 ID（即撤回者视角下的 fromId）
     * @param peerId     会话对端：私聊=接收者 userId，群聊=groupId
     * @param chatType   friend / group
     */
    void pushWithdraw(String msgId, String operatorId, String peerId, String chatType);
}
