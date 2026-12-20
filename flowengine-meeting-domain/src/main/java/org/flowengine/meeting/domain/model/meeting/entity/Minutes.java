package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.meeting.domain.model.meeting.valueobject.MinutesFile;

import java.util.ArrayList;
import java.util.List;

/**
 * 纪要。content 为纪要正文唯一存储，attachments 承载纪要附件。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Minutes extends MeetingBaseEntity {

    private Long meetingId;
    private String content;
    private List<MinutesFile> attachments = new ArrayList<>();
}
