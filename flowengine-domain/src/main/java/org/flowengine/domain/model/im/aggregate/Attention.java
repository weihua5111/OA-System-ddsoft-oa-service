package org.flowengine.domain.model.im.aggregate;

import lombok.Getter;
import org.flowengine.domain.model.im.value.AttentionStatus;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * IM 关注/好友聚合根
 * 封装用户关注关系业务逻辑
 *
 * @author ChenWeihua
 */
@Getter
public class Attention {

    private String id;
    private String fromId;
    private String toUserId;
    private AttentionStatus status;
    private LocalDateTime createDate;
    private boolean show;

    public Attention() {
        this.status = AttentionStatus.ATTENTION;
        this.show = true;
        this.createDate = LocalDateTime.now();
    }

    // ==================== 显式Getter方法（JDK 25 + proc=full兼容）====================

    public String getId() {
        return id;
    }

    public String getFromId() {
        return fromId;
    }

    public String getToUserId() {
        return toUserId;
    }

    public AttentionStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreateDate() {
        return createDate;
    }

    public boolean isShow() {
        return show;
    }

    // ==================== 静态工厂方法 ====================

    public static Attention create(String id, String fromId, String toUserId) {
        Attention attention = new Attention();
        attention.id = id;
        attention.fromId = fromId;
        attention.toUserId = toUserId;
        return attention;
    }

    public void attention() {
        this.status = AttentionStatus.ATTENTION;
    }

    public void cancelAttention() {
        this.status = AttentionStatus.CANCELLED;
    }

    public boolean isActive() {
        return this.status == AttentionStatus.ATTENTION;
    }

    public boolean isMine(String userId) {
        return Objects.equals(this.fromId, userId);
    }

    public void setId(String id) {
        this.id = id;
    }

    public void setFromId(String fromId) {
        this.fromId = fromId;
    }

    public void setToUserId(String toUserId) {
        this.toUserId = toUserId;
    }

    public void setStatus(AttentionStatus status) {
        this.status = status;
    }

    public void setCreateDate(LocalDateTime createDate) {
        this.createDate = createDate;
    }

    public void setShow(boolean show) {
        this.show = show;
    }
}
