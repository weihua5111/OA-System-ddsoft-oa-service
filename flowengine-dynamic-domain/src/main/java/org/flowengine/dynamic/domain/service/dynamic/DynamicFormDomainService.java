package org.flowengine.dynamic.domain.service.dynamic;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.dynamic.domain.model.dynamic.aggregate.DynamicForm;
import org.flowengine.dynamic.domain.model.dynamic.aggregate.DynamicField;
import org.flowengine.dynamic.domain.repository.dynamic.DynamicFormRepository;

import java.util.List;
import java.util.Optional;

/**
 * 动态表单领域服务
 * 负责动态表单的业务逻辑处理
 *
 * @author 陈伟华 Team
 */
@Slf4j
public class DynamicFormDomainService {

    private final DynamicFormRepository formRepository;

    public DynamicFormDomainService(DynamicFormRepository formRepository) {
        this.formRepository = formRepository;
    }

    /**
     * 创建动态表单
     */
    public DynamicForm createForm(String formName, String formCode, String categoryId,
                                   String tableName, Integer formType, Long createBy,
                                   String createByName, String tenantId) {
        // 校验表单编码唯一性
        if (formRepository.existsByFormCode(formCode)) {
            throw new IllegalStateException("表单编码已存在: " + formCode);
        }

        DynamicForm form = DynamicForm.create(formName, formCode, categoryId,
            tableName, formType, createBy, tenantId);
        form.setCreateByName(createByName);

        DynamicForm saved = formRepository.save(form);
        log.info("动态表单创建成功: formId={}, formCode={}", saved.getFormId(), formCode);

        return saved;
    }

    /**
     * 更新动态表单
     */
    public DynamicForm updateForm(String formId, String formName, String description,
                                   String categoryId, String configJson, String stylesJson,
                                   Long updateBy) {
        Optional<DynamicForm> formOpt = formRepository.findById(formId);
        if (formOpt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在: " + formId);
        }

        DynamicForm form = formOpt.get();
        if (!form.isEditable()) {
            throw new IllegalStateException("已发布的表单不允许直接编辑，请先下线");
        }

        if (formName != null && !formName.trim().isEmpty()) {
            form.setFormName(formName);
        }
        if (description != null) {
            form.setDescription(description);
        }
        if (categoryId != null) {
            form.setCategoryId(categoryId);
        }
        if (configJson != null || stylesJson != null) {
            form.updateConfig(configJson, stylesJson);
        }
        form.setUpdateBy(updateBy);
        form.setUpdateTime(java.time.LocalDateTime.now());

        DynamicForm updated = formRepository.update(form);
        log.info("动态表单更新成功: formId={}", formId);

        return updated;
    }

    /**
     * 添加表单字段
     */
    public DynamicField addField(String formId, String fieldCode, String fieldName,
                                  String fieldType, Integer dataType, Integer fieldLength,
                                  Boolean required, Long createBy) {
        Optional<DynamicForm> formOpt = formRepository.findById(formId);
        if (formOpt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在: " + formId);
        }

        DynamicForm form = formOpt.get();
        if (!form.isEditable()) {
            throw new IllegalStateException("已发布的表单不允许添加字段");
        }

        // 校验字段编码唯一性
        if (formRepository.existsFieldCodeInForm(formId, fieldCode)) {
            throw new IllegalStateException("字段编码已存在: " + fieldCode);
        }

        DynamicField field = DynamicField.createTextField(formId, fieldCode, fieldName,
            fieldLength, required, createBy);
        field.setFieldType(fieldType);
        field.setDataType(dataType);

        DynamicField saved = formRepository.saveField(field);
        log.info("表单字段添加成功: formId={}, fieldCode={}", formId, fieldCode);

        return saved;
    }

    /**
     * 批量添加字段
     */
    public List<DynamicField> batchAddFields(String formId, List<DynamicField> fields, Long createBy) {
        Optional<DynamicForm> formOpt = formRepository.findById(formId);
        if (formOpt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在: " + formId);
        }

        DynamicForm form = formOpt.get();
        if (!form.isEditable()) {
            throw new IllegalStateException("已发布的表单不允许添加字段");
        }

        for (DynamicField field : fields) {
            field.setFormId(formId);
            field.setCreateBy(createBy);
            field.setCreateTime(java.time.LocalDateTime.now());
        }

        List<DynamicField> saved = formRepository.saveFields(fields);
        log.info("批量添加字段成功: formId={}, count={}", formId, saved.size());

        return saved;
    }

