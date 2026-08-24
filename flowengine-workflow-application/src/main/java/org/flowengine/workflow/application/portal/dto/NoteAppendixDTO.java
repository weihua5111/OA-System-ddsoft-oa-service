package org.flowengine.workflow.application.portal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 笔记附件数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteAppendixDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long noteId;
    private Long fileId;
    private String fileName;
    private Long fileSize;
    private String fileType;
    private String fileUrl;
    private String fileExt;
    private Integer sortOrder;
    private String remark;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private Long noteId;
        private Long fileId;
        private String fileName;
        private Long fileSize;
        private String fileType;
        private String fileUrl;
        private String fileExt;
        private Integer sortOrder;
        private String remark;
        private String createBy;
        private LocalDateTime createTime;
        private String updateBy;
        private LocalDateTime updateTime;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder noteId(Long noteId) { this.noteId = noteId; return this; }
        public Builder fileId(Long fileId) { this.fileId = fileId; return this; }
        public Builder fileName(String fileName) { this.fileName = fileName; return this; }
        public Builder fileSize(Long fileSize) { this.fileSize = fileSize; return this; }
        public Builder fileType(String fileType) { this.fileType = fileType; return this; }
        public Builder fileUrl(String fileUrl) { this.fileUrl = fileUrl; return this; }
        public Builder fileExt(String fileExt) { this.fileExt = fileExt; return this; }
        public Builder sortOrder(Integer sortOrder) { this.sortOrder = sortOrder; return this; }
        public Builder remark(String remark) { this.remark = remark; return this; }
        public Builder createBy(String createBy) { this.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }
        public Builder updateBy(String updateBy) { this.updateBy = updateBy; return this; }
        public Builder updateTime(LocalDateTime updateTime) { this.updateTime = updateTime; return this; }

        public NoteAppendixDTO build() {
            return new NoteAppendixDTO(id, noteId, fileId, fileName, fileSize, fileType,
                fileUrl, fileExt, sortOrder, remark, createBy, createTime, updateBy, updateTime);
        }
    }
}
