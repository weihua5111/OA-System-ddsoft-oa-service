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
public interface MigrationLog {

    Long getId();

    void setId(Long value);

    String getFormKey();

    void setFormKey(String value);

    Integer getFormVersion();

    void setFormVersion(Integer value);

    String getTargetTable();

    void setTargetTable(String value);

    String getInstId();

    void setInstId(String value);

    String getSource();

    void setSource(String value);

    Short getSuccess();

    void setSuccess(Short value);

    Integer getMigratedVars();

    void setMigratedVars(Integer value);

    Integer getSkippedVars();

    void setSkippedVars(Integer value);

    String getErrorMessage();

    void setErrorMessage(String value);

    LocalDateTime getExecutedAt();

    void setExecutedAt(LocalDateTime value);
}