    /**
     * 发布表单
     */
    public DynamicForm publishForm(String formId, Long operatorId) {
        Optional<DynamicForm> formOpt = formRepository.findById(formId);
        if (formOpt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在: " + formId);
        }

        DynamicForm form = formOpt.get();

        // 加载字段
        List<DynamicField> fields = formRepository.findFieldsByFormId(formId);
        form.setFields(fields);

        // 发布校验
        if (fields == null || fields.isEmpty()) {
            throw new IllegalStateException("表单必须至少包含一个字段才能发布");
        }

        form.publish();

        DynamicForm published = formRepository.update(form);
        log.info("动态表单发布成功: formId={}, version={}", formId, published.getVersion());

        return published;
    }

    /**
     * 下线表单
     */
    public void offlineForm(String formId, Long operatorId) {
        Optional<DynamicForm> formOpt = formRepository.findById(formId);
        if (formOpt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在: " + formId);
        }

        DynamicForm form = formOpt.get();
        form.offline();
        form.setUpdateBy(operatorId);

        formRepository.update(form);
        log.info("动态表单下线成功: formId={}", formId);
    }

    /**
     * 删除表单
     */
    public void deleteForm(String formId, Long operatorId) {
        Optional<DynamicForm> formOpt = formRepository.findById(formId);
        if (formOpt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在: " + formId);
        }

        DynamicForm form = formOpt.get();
        if (form.isPublished()) {
            throw new IllegalStateException("已发布的表单不允许删除，请先下线");
        }

        form.markDeleted();
        formRepository.deleteById(formId);
        log.info("动态表单删除成功: formId={}", formId);
    }

    /**
     * 获取表单详情
     */
    public DynamicForm getFormDetail(String formId) {
        Optional<DynamicForm> formOpt = formRepository.findById(formId);
        if (formOpt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在: " + formId);
        }

        DynamicForm form = formOpt.get();
        List<DynamicField> fields = formRepository.findFieldsByFormId(formId);
        form.setFields(fields);

        return form;
    }

    /**
     * 根据编码获取表单
     */
    public DynamicForm getFormByCode(String formCode) {
        Optional<DynamicForm> formOpt = formRepository.findByFormCode(formCode);
        if (formOpt.isEmpty()) {
            throw new IllegalArgumentException("表单不存在: " + formCode);
        }

        DynamicForm form = formOpt.get();
        List<DynamicField> fields = formRepository.findFieldsByFormId(form.getFormId());
        form.setFields(fields);

        return form;
    }

    /**
     * 校验字段值
     */
    public void validateFieldValue(DynamicField field, Object value) {
        // 必填校验
        if (field.getRequired() && (value == null || (value instanceof String && ((String) value).trim().isEmpty()))) {
            throw new IllegalArgumentException(field.getFieldName() + "不能为空");
        }

        // 值为空时不进行其他校验
        if (value == null) {
            return;
        }

        String strValue = value.toString();

        // 文本长度校验
        if (field.isTextType() && field.getFieldLength() != null) {
            if (strValue.length() > field.getFieldLength()) {
                throw new IllegalArgumentException(field.getFieldName() + "长度不能超过" + field.getFieldLength());
            }
        }

        // 唯一性校验（需要额外查询数据库，这里简化处理）
        if (field.getUnique()) {
            log.debug("字段唯一性校验: fieldCode={}, value={}", field.getFieldCode(), value);
        }
    }

    /**
     * 根据分类获取表单列表
     */
    public List<DynamicForm> getFormsByCategory(String categoryId) {
        return formRepository.findByCategoryId(categoryId);
    }

    /**
     * 获取用户创建的表单列表
     */
    public List<DynamicForm> getFormsByCreator(Long createBy) {
        return formRepository.findByCreateBy(createBy);
    }

    /**
     * 获取所有启用的表单
     */
    public List<DynamicForm> getAllEnabledForms() {
        return formRepository.findAllEnabled();
    }
}
