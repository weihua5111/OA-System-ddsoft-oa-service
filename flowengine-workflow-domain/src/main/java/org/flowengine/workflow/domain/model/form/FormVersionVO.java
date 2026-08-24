package org.flowengine.workflow.domain.model.form;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单版本值对象（Domain 层）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class FormVersionVO implements Serializable {

    private Long id;
    private Long formId;
    private Integer version;
    private String json;
    private String versionNote;
    private String createBy;
    private LocalDateTime createTime;
    private Boolean isCurrent;

    public FormVersionVO() {}

    public FormVersionVO(Long id, Long formId, Integer version, String json,
                        String versionNote, String createBy, LocalDateTime createTime,
                        Boolean isCurrent) {
        this.id = id;
        this.formId = formId;
        this.version = version;
        this.json = json;
        this.versionNote = versionNote;
        this.createBy = createBy;
        this.createTime = createTime;
        this.isCurrent = isCurrent;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private Long formId;
        private Integer version;
        private String json;
        private String versionNote;
        private String createBy;
        private LocalDateTime createTime;
        private Boolean isCurrent;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder formId(Long formId) { this.formId = formId; return this; }
        public Builder version(Integer version) { this.version = version; return this; }
        public Builder json(String json) { this.json = json; return this; }
        public Builder versionNote(String versionNote) { this.versionNote = versionNote; return this; }
        public Builder createBy(String createBy) { this.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }
        public Builder isCurrent(Boolean isCurrent) { this.isCurrent = isCurrent; return this; }

        public FormVersionVO build() {
            return new FormVersionVO(this.id, this.formId, this.version, this.json, this.versionNote, this.createBy, this.createTime, this.isCurrent);
        }
    }
}
