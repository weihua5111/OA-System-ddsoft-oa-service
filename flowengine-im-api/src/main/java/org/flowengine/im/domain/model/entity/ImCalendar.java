package org.flowengine.im.domain.model.entity;
import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ImCalendar {
    private Long id;
    private Long userId;
    private String title;
    private String content;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String reminder;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
