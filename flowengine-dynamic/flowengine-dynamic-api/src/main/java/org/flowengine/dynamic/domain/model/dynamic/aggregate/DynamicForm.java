package org.flowengine.dynamic.domain.model.dynamic.aggregate;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * 动态表单聚合根
 * 负责管理动态表单的完整生命周期
 *
 * @author 陈伟华 Team
 */
@Getter
@Setter
public class DynamicForm {

    private String formId;
    private String formName;
    private String formCode;
    private String description;
    private String categoryId;
    private String tableName;
    private Integer formType;
    private Integer status;
    private String version;
    private String configJson;
    private String stylesJson;
    private Long createBy;
    private String createByName;
    private LocalDateTime createTime;
    private Long updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String tenantId;
    private List<DynamicField> fields;

    public DynamicForm() {
        this.fields = new ArrayList<>();
        this.status = 1;
        this.delFlag = 0;
        this.version = "1.0.0";
        this.createTime = LocalDateTime.now();
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 创建动态表单
     */
    public static DynamicForm create(String formName, String formCode, String categoryId,
                                     String tableName, Integer formType, Long createBy, String tenantId) {
        validateFormName(formName);
        validateFormCode(formCode);

        DynamicForm form = new DynamicForm();
        form.formId = UUID.randomUUID().toString().replace("-", "");
        form.formName = formName;
        form.formCode = formCode;
        form.categoryId = categoryId;
        form.tableName = tableName;
        form.formType = formType;
        form.createBy = createBy;
        form.tenantId = tenantId;
        form.createTime = LocalDateTime.now();
        form.updateTime = LocalDateTime.now();

        return form;
    }

    /**
     * 添加字段
     */
    public void addField(DynamicField field) {
        if (field == null) {
            throw new IllegalArgumentException("字段不能为空");
        }
        if (this.fields == null) {
            this.fields = new ArrayList<>();
        }
        this.fields.add(field);
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 移除字段
     */
    public void removeField(String fieldCode) {
        if (this.fields != null) {
            this.fields.removeIf(f -> Objects.equals(f.getFieldCode(), fieldCode));
            this.updateTime = LocalDateTime.now();
        }
    }

    /**
     * 发布表单
     */
    public void publish() {
        if (this.fields == null || this.fields.isEmpty()) {
            throw new IllegalStateException("表单必须至少包含一个字段才能发布");
        }
        this.status = 2;
        this.updateTime = LocalDateTime.now();
        incrementVersion();
    }

    /**
     * 下线表单
     */
    public void offline() {
        this.status = 3;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 启用表单
     */
    public void enable() {
        this.status = 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 禁用表单
     */
    public void disable() {
        this.status = 0;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 更新表单配置
     */
    public void updateConfig(String configJson, String stylesJson) {
        this.configJson = configJson;
        this.stylesJson = stylesJson;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 是否可编辑
     */
    public boolean isEditable() {
        return this.status == 0 || this.status == 1;
    }

    /**
     * 是否已发布
     */
    public boolean isPublished() {
        return this.status == 2;
    }

    /**
     * 是否已删除
     */
    public boolean isDeleted() {
        return this.delFlag == 1;
    }

    /**
     * 标记删除
     */
    public void markDeleted() {
        this.delFlag = 1;
        this.updateTime = LocalDateTime.now();
    }

    /**
     * 递增版本号
     */
    private void incrementVersion() {
        String[] parts = this.version.split("\\.");
        if (parts.length == 3) {
            int patch = Integer.parseInt(parts[2]);
            this.version = parts[0] + "." + parts[1] + "." + (patch + 1);
        }
    }

    /**
     * 校验表单名称
     */
    private static void validateFormName(String formName) {
        if (formName == null || formName.trim().isEmpty()) {
            throw new IllegalArgumentException("表单名称不能为空");
        }
        if (formName.length() > 100) {
            throw new IllegalArgumentException("表单名称不能超过100个字符");
        }
    }

    /**
     * 校验表单编码
     */
    private static void validateFormCode(String formCode) {
        if (formCode == null || formCode.trim().isEmpty()) {
            throw new IllegalArgumentException("表单编码不能为空");
        }
        if (formCode.length() > 50) {
            throw new IllegalArgumentException("表单编码不能超过50个字符");
        }
        if (!formCode.matches("^[a-zA-Z][a-zA-Z0-9_]*$")) {
            throw new IllegalArgumentException("表单编码必须以字母开头，只能包含字母、数字和下划线");
        }
    }
}
