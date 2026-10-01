package org.flowengine.studio.domain.repository;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.studio.domain.model.entity.StudioProject;

import java.util.List;

/**
 * Studio 项目仓储接口（DDD Domain 层）
 * <p>
 * 定义持久化契约，由 Infrastructure 层实现。
 *
 * @author chenweihua
 */
public interface StudioProjectRepository {

    /**
     * 分页查询（名称模糊 + 类型 + 收藏过滤）。
     * userId 非空时仅返回该用户创建的项目（G4-4）；为空表示不按用户过滤（管理员入口）。
     */
    IPage<StudioProject> selectPage(IPage<StudioProject> page, String projectName,
                                    String projectType, String starred, Long userId);

    /** 根据ID查询（已过滤逻辑删除） */
    StudioProject selectById(Long id);

    /** 新增 */
    int insert(StudioProject entity);

    /** 普通更新（不校验版本号） */
    int updateById(StudioProject entity);

    /**
     * 20260916-chenweihua: 带版本号的乐观锁更新。
     * WHERE 带 revision，SET 里 revision+1；返回 0 表示版本冲突（并发覆盖被阻止）。
     */
    int updateWithRevision(StudioProject entity);

    /** 仅更新收藏状态（列表页星标，不触发乐观锁） */
    int updateStarred(Long id, String starred, String updateBy);

    /** 批量逻辑删除 */
    int deleteByIds(List<Long> ids);

    /** 统计某项目下的页面数量（用于列表展示） */
    long countPages(Long projectId);
}
