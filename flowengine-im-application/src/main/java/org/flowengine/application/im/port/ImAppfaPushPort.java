package org.flowengine.application.im.port;

import org.flowengine.application.im.dto.MessageDTO;

/**
 * 20261027-chenweihua：跨端（移动端 appfa）实时推送出口。
 * <p>
 * 两端已统一到同一套原生 IM 表（im_message / im_session / im_group_member），
 * PC 发送后不需要任何写库桥接，只需要把同一条消息额外推给移动端的 SSE 通道。
 * 用「端口 + 实现」替代事件监听：发送主链路直接调用，链路清晰且无回环。
 * <p>
 * 实现方：20261028 兼容层拆除前为 flowengine-appfa-compat 的 FaAppfaPushAdapter；
 * 拆除后进程内无实现，调用方（ObjectProvider.getIfAvailable）自动跳过，
 * appfa 移动端已直连原生 /fe/im，撤回/已读回执由前端本地更新 + 轮询/历史查询兜底。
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

    /**
     * 20261027-chenweihua：推送一条「已读回执事件」到移动端实时通道。
     * <p>
     * 与 PC 原生 pushReadReceipt 同口径：<b>只单点推给 receiptTarget 一人</b>（私聊=消息接收方即读者
     * 的对端，群聊=该批消息最后一条的发送者），绝不能群推全员，否则无关成员会误标已读。
     * 报文用 contentType='msg_state' 判别（compat 实时报文 type 键被会话类型 friend/group 占用，
     * 不能像 PC 那样用 type='msg_state'），App 端据此把本地消息就地置为已读。
     * 不在线用户静默跳过，由历史查询 readState 兜底。
     *
     * @param readerId      执行已读的用户 ID（回执事件里的 fromId，即「谁读了」）
     * @param receiptTarget 回执接收人（单点推送目标）：私聊=对方 userId，群聊=末条消息发送者
     * @param peerId        会话对端：私聊=对方 userId，群聊=groupId
     * @param chatType      friend / group
     * @param endMsgId      已读覆盖到的末条消息 ID（群聊按该时间点批量命中）
     */
    void pushReadReceipt(String readerId, String receiptTarget, String peerId, String chatType, String endMsgId);
}
