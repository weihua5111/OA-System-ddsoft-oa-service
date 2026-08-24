package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImMailCompose {
    private Long id;
    private Long userId;
    private String toUsers;
    private String ccUsers;
    private String subject;
    private String content;
    private String attachments;
    private Boolean isDraft;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
