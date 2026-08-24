package org.flowengine.admin.application.meeting.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 议程事项VO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "议程事项VO")
public class AgendaMatterVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "事项ID")
    private String id;

    @Schema(description = "议程ID")
    private String agendaId;

    @Schema(description = "事项名称")
    private String name;

    @Schema(description = "事项内容")
    private String content;

    @Schema(description = "截止时间")
    private String deadline;

    @Schema(description = "负责人列表(JSON)")
    private String personListJson;
}
