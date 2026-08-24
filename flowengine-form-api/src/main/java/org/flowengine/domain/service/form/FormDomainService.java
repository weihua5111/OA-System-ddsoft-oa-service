package org.flowengine.domain.service.form;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.domain.model.form.aggregate.AppForm;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.aggregate.FormDesignContent;
import org.flowengine.domain.model.form.repository.AppFormRepository;
import org.flowengine.domain.model.form.repository.FormDesignContentRepository;
import org.flowengine.domain.model.form.repository.FormDesignRepository;
import org.flowengine.domain.model.form.value.FieldType;
import org.flowengine.domain.model.form.value.FormStatus;

import java.util.List;
import java.util.Optional;

/**
 * 20260402-表单领域服务
 *
 * 封装表单相关的领域逻辑，包括表单设计、应用表单的创建、更新、发布等操作
 * 协调多个聚合根和仓储之间的交互
 *
 * @author 陈伟华
 */
public class FormDomainService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FormDomainService.class);

    private final FormDesignRepository formDesignRepository;
    private final FormDesignContentRepository formDesignContentRepository;
    private final AppFormRepository appFormRepository;

    public FormDomainService(FormDesignRepository formDesignRepository,
                            FormDesignContentRepository formDesignContentRepository,
                            AppFormRepository appFormRepository) {
        this.formDesignRepository = java.util.Objects.requireNonNull(formDesignRepository, "formDesignRepository不能为null");
        this.formDesignContentRepository = java.util.Objects.requireNonNull(formDesignContentRepository, "formDesignContentRepository不能为null");
        this.appFormRepository = java.util.Objects.requireNonNull(appFormRepository, "appFormRepository不能为null");
    }

    // ==================== 表单设计领域操作 ====================

    /**
     * 20260402-创建新的表单设计
     *
     * @param formName 表单名称
     * @param formGroup 表单分类
     * @param description 表单描述
     * @param creator 创建人
     * @return 创建的表单设计
     */
    public FormDesign createFormDesign(String formName, String formGroup, String description, String creator) {
        log.info("创建表单设计: formName={}, formGroup={}, creator={}", formName, formGroup, creator);

        FormDesign formDesign = FormDesign.create(formName, formGroup, description);
        formDesign.setCreateBy(creator);

        FormDesign saved = formDesignRepository.save(formDesign);
        log.info("表单设计创建成功: formId={}", saved.getFormId());

        return saved;
    }

    /**
     * 20260402-保存表单设计内容
     *
     * @param formId 表单ID
     * @param formContent 表单内容（JSON）
     * @param operator 操作人
     * @return 保存的内容
     */
    public FormDesignContent saveFormDesignContent(Integer formId, String formContent, String operator) {
        log.info("保存表单设计内容: formId={}, contentLength={}, operator={}", formId, formContent != null ? formContent.length() : 0, operator);

        Optional<FormDesign> formOpt = formDesignRepository.findById(formId);
        if (formOpt.isEmpty()) {
            log.warn("表单设计不存在: formId={}", formId);
            throw new IllegalArgumentException("表单设计不存在: " + formId);
        }

        FormDesign formDesign = formOpt.get();
        formDesign.incrementVersion();

        FormDesignContent content = FormDesignContent.create(formId, formDesign.getFormVersion(), formContent);
        content.setCreateBy(operator);

        FormDesignContent saved = formDesignContentRepository.save(content);
        formDesignRepository.save(formDesign);

        log.info("表单设计内容保存成功: contentId={}, version={}", saved.getFormId(), saved.getFormVersion());
        return saved;
    }

    /**
     * 20260402-发布表单设计
     *
     * @param formId 表单ID
     * @return true 表示发布成功
     */
    public boolean publishFormDesign(Integer formId) {
        log.info("发布表单设计: formId={}", formId);

        Optional<FormDesign> formOpt = formDesignRepository.findById(formId);
        if (formOpt.isEmpty()) {
            log.warn("表单设计不存在: formId={}", formId);
            return false;
        }

        FormDesign formDesign = formOpt.get();
        formDesign.incrementVersion();
        formDesignRepository.save(formDesign);

        log.info("表单设计发布成功: formId={}, newVersion={}", formId, formDesign.getFormVersion());
        return true;
    }

    /**
     * 20260402-复制表单设计
     *
     * @param sourceFormId 源表单ID
     * @param newFormName 新表单名称
     * @param creator 创建人
     * @return 复制的表单设计
     */
    public FormDesign copyFormDesign(Integer sourceFormId, String newFormName, String creator) {
        log.info("复制表单设计: sourceFormId={}, newFormName={}, creator={}", sourceFormId, newFormName, creator);

        Optional<FormDesign> sourceOpt = formDesignRepository.findById(sourceFormId);
        if (sourceOpt.isEmpty()) {
            log.warn("源表单设计不存在: formId={}", sourceFormId);
            throw new IllegalArgumentException("源表单设计不存在: " + sourceFormId);
        }

        FormDesign source = sourceOpt.get();
        FormDesign newForm = FormDesign.create(newFormName, source.getFormGroup(), source.getDescription());
        newForm.setCreateBy(creator);
        newForm.setCreateUserName(creator);
        newForm.setType(source.getType());
        newForm.setIndustry(source.getIndustry());
        newForm.setLabel(source.getLabel());

        FormDesign saved = formDesignRepository.save(newForm);

        Optional<FormDesignContent> contentOpt = formDesignContentRepository.findByFormId(sourceFormId);
        if (contentOpt.isPresent()) {
            FormDesignContent newContent = FormDesignContent.create(saved.getFormId(), 1, contentOpt.get().getFormContent());
            newContent.setCreateBy(creator);
            formDesignContentRepository.save(newContent);
        }

        log.info("表单设计复制成功: newFormId={}", saved.getFormId());
        return saved;
    }

    /**
     * 20260402-导入表单设计
     *
     * @param formDesign 表单设计
     * @param formContent 表单内容
     * @param creator 创建人
     * @return 导入的表单设计
     */
    public FormDesign importFormDesign(FormDesign formDesign, FormDesignContent formContent, String creator) {
        log.info("导入表单设计: formName={}, creator={}", formDesign.getFormName(), creator);

        formDesign.setFormVersion(1);
        formDesign.setCreateBy(creator);
        formDesign.setCreateTime(java.time.LocalDateTime.now());

        FormDesign saved = formDesignRepository.save(formDesign);

        if (formContent != null && formContent.getFormContent() != null) {
            formContent.setFormId(saved.getFormId());
            formContent.setFormVersion(1);
            formContent.setCreateBy(creator);
            formDesignContentRepository.save(formContent);
        }

        log.info("表单设计导入成功: formId={}", saved.getFormId());
        return saved;
    }

    // ==================== 应用表单领域操作 ====================

    /**
     * 20260402-创建应用表单
     *
     * @param appName 应用名称
     * @param appGroup 分类ID
     * @param tableFormId 关联表单ID
     * @param creator 创建人
     * @return 创建的应用表单
     */
    public AppForm createAppForm(String appName, String appGroup, String tableFormId, String creator) {
        log.info("创建应用表单: appName={}, appGroup={}, tableFormId={}, creator={}", appName, appGroup, tableFormId, creator);

        if (tableFormId != null && !tableFormId.isEmpty()) {
            Optional<FormDesign> formOpt = formDesignRepository.findById(Integer.parseInt(tableFormId));
            if (formOpt.isEmpty()) {
                log.warn("关联的表单不存在: tableFormId={}", tableFormId);
                throw new IllegalArgumentException("关联的表单不存在: " + tableFormId);
            }
        }

        AppForm appForm = AppForm.create(appName, appGroup, tableFormId, creator);
        AppForm saved = appFormRepository.save(appForm);

        log.info("应用表单创建成功: appId={}", saved.getId());
        return saved;
    }

    /**
     * 20260402-关联业务流程
     *
     * @param appId 应用ID
     * @param busFlowId 业务流程ID
     * @param busFlowStepId 业务流程步骤ID
     * @param oaOpenType 流程打开方式
     * @return true 表示关联成功
     */
    public boolean linkBusFlow(String appId, String busFlowId, String busFlowStepId, String oaOpenType) {
        log.info("关联业务流程: appId={}, busFlowId={}", appId, busFlowId);

        Optional<AppForm> appOpt = appFormRepository.findById(appId);
        if (appOpt.isEmpty()) {
            log.warn("应用不存在: appId={}", appId);
            return false;
        }

        AppForm appForm = appOpt.get();
        appForm.updateBusFlow(busFlowId, busFlowStepId, oaOpenType);
        appFormRepository.save(appForm);

        log.info("业务流程关联成功: appId={}", appId);
        return true;
    }

    /**
     * 20260402-显示应用
     *
     * @param appId 应用ID
     * @return true 表示操作成功
     */
    public boolean showApp(String appId) {
        log.info("显示应用: appId={}", appId);

        Optional<AppForm> appOpt = appFormRepository.findById(appId);
        if (appOpt.isEmpty()) {
            return false;
        }

        appOpt.get().show();
        appFormRepository.save(appOpt.get());
        return true;
    }

    /**
     * 20260402-隐藏应用
     *
     * @param appId 应用ID
     * @return true 表示操作成功
     */
    public boolean hideApp(String appId) {
        log.info("隐藏应用: appId={}", appId);

        Optional<AppForm> appOpt = appFormRepository.findById(appId);
        if (appOpt.isEmpty()) {
            return false;
        }

        appOpt.get().hide();
        appFormRepository.save(appOpt.get());
        return true;
    }

    /**
     * 20260402-批量显示应用
     *
     * @param appIds 应用ID列表
     * @return 成功数量
     */
    public int batchShowApps(List<String> appIds) {
        log.info("批量显示应用: count={}", appIds.size());
        return appFormRepository.batchUpdateShowStatus(appIds, 1);
    }

    /**
     * 20260402-批量隐藏应用
     *
     * @param appIds 应用ID列表
     * @return 成功数量
     */
    public int batchHideApps(List<String> appIds) {
        log.info("批量隐藏应用: count={}", appIds.size());
        return appFormRepository.batchUpdateShowStatus(appIds, 0);
    }

    /**
     * 20260402-删除应用
     *
     * @param appId 应用ID
     * @return true 表示删除成功
     */
    public boolean deleteApp(String appId) {
        log.info("删除应用: appId={}", appId);

        Optional<AppForm> appOpt = appFormRepository.findById(appId);
        if (appOpt.isEmpty()) {
            return false;
        }

        appOpt.get().markDeleted();
        appFormRepository.save(appOpt.get());

        log.info("应用删除成功: appId={}", appId);
        return true;
    }

    /**
     * 20260402-移动应用到分类
     *
     * @param appId 应用ID
     * @param targetGroup 目标分类ID
     * @return true 表示移动成功
     */
    public boolean moveAppToGroup(String appId, String targetGroup) {
        log.info("移动应用到分类: appId={}, targetGroup={}", appId, targetGroup);
        return appFormRepository.updateAppGroup(appId, targetGroup);
    }

    // ==================== 辅助方法 ====================

    /**
     * 20260402-检查表单是否有效
     *
     * @param formId 表单ID
     * @return true 表示表单有效
     */
    public boolean isFormValid(Integer formId) {
        Optional<FormDesign> formOpt = formDesignRepository.findById(formId);
        if (formOpt.isEmpty()) {
            return false;
        }

        FormDesign formDesign = formOpt.get();
        if (formDesign.getDelFlag() != null && formDesign.getDelFlag() == 1) {
            return false;
        }

        Optional<FormDesignContent> contentOpt = formDesignContentRepository.findByFormId(formId);
        return contentOpt.isPresent() && contentOpt.get().getFormContent() != null;
    }

    /**
     * 20260402-获取表单字段类型统计
     *
     * @param formId 表单ID
     * @return 字段类型统计信息
     */
    public java.util.Map<String, Long> getFieldTypeStatistics(Integer formId) {
        java.util.Map<String, Long> stats = new java.util.HashMap<>();

        Optional<FormDesignContent> contentOpt = formDesignContentRepository.findByFormId(formId);
        if (contentOpt.isEmpty() || contentOpt.get().getFormContent() == null) {
            return stats;
        }

        String content = contentOpt.get().getFormContent();
        for (FieldType type : FieldType.values()) {
            long count = countOccurrences(content, type.getCode());
            if (count > 0) {
                stats.put(type.getName(), count);
            }
        }

        return stats;
    }

    private long countOccurrences(String str, String sub) {
        if (str == null || sub == null || sub.isEmpty()) {
            return 0;
        }
        long count = 0;
        int idx = 0;
        while ((idx = str.indexOf(sub, idx)) != -1) {
            count++;
            idx += sub.length();
        }
        return count;
    }

    /**
     * 20260402-验证表单设计内容
     *
     * @param formContent 表单内容（JSON）
     * @return 验证结果
     */
    public ValidationResult validateFormContent(String formContent) {
        ValidationResult result = new ValidationResult();

        if (formContent == null || formContent.trim().isEmpty()) {
            result.addError("formContent", "表单内容不能为空");
            return result;
        }

        try {
            com.alibaba.fastjson2.JSON.parse(formContent);
        } catch (Exception e) {
            result.addError("formContent", "表单内容JSON格式无效: " + e.getMessage());
        }

        return result;
    }

    /**
     * 20260402-验证结果内部类
     */
    public static class ValidationResult {
        private final java.util.Map<String, String> errors = new java.util.HashMap<>();

        public void addError(String field, String message) {
            errors.put(field, message);
        }

        public boolean isValid() {
            return errors.isEmpty();
        }

        public java.util.Map<String, String> getErrors() {
            return errors;
        }

        public String getErrorMessage() {
            return errors.values().stream().reduce((a, b) -> a + "; " + b).orElse("");
        }
    }
}
