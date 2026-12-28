package org.flowengine.im.domain.model.row;

/**
 * 20261227-chenweihua：IM 消息事务 Outbox 事件行结构。
 *
 * <p>与消息 INSERT 同事务落库，提交后由派发器按 status=PENDING, next_retry_at&lt;=now 批量领取，
 * 失败按指数退避重试，超过上限转 DEAD_LETTER 并告警。仅使用 JDK 类型，供 domain 端口签名使用。</p>
 */
public class ImMessageOutboxEvent {

    private String id;
    private String tenantId;
    private String msgId;
    private String clientMsgId;
    private String eventType;
    private String recipientUserId;
    private String payloadJson;
    private int attemptCount;
    private String status;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getTenantId() {
        return tenantId;
    }

    public void setTenantId(String tenantId) {
        this.tenantId = tenantId;
    }

    public String getMsgId() {
        return msgId;
    }

    public void setMsgId(String msgId) {
        this.msgId = msgId;
    }

    public String getClientMsgId() {
        return clientMsgId;
    }

    public void setClientMsgId(String clientMsgId) {
        this.clientMsgId = clientMsgId;
    }

    public String getEventType() {
        return eventType;
    }

    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    public String getRecipientUserId() {
        return recipientUserId;
    }

    public void setRecipientUserId(String recipientUserId) {
        this.recipientUserId = recipientUserId;
    }

    public String getPayloadJson() {
        return payloadJson;
    }

    public void setPayloadJson(String payloadJson) {
        this.payloadJson = payloadJson;
    }

    public int getAttemptCount() {
        return attemptCount;
    }

    public void setAttemptCount(int attemptCount) {
        this.attemptCount = attemptCount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
