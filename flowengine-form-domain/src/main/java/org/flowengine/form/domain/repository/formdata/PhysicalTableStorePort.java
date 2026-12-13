package org.flowengine.form.domain.repository.formdata;

import org.flowengine.form.domain.model.formdata.PhysicalTable;

import java.util.List;

/**
 * 物理表元数据仓储端口。
 *
 * <p>M4（ADR-0006）F3 批纯化：原 Wrapper 入参方法改为语义化查询，
 * 条件序列由适配器逐字复刻（含原 selectList(null) 全量查询），查询逻辑零改动。
 */
public interface PhysicalTableStorePort {

    /** 创建持久化对象实例，使 application 不必直接构造 PO。 */
    PhysicalTable create();

    /** 按 form_key + form_version 取单条（原 QueryWrapper.eq("form_key")→eq("form_version")）。 */
    PhysicalTable selectByFormKeyAndVersion(String formKey, Integer formVersion);

    /** 按 table_name 取单条（原 QueryWrapper.eq("table_name", ...)）。 */
    PhysicalTable selectByTableName(String tableName);

    /** 全量查询（原 selectList(null)，无条件序列）。 */
    List<PhysicalTable> selectAll();

    /** 全量并按 created_time 倒序（原 orderByDesc("created_time")）。 */
    List<PhysicalTable> listOrderByCreatedTimeDesc();

    /** 按 form_key 取全部版本并按 form_version 倒序（原 eq("form_key")→orderByDesc("form_version")）。 */
    List<PhysicalTable> listByFormKeyOrderByVersionDesc(String formKey);

    PhysicalTable selectByFormKeyVersion(String formKey, Integer formVersion);

    int insertWithJsonb(PhysicalTable entity);

    int updateById(PhysicalTable entity);

    int updateByPrimaryKeyWithJsonb(PhysicalTable entity);
}
