package org.flowengine.domain.model.form.aggregate;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 表单设计内容聚合根
 *
 * 封装表单的 JSON 设计稿，按 (formId, formVersion) 唯一标识
 *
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

    // 20261212-chenweihua 内容保存/发布校验与版本路由口径收进实体：异常类型与文案逐字保持（IAE/ISE 是既有对外表现，不改 ServiceException）
    /**
     * 保存准入：先校 formId 再校内容，两条文案与抛出顺序逐字保持。
     */
    public static void requireSavable(Integer formId, String formContent) {
        if (formId == null) {
            throw new IllegalArgumentException("formId 不能为空");
        }
        if (formContent == null || formContent.isEmpty()) {
            throw new IllegalArgumentException("formContent 不能为空");
        }
    }

    /**
     * 保存版本缺省：未传版本按首版 1 处理。
     */
    public static Integer resolveVersion(Integer requestedVersion) {
        return requestedVersion != null ? requestedVersion : 1;
    }

    /**
     * 是否显式指定了有效版本：null/0/负数都按「取最新」路由。
     */
    public static boolean isExplicitVersion(Integer version) {
        return version != null && version > 0;
    }

    /**
     * 发布准入：内容 null 或全空白拒绝（trim 口径，与保存校验的 isEmpty 刻意不同）。
     */
    public void requirePublishableContent() {
        if (this.formContent == null || this.formContent.trim().isEmpty()) {
            throw new IllegalStateException("表单 JSON 内容为空，无法发布");
        }
    }
}