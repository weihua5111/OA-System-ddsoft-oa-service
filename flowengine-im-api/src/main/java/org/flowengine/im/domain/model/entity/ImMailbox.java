package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImMailbox {
    private Long id;
    private Long userId;
    private String email;
    private String folder;
    private Integer unreadCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
