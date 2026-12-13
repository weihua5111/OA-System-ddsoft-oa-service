package org.flowengine.pm.domain.repository;

import org.flowengine.pm.domain.model.entity.PmBaseline;

import java.util.List;

/** pm_baseline 仓储端口（M4 pm P2b 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmBaselineRepository {

    PmBaseline selectById(Long id);

    List<PmBaseline> selectByIds(List<Long> ids);

    /** 基线列表：project_id 等值 + version_no DESC */
    List<PmBaseline> selectByProjectIdOrderVersionNoDesc(Long projectId);

    /** 最新基线单行：version_no DESC LIMIT 1，无基线返回 null */
    PmBaseline selectLatestByProjectId(Long projectId);

    int insert(PmBaseline entity);

    /** 增量更新：patch 仅非 null 字段写库 */
    int updateById(PmBaseline patch);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);

    List<PmBaseline> selectByProjectId(Long projectId);
}
