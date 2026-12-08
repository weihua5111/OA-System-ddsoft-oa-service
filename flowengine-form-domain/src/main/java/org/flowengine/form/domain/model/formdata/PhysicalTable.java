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
public interface PhysicalTable {

    Long getId();

    void setId(Long value);

    String getFormKey();

    void setFormKey(String value);

    Integer getFormVersion();

    void setFormVersion(Integer value);

    String getTableName();

    void setTableName(String value);

    String getTableComment();

    void setTableComment(String value);

    List<Map<String, Object>> getSchemaJson();

    void setSchemaJson(List<Map<String, Object>> value);

    List<String> getProcKeys();

    void setProcKeys(List<String> value);

    Short getStatus();

    void setStatus(Short value);

    Short getActivated();

    void setActivated(Short value);

    Long getRecordCount();

    void setRecordCount(Long value);

    String getCreatedBy();

    void setCreatedBy(String value);

    LocalDateTime getCreatedTime();

    void setCreatedTime(LocalDateTime value);

    LocalDateTime getUpdatedTime();

    void setUpdatedTime(LocalDateTime value);
}
