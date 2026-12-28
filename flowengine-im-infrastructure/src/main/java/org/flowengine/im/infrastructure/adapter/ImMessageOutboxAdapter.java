package org.flowengine.im.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.im.domain.model.row.ImMessageOutboxEvent;
import org.flowengine.im.domain.repository.ImMessageOutboxPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 20261227-chenweihua：im_message_outbox 持久化适配器。
 *
 * <p>为什么用 JdbcTemplate 而非 MP BaseMapper：领取待派发事件必须是单条原子
 * {@code UPDATE ... WHERE id IN (SELECT ... FOR UPDATE SKIP LOCKED) RETURNING ...}，
 * 单语句自动提交即可跨实例无锁竞争地领取，不依赖外层事务，也不在事务内产生远程调用。</p>
 */
@Slf4j
@Repository
@RequiredArgsConstructor
public class ImMessageOutboxAdapter implements ImMessageOutboxPort {

    /** 超过该尝试次数后转死信，交由告警人工介入。 */
    private static final int MAX_ATTEMPTS = 5;

    private final JdbcTemplate jdbcTemplate;

    @Override
    public void insertInTx(String tenantId, String msgId, String clientMsgId, String eventType,
                           String recipientUserId, String payloadJson) {
        // 20261227-chenweihua：同事务写入；唯一键缺 clientMsgId 时用 msgId 兜底，
        // 保证服务端代发消息也不会因 NULL 唯一约束语义产生重复事件。
        String dedupeKey = (clientMsgId == null || clientMsgId.isBlank()) ? msgId : clientMsgId;
        jdbcTemplate.update(
                "INSERT INTO im_message_outbox "
                        + "(id, tenant_id, msg_id, client_msg_id, event_type, recipient_user_id, payload, status) "
                        + "VALUES (?, ?, ?, ?, ?, ?, CAST(? AS jsonb), 'PENDING') "
                        + "ON CONFLICT (tenant_id, client_msg_id, event_type) DO NOTHING",
                java.util.UUID.randomUUID().toString().replace("-", ""),
                tenantId == null ? "000000" : tenantId,
                msgId,
                dedupeKey,
                eventType,
                recipientUserId,
                payloadJson == null ? "{}" : payloadJson);
    }

    @Override
    public List<ImMessageOutboxEvent> claimDue(int limit, String workerId) {
        int bounded = Math.min(Math.max(limit, 1), 200);
        return jdbcTemplate.query(
                "UPDATE im_message_outbox "
                        + "SET status = 'PROCESSING', locked_by = ?, locked_at = CURRENT_TIMESTAMP "
                        + "WHERE id IN ( "
                        + "  SELECT id FROM im_message_outbox "
                        + "  WHERE status = 'PENDING' AND next_retry_at <= CURRENT_TIMESTAMP "
                        + "  ORDER BY next_retry_at ASC, create_time ASC "
                        + "  LIMIT ? FOR UPDATE SKIP LOCKED "
                        + ") "
                        + "RETURNING id, tenant_id, msg_id, client_msg_id, event_type, "
                        + "recipient_user_id, payload, attempt_count, status",
                (rs, rowNum) -> {
                    ImMessageOutboxEvent event = new ImMessageOutboxEvent();
                    event.setId(rs.getString("id"));
                    event.setTenantId(rs.getString("tenant_id"));
                    event.setMsgId(rs.getString("msg_id"));
                    event.setClientMsgId(rs.getString("client_msg_id"));
                    event.setEventType(rs.getString("event_type"));
                    event.setRecipientUserId(rs.getString("recipient_user_id"));
                    event.setPayloadJson(rs.getString("payload"));
                    event.setAttemptCount(rs.getInt("attempt_count"));
                    event.setStatus(rs.getString("status"));
                    return event;
                },
                workerId, bounded);
    }

    @Override
    public void ack(String eventId, String workerId) {
        jdbcTemplate.update(
                "UPDATE im_message_outbox SET status = 'ACKED', acked_at = CURRENT_TIMESTAMP, "
                        + "last_error = NULL WHERE id = ? AND status = 'PROCESSING' AND locked_by = ?",
                eventId, workerId);
    }

    @Override
    public void recordFailure(String eventId, String errorMessage) {
        String truncated = errorMessage == null ? "unknown" : errorMessage.substring(0, Math.min(errorMessage.length(), 500));
        jdbcTemplate.update(
                "UPDATE im_message_outbox "
                        + "SET attempt_count = attempt_count + 1, "
                        + "    status = CASE WHEN attempt_count + 1 >= ? THEN 'DEAD_LETTER' ELSE 'PENDING' END, "
                        + "    next_retry_at = CURRENT_TIMESTAMP + (LEAST(POWER(2, attempt_count + 1), 300) * INTERVAL '1 second'), "
                        + "    last_error = ? "
                        + "WHERE id = ? AND status = 'PROCESSING'",
                MAX_ATTEMPTS, truncated, eventId);
    }
}
