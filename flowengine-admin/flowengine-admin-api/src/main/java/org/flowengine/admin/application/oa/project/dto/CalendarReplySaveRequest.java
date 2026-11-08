package org.flowengine.admin.application.oa.project.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 20261107-chenweihua-工作情况回复保存请求
 *
 * <p>与前端详情页「回复」草稿结构一一对应。mentions 里的每个用户
 * 会被服务端自动加为日程协同人（等同时分享的落点）。</p>
 */
@Data
@Schema(description = "日程工作情况回复请求")
public class CalendarReplySaveRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "回复内容（可含 @姓名）")
    private String content;

    @Schema(description = "状态：ongoing 进行中 / done 已完成，缺省 ongoing")
    private String status;

    @Schema(description = "附件列表")
    private List<CalendarAttachmentDTO> attachments;

    @Schema(description = "被@人员列表（id+name），每人自动成为日程协同人")
    private List<CalendarCollaboratorRef> mentions;
}
