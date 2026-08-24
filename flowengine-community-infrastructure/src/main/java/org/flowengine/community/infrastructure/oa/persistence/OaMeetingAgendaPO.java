package org.flowengine.community.infrastructure.oa.persistence;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import lombok.EqualsAndHashCode;

/**
 * OA会议议程PO
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("fe_oa_meeting_agenda")
@KeySequence("fe_oa_meeting_agenda_seq")
public class OaMeetingAgendaPO extends OaBasePO {

    @TableField("meeting_id")
    private String meetingId;

    @TableField("agenda_item")
    private String agendaItem;

    @TableField("duration")
    private Integer duration;

    @TableField("speaker")
    private String speaker;

    @TableField("sort")
    private Integer sort;
}
