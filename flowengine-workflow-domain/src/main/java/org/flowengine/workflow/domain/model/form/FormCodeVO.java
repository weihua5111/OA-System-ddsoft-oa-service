package org.flowengine.workflow.domain.model.form;

import lombok.Data;
import java.io.Serializable;

/**
 * 表单编码值对象（Domain 层）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Data
public class FormCodeVO implements Serializable {

    private Long id;
    private String code;
    private String name;
    private Integer version;

    public FormCodeVO() {}

    public FormCodeVO(Long id, String code, String name, Integer version) {
        this.id = id;
        this.code = code;
        this.name = name;
        this.version = version;
    }

    public static Builder builder() {
        return new Builder();
    }

    public static class Builder {
        private Long id;
        private String code;
        private String name;
        private Integer version;

        public Builder id(Long id) { this.id = id; return this; }
        public Builder code(String code) { this.code = code; return this; }
        public Builder name(String name) { this.name = name; return this; }
        public Builder version(Integer version) { this.version = version; return this; }

        public FormCodeVO build() {
            return new FormCodeVO(this.id, this.code, this.name, this.version);
        }
    }
}
