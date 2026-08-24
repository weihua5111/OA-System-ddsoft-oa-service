package org.flowengine.dynamic.domain.repository.dynamic;

import org.flowengine.dynamic.domain.model.dynamic.aggregate.DynamicForm;
import org.flowengine.dynamic.domain.model.dynamic.aggregate.DynamicField;

import java.util.List;
import java.util.Optional;

/**
 * 动态表单仓储接口
 * 定义动态表单的持久化操作
 *
 * @author 陈伟华 Team
 */
public interface DynamicFormRepository {

    /**
     * 根据ID查询表单
     */
    Optional<DynamicForm> findById(String formId);

    /**
     * 根据表单编码查询表单
     */
    Optional<DynamicForm> findByFormCode(String formCode);

    /**
     * 根据分类ID查询表单列表
     */
    List<DynamicForm> findByCategoryId(String categoryId);

    /**
     * 根据创建人查询表单列表
     */
    List<DynamicForm> findByCreateBy(Long createBy);

    /**
     * 查询所有启用的表单
     */
    List<DynamicForm> findAllEnabled();

    /**
     * 保存表单
     */
    DynamicForm save(DynamicForm form);

    /**
     * 更新表单
     */
    DynamicForm update(DynamicForm form);

    /**
     * 删除表单（软删除）
     */
    void deleteById(String formId);

    /**
     * 根据表单ID查询字段列表
     */
    List<DynamicField> findFieldsByFormId(String formId);

    /**
     * 保存字段
     */
    DynamicField saveField(DynamicField field);

    /**
     * 更新字段
     */
    DynamicField updateField(DynamicField field);

    /**
     * 删除字段
     */
    void deleteFieldById(String fieldId);

    /**
     * 根据字段编码查询字段
     */
    Optional<DynamicField> findFieldByCode(String formId, String fieldCode);

    /**
     * 批量保存字段
     */
    List<DynamicField> saveFields(List<DynamicField> fields);

    /**
     * 校验表单编码是否存在
     */
    boolean existsByFormCode(String formCode);

    /**
     * 校验字段编码在表单中是否唯一
     */
    boolean existsFieldCodeInForm(String formId, String fieldCode);
}
