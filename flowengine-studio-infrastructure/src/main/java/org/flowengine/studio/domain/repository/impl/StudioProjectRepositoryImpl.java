package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.infrastructure.studio.mapper.StudioPageMapper;
import org.flowengine.infrastructure.studio.mapper.StudioProjectMapper;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Studio 项目仓储实现（DDD Infrastructure 层）
 * <p>
 * 委托 StudioProjectMapper 操作数据库，所有 SQL 由 LambdaQueryWrapper / LambdaUpdateWrapper 参数化构建。
 * 删除统一走显式逻辑删除（UPDATE SET del_flag='1'），不依赖 MyBatis-Plus 的 @TableLogic 自动拦截。
 *
 * @author chenweihua
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioProjectRepositoryImpl implements StudioProjectRepository {

    private final StudioProjectMapper studioProjectMapper;
    /** 20260916-chenweihua: 用于统计项目下的页面数，列表页展示 "N 个页面" */
    private final StudioPageMapper studioPageMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public IPage<StudioProject> selectPage(IPage<StudioProject> page, String projectName,
                                           String projectType, String starred, Long userId) {
        LambdaQueryWrapper<StudioProject> wrapper = new LambdaQueryWrapper<>();
        // 20260916-chenweihua: 列表页排除 description 等长文本，减少网络传输；
        // 节点快照在 studio_page 表，本表无大字段
        wrapper.eq(StudioProject::getDelFlag, NOT_DELETED);
        wrapper.like(StringUtils.isNotBlank(projectName), StudioProject::getProjectName, projectName);
        wrapper.eq(StringUtils.isNotBlank(projectType), StudioProject::getProjectType, projectType);
        wrapper.eq(StringUtils.isNotBlank(starred), StudioProject::getStarred, starred);
        // 20261001-audit（G4-4）：非管理员列表只返回本人创建的项目，防止跨用户越权枚举
        wrapper.eq(userId != null, StudioProject::getCreateBy, userId);
        wrapper.orderByDesc(StudioProject::getUpdateTime);
        return studioProjectMapper.selectPage(page, wrapper);
    }

    @Override
    public StudioProject selectById(Long id) {
        LambdaQueryWrapper<StudioProject> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioProject::getId, id).eq(StudioProject::getDelFlag, NOT_DELETED);
        return studioProjectMapper.selectOne(wrapper);
    }

    @Override
    public int insert(StudioProject entity) {
        return studioProjectMapper.insert(entity);
    }

    @Override
    public int updateById(StudioProject entity) {
        return studioProjectMapper.updateById(entity);
    }

    /**
     * 20260916-chenweihua: 乐观锁更新。WHERE 带 revision，SET 里 revision+1。
     * 不用 MyBatis-Plus 的 @Version 插件，因为那需要在 MybatisPlusConfig 注册
     * OptimisticLockerInnerInterceptor —— 那是全局配置，会影响全部 134 个模块，风险不可控。
     * 这里用显式 WHERE revision = ? 实现同等语义，作用域仅限本模块。
     */
    @Override
    public int updateWithRevision(StudioProject entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioProject> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioProject::getId, entity.getId())
               .eq(StudioProject::getRevision, entity.getRevision())
               .eq(StudioProject::getDelFlag, NOT_DELETED)
               .set(StudioProject::getRevision, entity.getRevision() + 1)
               .set(StudioProject::getUpdateTime, LocalDateTime.now())
               // 仅覆盖调用方显式传入的字段，未传的保持数据库原值
               .set(entity.getUpdateBy() != null, StudioProject::getUpdateBy, entity.getUpdateBy())
               .set(entity.getProjectName() != null, StudioProject::getProjectName, entity.getProjectName())
               .set(entity.getProjectType() != null, StudioProject::getProjectType, entity.getProjectType())
               .set(entity.getDescription() != null, StudioProject::getDescription, entity.getDescription())
               .set(entity.getCanvasWidth() != null, StudioProject::getCanvasWidth, entity.getCanvasWidth())
               .set(entity.getCanvasHeight() != null, StudioProject::getCanvasHeight, entity.getCanvasHeight())
               .set(entity.getCoverUrl() != null, StudioProject::getCoverUrl, entity.getCoverUrl())
               .set(entity.getStatus() != null, StudioProject::getStatus, entity.getStatus())
               .set(entity.getLibraryJson() != null, StudioProject::getLibraryJson, entity.getLibraryJson());
        return studioProjectMapper.update(null, wrapper);
    }

    /**
     * 20260916-chenweihua: 收藏是列表页的高频轻操作，不参与乐观锁 ——
     * 若走 revision 校验，用户在编辑器里改内容的同时在列表点收藏会互相打断，体验很差。
     */
    @Override
    public int updateStarred(Long id, String starred, String updateBy) {
        LambdaUpdateWrapper<StudioProject> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioProject::getId, id)
               .eq(StudioProject::getDelFlag, NOT_DELETED)
               .set(StudioProject::getStarred, starred)
               .set(StudioProject::getUpdateBy, updateBy)
               .set(StudioProject::getUpdateTime, LocalDateTime.now());
        return studioProjectMapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioProject> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioProject::getId, ids)
               .eq(StudioProject::getDelFlag, NOT_DELETED)
               .set(StudioProject::getDelFlag, DELETED)
               .set(StudioProject::getUpdateTime, LocalDateTime.now());
        int rows = studioProjectMapper.update(null, wrapper);
        log.debug("[StudioProject] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public long countPages(Long projectId) {
        if (projectId == null) {
            return 0L;
        }
        LambdaQueryWrapper<StudioPage> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioPage::getProjectId, projectId)
               .eq(StudioPage::getDelFlag, NOT_DELETED);
        return studioPageMapper.selectCount(wrapper);
    }

    /**
     * 20261002-chenweihua：一次 GROUP BY 取代「每行一次 count」。
     * <p>
     * 列名走字符串而不用 lambda：这是本仓唯一需要 selectMaps + 聚合的查询，
     * lambda 只支持列名映射、表达不了 {@code COUNT(*) AS cnt}。
     * <p>
     * 另注意别名一律用小写下划线 —— PostgreSQL 会把未加引号的别名折叠成小写，
     * 写成 {@code AS pageCount} 回来就成了 {@code pagecount}，取值直接取不到。
     */
    @Override
    public Map<Long, Long> countPagesByProjectIds(Collection<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Map.of();
        }
        List<Map<String, Object>> rows = studioPageMapper.selectMaps(
                new QueryWrapper<StudioPage>()
                        .select("project_id", "COUNT(*) AS cnt")
                        .in("project_id", projectIds)
                        .eq("del_flag", NOT_DELETED)
                        .groupBy("project_id"));
        Map<Long, Long> counts = new HashMap<>(rows.size());
        for (Map<String, Object> row : rows) {
            Object id = row.get("project_id");
            Object cnt = row.get("cnt");
            if (id instanceof Number idNum && cnt instanceof Number cntNum) {
                counts.put(idNum.longValue(), cntNum.longValue());
            }
        }
        return counts;
    }
}
