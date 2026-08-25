package org.flowengine.dynamic.application.dynamic.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.dynamic.domain.model.dynamic.aggregate.DynamicForm;
import org.flowengine.dynamic.domain.model.dynamic.aggregate.DynamicField;
import org.flowengine.dynamic.domain.service.dynamic.DynamicFormDomainService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 动态表单应用服务
 * <p>
 * 封装动态表单相关的业务用例，负责事务管理和用例编排。
 * Domain Service处理业务逻辑，Application Service处理事务边界。
 * </p>
 *
 * @author 陈伟华 Team
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DynamicFormApplicationService {

    private final DynamicFormDomainService domainService;

    /**
     * 创建动态表单
     */
    @Transactional(rollbackFor = Exception.class)
    public DynamicForm createForm(String formName, String formCode, String categoryId,
                                  String tableName, Integer formType, Long createBy,
                                  String createByName, String tenantId) {
        log.info("[DynamicFormApplicationService] 创建动态表单, formCode={}", formCode);
        return domainService.createForm(formName, formCode, categoryId, tableName,
            formType, createBy, createByName, tenantId);
    }

    /**
     * 更新动态表单
     */
    @Transactional(rollbackFor = Exception.class)
    public DynamicForm updateForm(String formId, String formName, String description,
                                   String categoryId, String configJson, String stylesJson,
                                   Long updateBy) {
        log.info("[DynamicFormApplicationService] 更新动态表单, formId={}", formId);
        return domainService.updateForm(formId, formName, description, categoryId,
            configJson, stylesJson, updateBy);
    }

    /**
     * 添加表单字段
     */
    @Transactional(rollbackFor = Exception.class)
    public DynamicField addField(String formId, String fieldCode, String fieldName,
                                  String fieldType, Integer dataType, Integer fieldLength,
                                  Boolean required, Long createBy) {
        log.info("[DynamicFormApplicationService] 添加表单字段, formId={}, fieldCode={}", formId, fieldCode);
        return domainService.addField(formId, fieldCode, fieldName, fieldType,
            dataType, fieldLength, required, createBy);
    }

    /**
     * 批量添加字段
     */
    @Transactional(rollbackFor = Exception.class)
    public List<DynamicField> batchAddFields(String formId, List<DynamicField> fields, Long createBy) {
        log.info("[DynamicFormApplicationService] 批量添加字段, formId={}, count={}", formId, fields.size());
        return domainService.batchAddFields(formId, fields, createBy);
    }

    /**
     * 发布表单
     */
    @Transactional(rollbackFor = Exception.class)
    public DynamicForm publishForm(String formId, Long operatorId) {
        log.info("[DynamicFormApplicationService] 发布表单, formId={}", formId);
        return domainService.publishForm(formId, operatorId);
    }

    /**
     * 下线表单
     */
    @Transactional(rollbackFor = Exception.class)
    public void offlineForm(String formId, Long operatorId) {
        log.info("[DynamicFormApplicationService] 下线表单, formId={}", formId);
        domainService.offlineForm(formId, operatorId);
    }

    /**
     * 删除表单
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteForm(String formId, Long operatorId) {
        log.info("[DynamicFormApplicationService] 删除表单, formId={}", formId);
        domainService.deleteForm(formId, operatorId);
    }

    // ==================== 查询方法（无需事务） ====================

    /**
     * 获取表单详情
     */
    public DynamicForm getFormDetail(String formId) {
        return domainService.getFormDetail(formId);
    }

    /**
     * 根据编码获取表单
     */
    public DynamicForm getFormByCode(String formCode) {
        return domainService.getFormByCode(formCode);
    }

    /**
     * 根据分类获取表单列表
     */
    public List<DynamicForm> getFormsByCategory(String categoryId) {
        return domainService.getFormsByCategory(categoryId);
    }

    /**
     * 获取用户创建的表单列表
     */
    public List<DynamicForm> getFormsByCreator(Long createBy) {
        return domainService.getFormsByCreator(createBy);
    }

    /**
     * 获取所有启用的表单
     */
    public List<DynamicForm> getAllEnabledForms() {
        return domainService.getAllEnabledForms();
    }

    /**
     * 校验字段值
     */
    public void validateFieldValue(DynamicField field, Object value) {
        domainService.validateFieldValue(field, value);
    }
}
