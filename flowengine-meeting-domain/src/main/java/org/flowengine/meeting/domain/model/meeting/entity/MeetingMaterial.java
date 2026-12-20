package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;

import java.time.LocalDateTime;

/**
 * 会议材料。url 为统一附件接口返回的 fileHref。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class MeetingMaterial extends MeetingBaseEntity {

    private Long meetingId;
    private String name;
    private String category;
    private String role;
    private String uploader;
    private Long size;
    private LocalDateTime uploadedAt;
    private String url;
    private String fileType;
}
