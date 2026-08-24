package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImMessage {
    private Long id;
    private String msgId;
    private Long fromId;
    private Long toId;
    private String groupId;
    private String content;
    private Integer contentType;
    private Integer sourceType;
    private LocalDateTime createTime;
}
