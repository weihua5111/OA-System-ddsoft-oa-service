package org.flowengine.form.domain.repository.formdata;

import org.flowengine.form.domain.model.formdata.FieldMeta;

import java.util.List;

/**
 * 字段元数据仓储端口。
 *
 * <p>M4（ADR-0006）F3 批纯化：原 {@code selectList(Wrapper)} 签名泄漏
 * MyBatis-Plus {@code Wrapper}，现改为语义化查询方法；条件序列由各适配器
 * 逐字复刻（eq(field_name)→inSql(table_id) 等），查询逻辑零改动。
 */
public interface FieldMetaStorePort {

    FieldMeta create();

    /** 按表 ID 取全部字段元数据（原 QueryWrapper.eq("table_id", ...)）。 */
    List<FieldMeta> listByTableId(Long tableId);

    /** 按表 ID 取字段元数据并按 ordinal 升序（原 eq("table_id")→orderByAsc("ordinal")）。 */
    List<FieldMeta> listByTableIdOrderByOrdinal(Long tableId);

    /**
     * 按字段名 + table_id 子查询取字段元数据。
     *
     * <p>子查询 SQL 片段由调用方按存量口径拼装（原 inSql("table_id", ...) 逐字复刻），
     * 端口不再暴露框架 Wrapper 类型。
     */
    List<FieldMeta> listByFieldNameAndTableIdInSubquery(String fieldName, String tableIdSubquery);

    int insert(FieldMeta entity);
}
