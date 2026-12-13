package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmMember;
import org.flowengine.pm.domain.model.entity.PmProject;
import org.flowengine.pm.domain.model.entity.PmRecycle;
import org.flowengine.pm.domain.repository.PmMemberRepository;
import org.flowengine.pm.domain.repository.PmProjectRepository;
import org.flowengine.pm.domain.repository.PmRecycleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 回收站应用服务（，契约 05 §27，B12）
 * <p>
 * 批次可见/可操作口径：项目负责人（manager_id）或 owner/admin 角色成员，superadmin 全量。
 * 项目批次删除时成员同批被逻辑删，角色判定失效，故鉴权走含已删项目的 manager_id 兜底。
 * 恢复按 cascade_json 逐表回 del_flag='0'；项目删除前状态未留痕，恢复统一回 active 并在报告说明。
 * 清理为立即物理 DELETE（级联各表 + 批次行），不可再恢复。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PmRecycleApplicationService {

    private static final ObjectMapper MAPPER = new ObjectMapper().registerModule(new com.fasterxml.jackson.datatype.jsr310.JavaTimeModule()).disable(com.fasterxml.jackson.databind.SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);
    private static final int MAX_PAGE_SIZE = 1000;

    private final PmRecycleRepository recycleRepository;
    private final PmProjectRepository projectRepository;
    private final PmMemberRepository memberRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;

    public IPage<PmRecycle> page(Long projectId, Integer pageNum, Integer pageSize) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        Collection<Long> scope = null;
        if (!permission.isSuperAdmin()) {
            Set<Long> managed = managedProjectIds();
            if (projectId != null && !managed.contains(projectId)) {
                throw new ServiceException("无权查看该项目回收站", 403);
            }
            if (managed.isEmpty()) {
                return new Page<>(pn, ps);
            }
            scope = managed;
        }
        // M4 pm P2b：范围可见 + deleted_at DESC 分页下沉仓储适配器（scope=null 即超管不限范围）；按原口径重建 IPage
        PageResult<PmRecycle> pr = recycleRepository.selectPageByProjectScope(pn, ps, projectId, scope);
        Page<PmRecycle> result = new Page<>(pn, ps);
        result.setTotal(pr.getTotal());
        result.setRecords(pr.getRows());
        return result;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> restore(Long id) {
        PmRecycle batch = requireBatch(id);
        requireManage(batch.getProjectId());
        if ("project".equals(batch.getTargetType())) {
            requireProjectCodeFree(batch.getTargetId());
        }
        Map<String, List<Long>> cascade = parseCascade(batch.getCascadeJson());
        int rows = 0;
        for (Map.Entry<String, List<Long>> e : cascade.entrySet()) {
            rows += recycleRepository.restoreRows(e.getKey(), e.getValue());
        }
        boolean isProject = "project".equals(batch.getTargetType());
        if (isProject) {
            rows += recycleRepository.restoreRows("pm_project", List.of(batch.getTargetId()));
            PmProject p = projectRepository.selectById(batch.getTargetId());
            if (p != null) {
                PmProject patch = new PmProject();
                patch.setId(p.getId());
                patch.setStatus("active");
                patch.setUpdateBy(LoginHelper.getUserIdStr());
                patch.setUpdateTime(LocalDateTime.now());
                projectRepository.updateWithVersion(patch, p.getVersion());
            }
        }
        recycleRepository.deleteByIds(List.of(id));
        activityRecorder.record(batch.getProjectId(), batch.getTargetType(), batch.getTargetId(), "restore", null);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("restoredRows", rows);
        if (isProject) {
            out.put("note", "项目删除前状态未留痕，恢复后统一置为 active");
        }
        return out;
    }

    @Transactional(rollbackFor = Exception.class)
    public void purge(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要清理的批次");
        }
        for (Long id : ids) {
            PmRecycle batch = requireBatch(id);
            requireManage(batch.getProjectId());
            Map<String, List<Long>> cascade = parseCascade(batch.getCascadeJson());
            for (Map.Entry<String, List<Long>> e : cascade.entrySet()) {
                recycleRepository.purgeRows(e.getKey(), e.getValue());
            }
            if ("project".equals(batch.getTargetType())) {
                recycleRepository.purgeRows("pm_project", List.of(batch.getTargetId()));
                // 活动流/每日快照无 del_flag，物理清理阶段按项目整体清除
                recycleRepository.purgeByProject("pm_activity", batch.getTargetId());
                recycleRepository.purgeByProject("pm_daily_snapshot", batch.getTargetId());
            }
            activityRecorder.record(batch.getProjectId(), batch.getTargetType(), batch.getTargetId(), "purge", null);
        }
        recycleRepository.deleteByIds(ids);
    }

    /** 恢复前检查编号占用：项目编号/项目键为业务唯一标识，与在用项目冲突时拒绝恢复而非静默重号 */
    private void requireProjectCodeFree(Long projectId) {
        PmProject deleted = projectRepository.selectByIdIncludeDeleted(projectId);
        if (deleted == null) {
            throw new ServiceException("待恢复项目已不存在，请刷新回收站");
        }
        if (deleted.getProjectCode() != null) {
            LambdaQueryWrapper<PmProject> cw = new LambdaQueryWrapper<>();
            cw.eq(PmProject::getProjectCode, deleted.getProjectCode());
            PmProject live = projectRepository.selectList(cw).stream().findFirst().orElse(null);
            if (live != null) {
                throw new ServiceException("存在同编号的在用项目「" + live.getName() + "」（" + deleted.getProjectCode() + "），请先处理后再恢复", 409);
            }
        }
        if (deleted.getProjectKey() != null) {
            LambdaQueryWrapper<PmProject> kw = new LambdaQueryWrapper<>();
            kw.eq(PmProject::getProjectKey, deleted.getProjectKey());
            PmProject live = projectRepository.selectList(kw).stream().findFirst().orElse(null);
            if (live != null) {
                throw new ServiceException("项目键 " + deleted.getProjectKey() + " 已被在用项目「" + live.getName() + "」占用，请先处理后再恢复", 409);
            }
        }
    }

    private PmRecycle requireBatch(Long id) {
        PmRecycle batch = recycleRepository.selectById(id);
        if (batch == null) {
            throw new ServiceException("回收站批次不存在或已被清理");
        }
        return batch;
    }

    /** 负责人口径：manager_id 本人（含已删项目）或存活项目 owner/admin 角色；superadmin 放行 */
    private void requireManage(Long projectId) {
        if (permission.isSuperAdmin()) {
            return;
        }
        PmProject p = projectRepository.selectByIdIncludeDeleted(projectId);
        if (p == null) {
            throw new ServiceException("项目不存在");
        }
        Long me = LoginHelper.getUserId();
        if (me != null && me.equals(p.getManagerId())) {
            return;
        }
        String role = permission.roleOf(projectId);
        if ("owner".equals(role) || "admin".equals(role)) {
            return;
        }
        throw new ServiceException("仅项目负责人可操作回收站", 403);
    }

    private Set<Long> managedProjectIds() {
        Long me = LoginHelper.getUserId();
        Set<Long> ids = new HashSet<>();
        LambdaQueryWrapper<PmMember> mw = new LambdaQueryWrapper<>();
        mw.eq(PmMember::getUserId, me).in(PmMember::getRoleCode, List.of("owner", "admin"));
        for (PmMember m : memberRepository.selectList(mw)) {
            ids.add(m.getProjectId());
        }
        for (PmProject p : projectRepository.selectByManagerIdIncludeDeleted(me)) {
            ids.add(p.getId());
        }
        return ids;
    }

    private Map<String, List<Long>> parseCascade(String json) {
        if (StringUtils.isBlank(json)) {
            return Map.of();
        }
        try {
            return MAPPER.readValue(json, new TypeReference<Map<String, List<Long>>>() {
            });
        } catch (Exception e) {
            log.error("[PmRecycle] 级联清单解析失败", e);
            throw new ServiceException("批次级联清单损坏，无法恢复/清理");
        }
    }
}