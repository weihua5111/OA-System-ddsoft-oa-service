package org.flowengine.domain.model.form.aggregate;

import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.Builder;

import java.time.LocalDateTime;

/**
 * 20260328-陈伟华-表单设计内容聚合根
 * 迁移自 jeespring-formdesign/FormDesignContent.java
 * 
 * 表单设计内容实体，包含表单的JSON内容
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FormDesignContent {

    /** 表单ID */
    private Integer formId;

    /** 表单版本号 */
    private Integer formVersion;

    /** 表单内容（JSON格式） */
    private String formContent;

    /** 创建人 */
    private String createBy;

    /** 创建时间 */
    private LocalDateTime createTime;

    /** 更新人 */
    private String updateBy;

    /** 更新时间 */
    private LocalDateTime updateTime;

    /** 备注 */
    private String remark;

    /**
     * 20260328-陈伟华-创建新的表单内容版本
     */
    public static FormDesignContent create(Integer formId, Integer formVersion, String formContent) {
        return FormDesignContent.builder()
                .formId(formId)
                .formVersion(formVersion)
                .formContent(formContent)
                .createTime(LocalDateTime.now())
                .build();
    }

    /**
     * 20260328-陈伟华-更新表单内容
     */
    public void updateContent(String formContent) {
        this.formContent = formContent;
        this.updateTime = LocalDateTime.now();
    }
}
