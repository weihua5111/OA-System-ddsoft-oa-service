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
public interface DdlLog {

    Long getId();

    void setId(Long value);

    String getFormKey();

    void setFormKey(String value);

    Integer getFormVersion();

    void setFormVersion(Integer value);

    String getDdlType();

    void setDdlType(String value);

    String getDdlSql();

    void setDdlSql(String value);

    String getTargetTable();

    void setTargetTable(String value);

    String getExecutedBy();

    void setExecutedBy(String value);

    LocalDateTime getExecutedAt();

    void setExecutedAt(LocalDateTime value);

    Short getSuccess();

    void setSuccess(Short value);

    String getErrorMessage();

    void setErrorMessage(String value);

    Integer getDurationMs();

    void setDurationMs(Integer value);
}
