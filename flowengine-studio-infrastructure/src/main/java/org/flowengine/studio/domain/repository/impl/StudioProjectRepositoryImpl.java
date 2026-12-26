package org.flowengine.studio.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.infrastructure.studio.mapper.StudioPageMapper;
import org.flowengine.infrastructure.studio.mapper.StudioProjectMapper;
import org.flowengine.infrastructure.studio.persistence.StudioPagePO;
import org.flowengine.infrastructure.studio.persistence.StudioProjectPO;
import org.flowengine.infrastructure.studio.persistence.converter.StudioProjectConverter;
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
 * M4 studio B3：Mapper 挂钩 PO，端口经 PageResult/转换器出入，查询条件逐字不变。
 *
 */
@Slf4j
@RequiredArgsConstructor
@Repository
public class StudioProjectRepositoryImpl implements StudioProjectRepository {

    private final StudioProjectMapper studioProjectMapper;
    /** 用于统计项目下的页面数，列表页展示 "N 个页面" */
    private final StudioPageMapper studioPageMapper;

    /** 逻辑删除标记：已删除 */
    private static final String DELETED = "1";
    /** 逻辑删除标记：正常 */
    private static final String NOT_DELETED = "0";

    @Override
    public PageResult<StudioProject> selectPage(int pageNum, int pageSize, String projectName,
                                                String projectType, String starred, Long userId) {
        LambdaQueryWrapper<StudioProjectPO> wrapper = new LambdaQueryWrapper<>();
        // 列表页排除 description 等长文本，减少网络传输；
        // 节点快照在 studio_page 表，本表无大字段
        wrapper.eq(StudioProjectPO::getDelFlag, NOT_DELETED);
        wrapper.like(StringUtils.isNotBlank(projectName), StudioProjectPO::getProjectName, projectName);
        wrapper.eq(StringUtils.isNotBlank(projectType), StudioProjectPO::getProjectType, projectType);
        wrapper.eq(StringUtils.isNotBlank(starred), StudioProjectPO::getStarred, starred);
        // 非管理员列表只返回本人创建的项目，防止跨用户越权枚举
        // create_by 为 varchar，必须绑定字符串，否则 PostgreSQL 会报 varchar = bigint 无匹配操作符
        wrapper.eq(userId != null, StudioProjectPO::getCreateBy, userId == null ? null : String.valueOf(userId));
        wrapper.orderByDesc(StudioProjectPO::getUpdateTime);
        IPage<StudioProjectPO> result = studioProjectMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(StudioProjectConverter.toDomainList(result.getRecords()),
                result.getTotal(), pageNum, pageSize);
    }

