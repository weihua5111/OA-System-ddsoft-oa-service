package org.flowengine.meeting.domain.model.meeting.valueobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 纪要附件条目，存于 mt_minutes.attachments。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MinutesFile {

    private String id;
    private String name;
    private String url;
    private Long size;
    private String fileType;
    private String uploader;
    private LocalDateTime uploadedAt;
}
