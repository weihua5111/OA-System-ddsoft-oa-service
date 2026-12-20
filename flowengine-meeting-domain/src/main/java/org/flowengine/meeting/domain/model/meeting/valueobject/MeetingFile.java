package org.flowengine.meeting.domain.model.meeting.valueobject;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 附件引用，url 为统一附件接口的 fileHref。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MeetingFile {

    private String id;
    private String name;
    private String url;
    private Long size;
    private String fileType;
}
