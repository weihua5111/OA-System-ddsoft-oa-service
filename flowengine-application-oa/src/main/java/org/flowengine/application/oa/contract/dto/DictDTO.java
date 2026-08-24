package org.flowengine.application.oa.contract.dto;

import java.io.Serializable;
import java.util.Objects;

/**
 * 字典DTO
 */
public class DictDTO implements Serializable {

    private static final long serialVersionUID = 1L;

    /** 标签 */
    private String label;

    /** 值 */
    private String value;

    public DictDTO() {}

    public String getLabel() { return label; }
    public void setLabel(String label) { this.label = label; }

    public String getValue() { return value; }
    public void setValue(String value) { this.value = value; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        DictDTO that = (DictDTO) o;
        return Objects.equals(label, that.label) &&
                Objects.equals(value, that.value);
    }

    @Override
    public int hashCode() {
        return Objects.hash(label, value);
    }

    @Override
    public String toString() {
        return "DictDTO{" +
                "label='" + label + '\'' +
                ", value='" + value + '\'' +
                '}';
    }
}
