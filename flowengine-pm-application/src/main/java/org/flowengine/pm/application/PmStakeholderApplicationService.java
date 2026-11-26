package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmStakeholder;
import org.flowengine.pm.domain.repository.PmStakeholderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 干系人应用服务（20261127-chenweihua，契约 05 §5）
 * <p>
 * 权力/利益方格数据源：influence/interest 各 1–5，越界即拒——方格定位失真比缺数据更糟。
 */
@Service
@RequiredArgsConstructor
public class PmStakeholderApplicationService {

    private final PmStakeholderRepository stakeholderRepository;
    private final PmPermissionChecker permission;
    private final PmActivityRecorder activityRecorder;

    public List<PmStakeholder> list(Long projectId) {
        permission.requireView(projectId);
        LambdaQueryWrapper<PmStakeholder> w = new LambdaQueryWrapper<>();
        w.eq(PmStakeholder::getProjectId, projectId)
                .orderByDesc(PmStakeholder::getInfluence).orderByDesc(PmStakeholder::getInterest);
        return stakeholderRepository.selectList(w);
    }

    @Transactional(rollbackFor = Exception.class)
    public Long insert(PmStakeholder entity) {
        if (entity.getProjectId() == null) {
            throw new ServiceException("项目ID不能为空");
        }
        permission.requireWritable(entity.getProjectId());
        permission.require(entity.getProjectId(), "stakeholder:edit");
        if (StringUtils.isBlank(entity.getName())) {
            throw new ServiceException("干系人姓名不能为空");
        }
        requireScale(entity.getInfluence(), "影响力");
        requireScale(entity.getInterest(), "关注度");
        entity.setTenantId(LoginHelper.getTenantId());
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setDelFlag("0");
        stakeholderRepository.insert(entity);
        activityRecorder.record(entity.getProjectId(), "stakeholder", entity.getId(), "create", null);
        return entity.getId();
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(PmStakeholder entity) {
        PmStakeholder existing = requireStakeholder(entity.getId());
        permission.requireWritable(existing.getProjectId());
        permission.require(existing.getProjectId(), "stakeholder:edit");
        if (entity.getInfluence() != null) {
            requireScale(entity.getInfluence(), "影响力");
        }
        if (entity.getInterest() != null) {
            requireScale(entity.getInterest(), "关注度");
        }
        PmStakeholder patch = new PmStakeholder();
        patch.setId(existing.getId());
        patch.setName(entity.getName());
        patch.setDept(entity.getDept());
        patch.setRole(entity.getRole());
        patch.setInfluence(entity.getInfluence());
        patch.setInterest(entity.getInterest());
        patch.setStrategy(entity.getStrategy());
        patch.setExpectation(entity.getExpectation());
        patch.setUserId(entity.getUserId());
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        stakeholderRepository.updateById(patch);
        List<Map<String, Object>> diffs = activityRecorder.newDiffs();
        // patch 语义：null 表示不改，只有传值才可能产生 diff
        if (entity.getName() != null) {
            PmActivityRecorder.addIfChanged(diffs, "name", existing.getName(), entity.getName());
        }
        if (entity.getInfluence() != null) {
            PmActivityRecorder.addIfChanged(diffs, "influence", existing.getInfluence(), entity.getInfluence());
        }
        if (entity.getInterest() != null) {
            PmActivityRecorder.addIfChanged(diffs, "interest", existing.getInterest(), entity.getInterest());
        }
        if (entity.getStrategy() != null) {
            PmActivityRecorder.addIfChanged(diffs, "strategy", existing.getStrategy(), entity.getStrategy());
        }
        activityRecorder.record(existing.getProjectId(), "stakeholder", existing.getId(), "update", diffs);
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的干系人");
        }
        List<PmStakeholder> stakeholders = stakeholderRepository.selectByIds(ids);
        if (stakeholders.isEmpty()) {
            throw new ServiceException("干系人不存在或已被删除");
        }
        Set<Long> checked = new HashSet<>();
        for (PmStakeholder s : stakeholders) {
            if (checked.add(s.getProjectId())) {
                permission.requireWritable(s.getProjectId());
                permission.require(s.getProjectId(), "stakeholder:edit");
            }
        }
        stakeholderRepository.deleteByIds(ids);
        for (PmStakeholder s : stakeholders) {
            activityRecorder.record(s.getProjectId(), "stakeholder", s.getId(), "delete", null);
        }
    }

    private PmStakeholder requireStakeholder(Long id) {
        PmStakeholder s = stakeholderRepository.selectById(id);
        if (s == null) {
            throw new ServiceException("干系人不存在或已被删除");
        }
        return s;
    }

    private void requireScale(Integer value, String label) {
        if (value == null || value < 1 || value > 5) {
            throw new ServiceException(label + "必须在 1–5 之间");
        }
    }
}