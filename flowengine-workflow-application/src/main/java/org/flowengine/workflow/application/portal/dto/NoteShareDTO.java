package org.flowengine.workflow.application.portal.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 笔记分享数据传输对象
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class NoteShareDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long noteId;
    private String shareCode;
    private String shareTitle;
    private String shareType;
    private String shareScope;
    private String accessPassword;
    private String expireType;
    private Integer expireValue;
    private Integer maxAccessTimes;
    private Integer accessTimes;
    private String shareBy;
    private String shareTo;
    private Integer enabled;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime expireTime;
    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createTime;

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private Long noteId;
        private String shareCode;
        private String shareTitle;
        private String shareType;
        private String shareScope;
        private String accessPassword;
        private String expireType;
        private Integer expireValue;
        private Integer maxAccessTimes;
        private Integer accessTimes;
        private String shareBy;
        private String shareTo;
        private Integer enabled;
        private LocalDateTime expireTime;
        private LocalDateTime createTime;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder noteId(Long noteId) { this.noteId = noteId; return this; }
        public Builder shareCode(String shareCode) { this.shareCode = shareCode; return this; }
        public Builder shareTitle(String shareTitle) { this.shareTitle = shareTitle; return this; }
        public Builder shareType(String shareType) { this.shareType = shareType; return this; }
        public Builder shareScope(String shareScope) { this.shareScope = shareScope; return this; }
        public Builder accessPassword(String accessPassword) { this.accessPassword = accessPassword; return this; }
        public Builder expireType(String expireType) { this.expireType = expireType; return this; }
        public Builder expireValue(Integer expireValue) { this.expireValue = expireValue; return this; }
        public Builder maxAccessTimes(Integer maxAccessTimes) { this.maxAccessTimes = maxAccessTimes; return this; }
        public Builder accessTimes(Integer accessTimes) { this.accessTimes = accessTimes; return this; }
        public Builder shareBy(String shareBy) { this.shareBy = shareBy; return this; }
        public Builder shareTo(String shareTo) { this.shareTo = shareTo; return this; }
        public Builder enabled(Integer enabled) { this.enabled = enabled; return this; }
        public Builder expireTime(LocalDateTime expireTime) { this.expireTime = expireTime; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }

        public NoteShareDTO build() {
            return new NoteShareDTO(id, noteId, shareCode, shareTitle, shareType, shareScope,
                accessPassword, expireType, expireValue, maxAccessTimes, accessTimes,
                shareBy, shareTo, enabled, expireTime, createTime);
        }
    }
}