    @Override
    public List<StudioProject> selectAccessibleList(String projectName, Long userId, int limit) {
        if (userId == null || limit <= 0) {
            return List.of();
        }
        String uid = String.valueOf(userId);
        LambdaQueryWrapper<StudioProjectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioProjectPO::getDelFlag, NOT_DELETED)
               .like(StringUtils.isNotBlank(projectName), StudioProjectPO::getProjectName, projectName)
               .and(w -> w.eq(StudioProjectPO::getCreateBy, uid)
                       .or()
                       .exists("SELECT 1 FROM studio_member m WHERE m.project_id = CAST(studio_project.id AS VARCHAR) "
                               + "AND m.user_id = {0} AND COALESCE(m.del_flag, '0') = '0'", uid))
               .orderByDesc(StudioProjectPO::getUpdateTime)
               .orderByDesc(StudioProjectPO::getId);
        Page<StudioProjectPO> page = new Page<>(1, limit, false);
        return StudioProjectConverter.toDomainList(studioProjectMapper.selectPage(page, wrapper).getRecords());
    }

    @Override
    public StudioProject selectById(Long id) {
        LambdaQueryWrapper<StudioProjectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioProjectPO::getId, id).eq(StudioProjectPO::getDelFlag, NOT_DELETED);
        return StudioProjectConverter.toDomain(studioProjectMapper.selectOne(wrapper));
    }

    /**
     * 归属校验专用：只查 id / create_by。
     * <p>
     * 不能复用 {@link #selectById}：那一版会把 library_json（组件库快照）一起读回来，
     * 而归属判定只需要「创建人是谁」。首屏每个接口校验一次、后台水合每页再校验一次，
     * 整行读的 IO 与 JDBC 映射开销全是白花的。
     * <p>
     * 值可以为 null（历史数据没写 create_by），所以用 HashMap 而不是 Map.of；
     * 键不存在表示项目不存在或已删除。
     */
    @Override
    public Map<Long, String> selectOwnersByIds(Collection<Long> projectIds) {
        if (projectIds == null || projectIds.isEmpty()) {
            return Map.of();
        }
        LambdaQueryWrapper<StudioProjectPO> wrapper = new LambdaQueryWrapper<>();
        wrapper.select(StudioProjectPO::getId, StudioProjectPO::getCreateBy)
               .in(StudioProjectPO::getId, projectIds)
               .eq(StudioProjectPO::getDelFlag, NOT_DELETED);
        List<StudioProjectPO> rows = studioProjectMapper.selectList(wrapper);
        Map<Long, String> owners = new HashMap<>(rows.size());
        for (StudioProjectPO row : rows) {
            if (row.getId() != null) {
                owners.put(row.getId(), row.getCreateBy());
            }
        }
        return owners;
    }

    @Override
    public int insert(StudioProject entity) {
        StudioProjectPO po = StudioProjectConverter.toPO(entity);
        int rows = studioProjectMapper.insert(po);
        // 雪花 ID 由 MP 在 PO 侧生成，必须回写域实体（调用方 insert 后即读 entity.getId()）
        entity.setId(po.getId());
        return rows;
    }

    @Override
    public int updateById(StudioProject entity) {
        return studioProjectMapper.updateById(StudioProjectConverter.toPO(entity));
    }

    /**
     * 带版本号的乐观锁更新。
     * 不用 MyBatis-Plus 的 @Version 插件，因为那需要在 MybatisPlusConfig 注册
     * OptimisticLockerInnerInterceptor —— 那是全局配置，会影响全部 134 个模块，风险不可控。
     * 这里用显式 WHERE revision = ? 实现同等语义，作用域仅限本模块。
     */
    @Override
    public int updateWithRevision(StudioProject entity) {
        if (entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<StudioProjectPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioProjectPO::getId, entity.getId())
               .eq(StudioProjectPO::getRevision, entity.getRevision())
               .eq(StudioProjectPO::getDelFlag, NOT_DELETED)
               .set(StudioProjectPO::getRevision, entity.getRevision() + 1)
               .set(StudioProjectPO::getUpdateTime, LocalDateTime.now())
               // 仅覆盖调用方显式传入的字段，未传的保持数据库原值
               .set(entity.getUpdateBy() != null, StudioProjectPO::getUpdateBy, entity.getUpdateBy())
               .set(entity.getProjectName() != null, StudioProjectPO::getProjectName, entity.getProjectName())
               .set(entity.getProjectType() != null, StudioProjectPO::getProjectType, entity.getProjectType())
               .set(entity.getDescription() != null, StudioProjectPO::getDescription, entity.getDescription())
               .set(entity.getCanvasWidth() != null, StudioProjectPO::getCanvasWidth, entity.getCanvasWidth())
               .set(entity.getCanvasHeight() != null, StudioProjectPO::getCanvasHeight, entity.getCanvasHeight())
               .set(entity.getCoverUrl() != null, StudioProjectPO::getCoverUrl, entity.getCoverUrl())
               .set(entity.getStatus() != null, StudioProjectPO::getStatus, entity.getStatus())
               .set(entity.getLibraryJson() != null, StudioProjectPO::getLibraryJson, entity.getLibraryJson());
        return studioProjectMapper.update(null, wrapper);
    }

    /**
     * 收藏是列表页的高频轻操作，不参与乐观锁 ——
     * 若走 revision 校验，用户在编辑器里改内容的同时在列表点收藏会互相打断，体验很差。
     */
    @Override
    public int updateStarred(Long id, String starred, String updateBy) {
        LambdaUpdateWrapper<StudioProjectPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(StudioProjectPO::getId, id)
               .eq(StudioProjectPO::getDelFlag, NOT_DELETED)
               .set(StudioProjectPO::getStarred, starred)
               .set(StudioProjectPO::getUpdateBy, updateBy)
               .set(StudioProjectPO::getUpdateTime, LocalDateTime.now());
        return studioProjectMapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<StudioProjectPO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(StudioProjectPO::getId, ids)
               .eq(StudioProjectPO::getDelFlag, NOT_DELETED)
               .set(StudioProjectPO::getDelFlag, DELETED)
               .set(StudioProjectPO::getUpdateTime, LocalDateTime.now());
        int rows = studioProjectMapper.update(null, wrapper);
        log.debug("[StudioProject] 逻辑删除 {} 条记录, IDs={}", rows, ids);
        return rows;
    }

    @Override
    public long countPages(Long projectId) {
        if (projectId == null) {
            return 0L;
        }
        LambdaQueryWrapper<StudioPagePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(StudioPagePO::getProjectId, projectId)
               .eq(StudioPagePO::getDelFlag, NOT_DELETED);
        return studioPageMapper.selectCount(wrapper);
    }

    /**
     * 一次 GROUP BY 取代「每行一次 count」。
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
                new QueryWrapper<StudioPagePO>()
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
