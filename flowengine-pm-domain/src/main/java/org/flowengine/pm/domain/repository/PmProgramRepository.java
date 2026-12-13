package org.flowengine.pm.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmProgram;

import java.util.List;

/** pm_program 仓储端口（M4 pm P1 纯化：Wrapper/IPage 不再进 domain，查询拼装下沉基础设施适配器；del_flag 过滤由实现强制追加）。 */
public interface PmProgramRepository {

    PmProgram selectById(Long id);

    List<PmProgram> selectByIds(List<Long> ids);

    /** 分页查：name 模糊 / status 等值均可选，sort_no ASC + create_time DESC（口径与纯化前逐字一致） */
    PageResult<PmProgram> selectPage(int pageNum, int pageSize, String name, String status);

    /** 全量列表，sort_no ASC（树组装用） */
    List<PmProgram> selectAllOrderBySortNo();

    /** 全量列表（无序，后代收集用） */
    List<PmProgram> selectAll();

    /** 按项目集编号计数（新增判重） */
    long countByProgramCode(String programCode);

    int insert(PmProgram entity);

    /** 乐观锁更新：命中 0 行即版本冲突；patch 仅非 null 字段写库 */
    int updateWithVersion(PmProgram patch, Integer expectedVersion);

    /** 显式逻辑删除 */
    int deleteByIds(List<Long> ids);
}
