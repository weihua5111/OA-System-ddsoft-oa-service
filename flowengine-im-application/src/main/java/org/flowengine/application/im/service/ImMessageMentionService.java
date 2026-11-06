package org.flowengine.application.im.service;

import org.flowengine.im.domain.model.aggregate.ImMessage;
import org.flowengine.im.infrastructure.persistence.po.ImMessageMentionPO;

import java.util.List;

/**
 * 20261106-chenweihua：IM 消息@提及应用服务。
 * <p>
 * 单独成服务而非塞进 {@code ImMessageApplicationServiceImpl}（已 1400+ 行），
 * 是为了让「提及」的权限口径、成员过滤、明细落库、未读清零只有一份实现——
 * 发送链路、进入会话、@我列表三处都要复用，复制一份必然漂移。
 */
public interface ImMessageMentionService {

    /**
     * 发送前解析：校验@所有人权限、过滤非群成员，并把结果写回消息实体
     * （at_user_ids / at_all 两列随消息同一条 INSERT 落库）。
     *
     * @param message       待落库的消息实体（toUserId 在群聊场景即 groupId）
     * @param chatType      friend / group
     * @param rawAtUserIds  客户端提交的被@名单（原样，未校验）
     * @param rawAtAll      客户端提交的@所有人标志
     * @param fromUserId    发送者 ID
     * @throws IllegalStateException 普通成员提交 atAll=true
     */
    void resolveForSend(ImMessage message, String chatType, List<String> rawAtUserIds,
                        boolean rawAtAll, String fromUserId);

    /**
     * 消息落库后写提及明细行（每人一行；@所有人按成员表展开）。
     * 与消息同事务：不允许出现「消息有@但提及表没行」。
     *
     * @param chatType 归一后的会话类型 friend/group——发送链路已有，直接传入，
     *                 不读 {@code message.getChatType()}：该字段在发送路径上不保证有值。
     */
    void persistMentions(ImMessage message, String chatType, String fromUserName);

    /**
     * 进入会话时清零：提及明细置已读 + im_session.mention_unread 归零。幂等，重复调用不报错。
     * <p>
     * 需要两个 ID，因为它们口径不同：
     * {@code mentionSessionId} 是消息侧会话 ID（群聊=groupId，私聊=双方有序拼接），提及明细按它存；
     * {@code targetId} 是会话对端（群聊=groupId，私聊=对端 userId），im_session 行按它定位。
     */
    void clearMentions(String userId, String mentionSessionId, String targetId, String chatType);

    /**
     * 分页取「提及我的」明细。
     * <p>
     * 这里只返回明细行、不返回 MessageDTO：DTO 组装归消息应用服务（{@code toMessageDTO}
     * 已处理媒体地址、撤回、引用等口径），若在此处再拼一份 DTO 就是第二套渲染口径。
     */
    List<ImMessageMentionPO> queryMentions(String userId, boolean onlyUnread, int offset, int limit);

    long countMentions(String userId, boolean onlyUnread);

    /**
     * 消息被删除时收口它带来的提及：明细行逻辑删除 + 受影响会话的 mention_unread 按实际未读数重算。
     * <p>
     * 不做的后果是留下一朵点不开的「有人@我」——@我列表按 message_id 跳消息，而那条消息已经不可见；
     * 红点只加不减也会与界面数据对不齐。
     *
     * @param messageId 被删除的消息 ID（im_message.id，与明细表 message_id 同口径）
     * @return 被移除的提及行数
     */
    int removeMessageMentions(String messageId);
}
