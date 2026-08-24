package org.flowengine.domain.model.form.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 20260628-陈伟华-表单设计内容聚合根
 *
 * 封装表单的 JSON 设计稿，按 (formId, formVersion) 唯一标识
 *
 * @author Cursor (20260628 完整实现)
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FormDesignContent {

    /** 内容主键ID（数据库自增） */
    private Integer contentId;

    /** 表单ID */
    private Integer formId;

    /** 表单版本号 */
    private Integer formVersion;

    /** 表单内容（JSON 字符串） */
    private String formContent;

    private String createBy;
    private LocalDateTime createTime;
    private String updateBy;
    private LocalDateTime updateTime;
    private Integer delFlag;
    private String remark;

    /**
     * 工厂方法：创建指定版本的内容
     */
    public static FormDesignContent create(Integer formId, Integer formVersion, String formContent) {
        LocalDateTime now = LocalDateTime.now();
        return FormDesignContent.builder()
                .formId(formId)
                .formVersion(formVersion)
                .formContent(formContent)
                .createTime(now)
                .updateTime(now)
                .delFlag(0)
                .build();
    }
}