package org.flowengine.workflow.domain.model.form;

import java.io.Serializable;

/**
 * 表单导入命令（Domain 层）
 *
 */
public record FormImportCommand(
        String name,
        String code,
        String json,
        String description,
        String remark
) implements Serializable {

    public FormImportCommand {}
}
