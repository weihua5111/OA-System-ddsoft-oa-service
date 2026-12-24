package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.aggregate.FormFieldVersion;

import java.util.List;

/**
 * 表单字段版本仓储接口
 * 按领域对象拆分，单一职责
 */
public interface FormFieldVersionRepository {

    /**
     * 根据表单ID查询字段版本列表
     */
    List<FormFieldVersion> findByFormId(String formId);

    /**
     * 保存字段版本
     */
    FormFieldVersion save(FormFieldVersion version);

    /**
     * 根据ID删除字段版本
     */
    boolean deleteById(String id);

    /**
     * 查询某表单字段属性当前最大版本号（不过滤 del_flag）；无记录返回 0
     */
    int selectMaxVersionNo(String formId, String fieldProp);
}
