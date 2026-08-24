package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImSysMessage {
    private Long id;
    private Long userId;
    private String title;
    private String content;
    private Integer type;
    private Boolean isRead;
    private LocalDateTime createTime;
}
