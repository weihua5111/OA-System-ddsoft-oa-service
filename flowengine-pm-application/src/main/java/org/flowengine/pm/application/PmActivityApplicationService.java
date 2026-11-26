package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.pm.domain.repository.PmActivityRepository;
import org.springframework.stereotype.Service;

/**
 * 活动审计应用服务（20261127-chenweihua，契约 05 §21）
 * <p>
 * append-only 只读：写入统一走 PmActivityRecorder，这里只提供项目内倒序分页。
 */
@Service
@RequiredArgsConstructor
public class PmActivityApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PmActivityRepository activityRepository;
    private final PmPermissionChecker permission;

    public IPage<PmActivity> page(Integer pageNum, Integer pageSize, Long projectId, String targetType, Long targetId) {
        if (projectId == null) {
            throw new ServiceException("projectId 不能为空");
        }
        permission.requireView(projectId);
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 10 : Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<PmActivity> w = new LambdaQueryWrapper<>();
        w.eq(PmActivity::getProjectId, projectId);
        w.eq(StringUtils.isNotBlank(targetType), PmActivity::getTargetType, targetType);
        w.eq(targetId != null, PmActivity::getTargetId, targetId);
        // 同一秒内多条活动按 id 兜底倒序，保证时间线稳定
        w.orderByDesc(PmActivity::getCreateTime).orderByDesc(PmActivity::getId);
        return activityRepository.selectPage(new Page<>(pn, ps), w);
    }
}