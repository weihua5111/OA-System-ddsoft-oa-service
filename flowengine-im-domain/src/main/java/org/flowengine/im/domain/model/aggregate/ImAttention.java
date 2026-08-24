package org.flowengine.im.domain.model.aggregate;

import org.flowengine.im.domain.model.value.AttentionStatus;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * IM关注/好友聚合根
 *
 * @author 陈伟华
 */
public class ImAttention implements Serializable {

    private static final long serialVersionUID = 1L;

    private String id;
    private String fromId;
    private String toUserId;
    private AttentionStatus status;
    private LocalDateTime createDate;
    private boolean show;

    public ImAttention() {}

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getFromId() { return fromId; }
    public void setFromId(String fromId) { this.fromId = fromId; }
    public String getToUserId() { return toUserId; }
    public void setToUserId(String toUserId) { this.toUserId = toUserId; }
    public AttentionStatus getStatus() { return status; }
    public void setStatus(AttentionStatus status) { this.status = status; }
    public LocalDateTime getCreateDate() { return createDate; }
    public void setCreateDate(LocalDateTime createDate) { this.createDate = createDate; }
    public boolean isShow() { return show; }
    public void setShow(boolean show) { this.show = show; }
    public String getCode() { return status != null ? status.code() : "1"; }

    public String fetchFromId() { return fromId; }
    public String fetchTargetUserId() { return toUserId; }
    public LocalDateTime fetchCreateDate() { return createDate; }

    public static ImAttention create(String id, String fromId, String toUserId) {
        ImAttention a = new ImAttention();
        a.id = id;
        a.fromId = fromId;
        a.toUserId = toUserId;
        a.status = AttentionStatus.ATTENTION;
        a.show = true;
        a.createDate = LocalDateTime.now();
        return a;
    }

    public boolean isActive() {
        return status == AttentionStatus.ATTENTION;
    }

    public boolean isMine(String userId) {
        return fromId != null && fromId.equals(userId);
    }
}
