package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmDocVersion;

import java.util.List;

/** pm_doc_version 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmDocVersionRepository {

    PmDocVersion selectById(Long id);

    List<PmDocVersion> selectByIds(List<Long> ids);

    /** 按文档查版本链，version_no ASC（详情版本链用） */
    List<PmDocVersion> selectByDocumentIdOrderByVersionNo(Long documentId);

    /** 按文档清单批量查版本行（级联删除用；in 拼装口径与纯化前一致） */
    List<PmDocVersion> selectByDocumentIds(List<Long> documentIds);

    int insert(PmDocVersion entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmDocVersion patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
