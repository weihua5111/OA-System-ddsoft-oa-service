package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmProjectType;

import java.util.List;

/** pm_project_type 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmProjectTypeRepository {

    PmProjectType selectById(Long id);

    List<PmProjectType> selectByIds(List<Long> ids);

    /** 列表摘要：不带 config_json 大字段（9 列投影），name 模糊 / status 等值可选，is_builtin DESC + create_time ASC */
    List<PmProjectType> selectSummaryList(String name, String status);

    /** 按类型编码计数（新增判重） */
    long countByTypeCode(String typeCode);

    int insert(PmProjectType entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmProjectType patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
