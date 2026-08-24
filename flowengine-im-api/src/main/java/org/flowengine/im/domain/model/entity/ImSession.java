package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImSession {
    private Long id;
    private String sessionId;
    private Long userId;
    private Long targetId;
    private Integer chatType;
    private String lastMessage;
    private LocalDateTime lastMessageTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
