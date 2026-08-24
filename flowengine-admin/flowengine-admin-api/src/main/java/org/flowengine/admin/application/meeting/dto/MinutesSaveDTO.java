package org.flowengine.admin.application.meeting.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

/**
 * 会议纪要保存DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "会议纪要保存DTO")
public class MinutesSaveDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "纪要ID(编辑时需要)")
    private String id;

    @NotBlank(message = "会议ID不能为空")
    @Schema(description = "会议ID", required = true)
    private String meetingId;

    @Schema(description = "纪要标题")
    private String title;

    @NotBlank(message = "纪要内容不能为空")
    @Schema(description = "纪要内容", required = true)
    private String content;

    @Schema(description = "特别备注")
    private String memo;

    @Schema(description = "通知文本")
    private String noticeText;

    @Schema(description = "通知类型")
    private String noticeType;

    @Schema(description = "抄送人列表")
    private List<PersonDTO> personList;

    @Schema(description = "附件列表")
    private List<FileDTO> dataFileList;

    @Schema(description = "议程详情列表")
    private List<AgendaDetailDTO> agendaList;

    @Data
    public static class PersonDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String userId;
        private String type;
    }

    @Data
    public static class FileDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String fileName;
        private String filePath;
    }

    @Data
    public static class AgendaDetailDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String title;
        private String content;
        private String reportDept;
        private String reportUser;
        private String conclusion;
        private List<MatterDTO> matterList;
    }

    @Data
    public static class MatterDTO implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;
        private String id;
        private String name;
        private String content;
        private String deadline;
        private List<PersonDTO> personList;
    }
}
