package org.flowengine.workflow.application.portal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 笔记操作记录数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteRecordDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long noteId;
    private String operateType;
    private String operateDesc;
    private String operateDetail;
    private String operateBy;
    private String operateName;
    private String operateIp;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private Long noteId;
        private String operateType;
        private String operateDesc;
        private String operateDetail;
        private String operateBy;
        private String operateName;
        private String operateIp;
        private LocalDateTime createTime;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder noteId(Long noteId) { this.noteId = noteId; return this; }
        public Builder operateType(String operateType) { this.operateType = operateType; return this; }
        public Builder operateDesc(String operateDesc) { this.operateDesc = operateDesc; return this; }
        public Builder operateDetail(String operateDetail) { this.operateDetail = operateDetail; return this; }
        public Builder operateBy(String operateBy) { this.operateBy = operateBy; return this; }
        public Builder operateName(String operateName) { this.operateName = operateName; return this; }
        public Builder operateIp(String operateIp) { this.operateIp = operateIp; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }

        public NoteRecordDTO build() {
            return new NoteRecordDTO(id, noteId, operateType, operateDesc, operateDetail,
                operateBy, operateName, operateIp, createTime);
        }
    }
}
