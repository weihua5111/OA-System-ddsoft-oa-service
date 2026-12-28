package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImMessageOutboxEvent;

import java.util.List;

/**
 * 20261227-chenweihua：IM 消息事务 Outbox 端口。
 *
 * <p>insertInTx 必须与 im_message INSERT 处在同一数据库事务；claimDue/ack/recordFailure
 * 由事务提交后的派发器调用，通过单条原子 UPDATE ... FOR UPDATE SKIP LOCKED 领取，避免多实例重复派发。</p>
 */
public interface ImMessageOutboxPort {

    void insertInTx(String tenantId, String msgId, String clientMsgId, String eventType,
                    String recipientUserId, String payloadJson);

    List<ImMessageOutboxEvent> claimDue(int limit, String workerId);

    void ack(String eventId, String workerId);

    /** 指数退避重试；超过最大尝试次数转 DEAD_LETTER。 */
    void recordFailure(String eventId, String errorMessage);
}
