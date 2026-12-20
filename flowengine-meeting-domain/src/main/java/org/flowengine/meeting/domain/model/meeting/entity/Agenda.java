package org.flowengine.meeting.domain.model.meeting.entity;

import lombok.Data;
import lombok.EqualsAndHashCode;
import org.flowengine.meeting.domain.model.meeting.valueobject.MeetingFile;

import java.util.ArrayList;
import java.util.List;

/**
 * 议题。minutes 是时长分钟（非纪要正文），conclusion/done 承载现场结论。
 */
@Data
@EqualsAndHashCode(callSuper = true)
public class Agenda extends MeetingBaseEntity {

    private Long meetingId;
    private Integer sort;
    private String title;
    private String speaker;
    private String dept;
    private Integer minutes = 15;
    private String conclusion;
    private Boolean done = false;
    private List<MeetingFile> files = new ArrayList<>();
}
