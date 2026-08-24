package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImMail {
    private Long id;
    private Long mailboxId;
    private String subject;
    private String content;
    private Long fromId;
    private Long toId;
    private Boolean isRead;
    private Boolean isStarred;
    private LocalDateTime sendTime;
    private LocalDateTime createTime;
}
