package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261107-chenweihua-工作情况回复视图
 *
 * <p>字段命名对齐前端 CalendarWorkComment：authorName 取回复时的昵称快照，
 * time 是 "yyyy-MM-dd HH:mm" 展示串（前端时间轴直接渲染，不再二次格式化）。</p>
 */
@Data
@Schema(description = "日程工作情况回复")
public class CalendarReplyVO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "回复ID")
    private String id;

    @Schema(description = "日程ID（序列主记录）")
    private String eventId;

    @Schema(description = "回复人ID")
    private String authorId;

    @Schema(description = "回复人姓名")
    private String authorName;

    @Schema(description = "回复时间 yyyy-MM-dd HH:mm")
    private String time;

    @Schema(description = "内容")
    private String content;

    @Schema(description = "状态 ongoing/done")
    private String status;

    @Schema(description = "附件列表")
    private List<CalendarAttachmentDTO> attachments;

    @Schema(description = "被@人员列表")
    private List<CalendarCollaboratorRef> mentions;
}
