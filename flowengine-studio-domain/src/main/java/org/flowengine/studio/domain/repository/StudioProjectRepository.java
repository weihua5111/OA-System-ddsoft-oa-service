package org.flowengine.studio.domain.repository;

import org.flowengine.domain.model.common.PageResult;
import org.flowengine.studio.domain.model.entity.StudioProject;

import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * Studio 项目仓储接口（DDD Domain 层）
 * <p>
 * 定义持久化契约，由 Infrastructure 层实现。
 * M4 studio B3 纯化：Wrapper/IPage 不再进 domain，分页拼装下沉基础设施适配器。
 */
public interface StudioProjectRepository {

    /**
     * 分页查询（名称模糊 + 类型 + 收藏过滤）。
     * userId 非空时仅返回该用户创建的项目（G4-4）；为空表示不按用户过滤（管理员入口）。
     */
    PageResult<StudioProject> selectPage(int pageNum, int pageSize, String projectName,
                                         String projectType, String starred, Long userId);

    /** 根据ID查询（已过滤逻辑删除） */
    StudioProject selectById(Long id);

    /** 新增 */
    int insert(StudioProject entity);

    /** 普通更新（不校验版本号） */
    int updateById(StudioProject entity);

    /**
     * 带版本号的乐观锁更新。
     * WHERE 带 revision，SET 里 revision+1；返回 0 表示版本冲突（并发覆盖被阻止）。
     */
    int updateWithRevision(StudioProject entity);

    /** 仅更新收藏状态（列表页星标，不触发乐观锁） */
    int updateStarred(Long id, String starred, String updateBy);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 统计某项目下的页面数量（用于列表展示） */
    long countPages(Long projectId);

    /**
     * 批量统计各项目的页面数（列表页用）。
     *
     * 列表页要显示每个项目的「N 页」。原先前端逐行调单条 count，
     * 一页 24 张卡就是 24 次额外往返（实测累计约 300ms）。改成一次 GROUP BY 全部带回来。
     *
     * @return projectId -> 页数；没有页面的项目不出现在结果里，调用方按缺省 0 处理
     */
    Map<Long, Long> countPagesByProjectIds(Collection<Long> projectIds);
}
