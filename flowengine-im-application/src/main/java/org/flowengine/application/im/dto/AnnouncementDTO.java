package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 群公告DTO
 * @author 陈伟华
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
}
