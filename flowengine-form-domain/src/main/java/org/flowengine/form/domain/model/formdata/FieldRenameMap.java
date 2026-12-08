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
public interface FieldRenameMap {

    Long getId();

    void setId(Long value);

    String getFormKey();

    void setFormKey(String value);

    String getNewField();

    void setNewField(String value);

    String getOldField();

    void setOldField(String value);

    Integer getOldVersion();

    void setOldVersion(Integer value);

    String getOldDbColumn();

    void setOldDbColumn(String value);

    String getCreatedBy();

    void setCreatedBy(String value);

    LocalDateTime getCreateTime();

    void setCreateTime(LocalDateTime value);

    String getTenantId();

    void setTenantId(String value);
}
