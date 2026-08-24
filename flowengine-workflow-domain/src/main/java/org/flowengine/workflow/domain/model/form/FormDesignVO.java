package org.flowengine.workflow.domain.model.form;

import lombok.Data;
import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 表单设计值对象（Domain 层）
 * 与外部 FormDesignDTO 解耦，仅包含表单设计的核心属性。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class FormDesignVO implements Serializable {

    private Long id;
    private String name;
    private String code;
    private Integer version;
    private String json;
    private Integer status;
    private String description;
    private String remark;
    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;

    public FormDesignVO() {}

    public FormDesignVO(Long id, String name, String code, Integer version,
                        String json, Integer status, String description,
                        String remark, String createBy, LocalDateTime createTime,
                        String updateBy, LocalDateTime updateTime) {
        this.id = id;
        this.name = name;
        this.code = code;
        this.version = version;
        this.json = json;
        this.status = status;
        this.description = description;
        this.remark = remark;
        this.createBy = createBy;
        this.createTime = createTime;
        this.updateBy = updateBy;
        this.updateTime = updateTime;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private String name;
        private String code;
        private Integer version;
        private String json;
        private Integer status;
        private String description;
        private String remark;
        private String createBy;
        private LocalDateTime createTime;
        private String updateBy;
        private LocalDateTime updateTime;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder name(String name) { this.name = name; return this; }
        public Builder code(String code) { this.code = code; return this; }
        public Builder version(Integer version) { this.version = version; return this; }
        public Builder json(String json) { this.json = json; return this; }
        public Builder status(Integer status) { this.status = status; return this; }
        public Builder description(String description) { this.description = description; return this; }
        public Builder remark(String remark) { this.remark = remark; return this; }
        public Builder createBy(String createBy) { this.createBy = createBy; return this; }
        public Builder createTime(LocalDateTime createTime) { this.createTime = createTime; return this; }
        public Builder updateBy(String updateBy) { this.updateBy = updateBy; return this; }
        public Builder updateTime(LocalDateTime updateTime) { this.updateTime = updateTime; return this; }

        public FormDesignVO build() {
            return new FormDesignVO(this.id, this.name, this.code, this.version, this.json, this.status,
                    this.description, this.remark, this.createBy, this.createTime, this.updateBy, this.updateTime);
        }
    }
}
