package org.flowengine.form.domain.model.formdata;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 领域侧持久化对象契约。
 *
 * <p>PO 实现本接口，使 application 与跨域调用方只依赖领域抽象。
 * 字段与 PO 一一对应，避免转换层引入行为差异。
 */
public interface FieldMeta {

    Long getId();

    void setId(Long value);

    Long getTableId();

    void setTableId(Long value);

    String getFieldName();

    void setFieldName(String value);

    String getDbColumn();

    void setDbColumn(String value);

    String getDbType();

    void setDbType(String value);

    Integer getDbLength();

    void setDbLength(Integer value);

    Integer getDbDecimal();

    void setDbDecimal(Integer value);

    Short getNullable();

    void setNullable(Short value);

    String getDbComment();

    void setDbComment(String value);

    String getDefaultValue();

    void setDefaultValue(String value);

    Integer getOrdinal();

    void setOrdinal(Integer value);

    String getWidgetType();

    void setWidgetType(String value);

    String getLifecycle();

    void setLifecycle(String value);

    LocalDateTime getCreatedTime();

    void setCreatedTime(LocalDateTime value);
}
