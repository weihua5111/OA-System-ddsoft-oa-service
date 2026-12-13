package org.flowengine.form.domain.repository.formdata;

import org.flowengine.form.domain.model.formdata.FieldRenameMap;

import java.util.List;

/**
 * 字段关联映射仓储端口。
 *
 * <p>M4（ADR-0006）F3 批纯化：原 Wrapper 入参方法改为语义化查询/删除，
 * 条件序列由适配器逐字复刻，查询逻辑零改动。
 */
public interface FieldRenameMapStorePort {

    FieldRenameMap create();

    /** 按 form_key 取全部映射（原 QueryWrapper.eq("form_key", ...)）。 */
    List<FieldRenameMap> listByFormKey(String formKey);

    /** 按 form_key + new_field 取单条映射（原 eq("form_key")→eq("new_field")）。 */
    FieldRenameMap selectByFormKeyAndNewField(String formKey, String newField);

    int insert(FieldRenameMap entity);

    /** 按 form_key + new_field 删除映射（原 eq("form_key")→eq("new_field")）。 */
    int deleteByFormKeyAndNewField(String formKey, String newField);
}
