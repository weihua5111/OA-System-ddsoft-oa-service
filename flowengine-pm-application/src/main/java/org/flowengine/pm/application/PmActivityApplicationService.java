package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.pm.application.support.PmPermissionChecker;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.pm.domain.model.entity.PmActivity;
import org.flowengine.pm.domain.repository.PmActivityRepository;
import org.springframework.stereotype.Service;

/**
 * 活动审计应用服务（，契约 05 §21）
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
        // M4 pm P2b：查询拼装下沉仓储适配器；此处按原口径重建 IPage（TableDataInfo 只取 rows/total，契约不变）
        PageResult<PmActivity> pr = activityRepository.selectPageByProject(pn, ps, projectId, targetType, targetId);
        Page<PmActivity> page = new Page<>(pn, ps);
        page.setTotal(pr.getTotal());
        page.setRecords(pr.getRows());
        return page;
    }
}