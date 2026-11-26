package org.flowengine.pm.application;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.pm.application.support.PmActivityRecorder;
import org.flowengine.pm.domain.model.entity.PmNotification;
import org.flowengine.pm.domain.repository.PmNotificationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 通知中心应用服务（20261127-chenweihua，B10，契约 05 §22）
 * <p>
 * 本人数据隔离：所有读写强制 user_id=当前登录人，无 pm 权限码（登录即可）。
 */
@Service
@RequiredArgsConstructor
public class PmNotificationApplicationService {

    private static final int MAX_PAGE_SIZE = 1000;

    private final PmNotificationRepository notificationRepository;
    private final PmActivityRecorder activityRecorder;

    public IPage<PmNotification> page(String isRead, Integer pageNum, Integer pageSize) {
        int pn = pageNum == null || pageNum < 1 ? 1 : pageNum;
        int ps = pageSize == null || pageSize < 1 ? 20 : Math.min(pageSize, MAX_PAGE_SIZE);
        LambdaQueryWrapper<PmNotification> w = new LambdaQueryWrapper<>();
        w.eq(PmNotification::getUserId, LoginHelper.getUserId());
        w.eq(StringUtils.isNotBlank(isRead), PmNotification::getIsRead, isRead);
        w.orderByDesc(PmNotification::getCreateTime);
        return notificationRepository.selectPage(new Page<>(pn, ps), w);
    }

    public long unreadCount() {
        LambdaQueryWrapper<PmNotification> w = new LambdaQueryWrapper<>();
        w.eq(PmNotification::getUserId, LoginHelper.getUserId());
        w.eq(PmNotification::getIsRead, "0");
        return notificationRepository.selectCount(w);
    }

    @Transactional(rollbackFor = Exception.class)
    public void read(Long id) {
        PmNotification n = notificationRepository.selectById(id);
        if (n == null) {
            throw new ServiceException("通知不存在或已被删除");
        }
        if (!n.getUserId().equals(LoginHelper.getUserId())) {
            throw new ServiceException("无权操作他人通知", 403);
        }
        if ("1".equals(n.getIsRead())) {
            return;
        }
        PmNotification patch = new PmNotification();
        patch.setId(id);
        patch.setIsRead("1");
        patch.setUpdateBy(LoginHelper.getUserIdStr());
        patch.setUpdateTime(LocalDateTime.now());
        notificationRepository.updateById(patch);
        // pm_activity 的 project_id/target_id 均 NOT NULL：无项目上下文的通知不记活动
        if (n.getProjectId() != null) {
            activityRecorder.record(n.getProjectId(), "notification", n.getId(), "read", null);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public int readAll() {
        // 单条 UPDATE 批量置已读；无单一项目/对象上下文，不逐条刷活动避免审计噪声
        return notificationRepository.markAllRead(LoginHelper.getUserId(), LoginHelper.getUserIdStr());
    }
}