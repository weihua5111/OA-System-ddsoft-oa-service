package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 群公告DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class AnnouncementDTO {
    private String id;
    private String groupId;
    private String content;
    private String publisherId;
    private String publisherName;
    private LocalDateTime publishTime;
    /** 当前用户是否已读（用包装类型，JSON 字段名保持 isRead） */
    private Boolean isRead;
    /** 已读人数 */
    private Long readCount;
}
