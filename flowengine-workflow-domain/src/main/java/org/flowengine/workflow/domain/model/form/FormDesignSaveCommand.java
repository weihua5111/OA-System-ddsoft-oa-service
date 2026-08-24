package org.flowengine.workflow.domain.model.form;

import java.io.Serializable;

/**
 * 表单设计保存命令（Domain 层）
 *
 * @author ChenWeihua
 * @since JDK 25
 */
public record FormDesignSaveCommand(
        Long id,
        String name,
        String code,
        String json,
        String description,
        String versionNote,
        String remark
) implements Serializable {

    public FormDesignSaveCommand {}
}
