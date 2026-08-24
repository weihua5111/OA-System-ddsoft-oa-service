package org.flowengine.workflow.application.portal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 笔记数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String title;
    private String content;
    private String summary;
    private Integer noteType;
    private String category;
    private Long projectId;
    private List<Long> labelIds;
    private String colorTag;
    private Integer isTop;
    private Integer isStar;
    private String visibility;
    private Integer likeCount;
    private Integer commentCount;
    private Integer viewCount;
    private Integer status;
    private String userId;
    private String createBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;
    private String updateBy;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updateTime;
    private List<NoteLabelDTO> labels;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private String title;
        private String content;
        private String summary;
        private Integer noteType;
        private String category;
        private Long projectId;
        private List<Long> labelIds;
        private String colorTag;
        private Integer isTop;
        private Integer isStar;
        private String visibility;
        private Integer likeCount;
        private Integer commentCount;
        private Integer viewCount;
        private Integer status;
        private String userId;
        private String createBy;
        private LocalDateTime createTime;
        private String updateBy;
        private LocalDateTime updateTime;
        private List<NoteLabelDTO> labels;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder title(String title) { this.title = title; return this; }
        public Builder content(String content) { this.content = content; return this; }
        public Builder summary(String summary) { this.summary = summary; return this; }
        public Builder noteType(Integer noteType) { this.noteType = noteType; return this; }
        public Builder category(String category) { this.category = category; return this; }
        public Builder projectId(Long projectId) { this.projectId = projectId; return this; }
        public Builder labelIds(List<Long> labelIds) { this.labelIds = labelIds; return this; }
        public Builder colorTag(String colorTag) { this.colorTag = colorTag; return this; }
        public Builder isTop(Integer isTop) { this.isTop = isTop; return this; }
        public Builder isStar(Integer isStar) { this.isStar = isStar; return this; }
        public Builder visibility(String visibility) { this.visibility = visibility; return this; }
        public Builder likeCount(Integer likeCount) { this.likeCount = likeCount; return this; }
        public Builder commentCount(Integer commentCount) { this.commentCount = commentCount; return this; }
        public Builder viewCount(Integer viewCount) { this.viewCount = viewCount; return this; }
        public Builder status(Integer status) { this.status = status; return this; }
        public Builder userId(String userId) { this.userId = userId; return this; }
        public Builder createBy(String createBy) { this.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }
        public Builder updateBy(String updateBy) { this.updateBy = updateBy; return this; }
        public Builder updateTime(LocalDateTime updateTime) { this.updateTime = updateTime; return this; }
        public Builder labels(List<NoteLabelDTO> labels) { this.labels = labels; return this; }

        public NoteDTO build() {
            return new NoteDTO(id, title, content, summary, noteType, category, projectId,
                labelIds, colorTag, isTop, isStar, visibility, likeCount, commentCount, viewCount,
                status, userId, createBy, createTime, updateBy, updateTime, labels);
        }
    }
}
