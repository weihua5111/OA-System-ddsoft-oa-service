package org.flowengine.domain.model.form.repository;

import org.flowengine.domain.model.form.aggregate.FormTableDoc;
import org.flowengine.domain.model.form.aggregate.FormTableDocContent;

/**
 * 表单数据表文档仓储接口（fe_form_table_doc / fe_form_table_content）。
 */
public interface FormTableDocRepository {

    /**
     * 同一事务内写入文档元数据与首版内容，返回已分配 ID 的文档聚合。
     */
    FormTableDoc saveWithContent(FormTableDoc doc, FormTableDocContent content);
}
