package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImAttention {
    private Long id;
    private Long userId;
    private Long targetUserId;
    private String status;
    private LocalDateTime createTime;
    private boolean show;

    public String fetchFromId() {
        return userId != null ? String.valueOf(userId) : null;
    }

    public String fetchTargetUserId() {
        return targetUserId != null ? String.valueOf(targetUserId) : null;
    }

    public LocalDateTime fetchCreateDate() {
        return createTime;
    }
}
