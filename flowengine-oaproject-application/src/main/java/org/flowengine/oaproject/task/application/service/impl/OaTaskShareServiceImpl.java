package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.oaproject.task.application.dto.OaTaskShareCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskShareLogVO;
import org.flowengine.oaproject.task.application.dto.OaTaskShareVO;
import org.flowengine.oaproject.task.application.service.OaTaskLogService;
import org.flowengine.oaproject.task.application.service.OaTaskPermService;
import org.flowengine.oaproject.task.application.service.OaTaskShareService;
import org.flowengine.oaproject.task.domain.model.CollabTask;
import org.flowengine.oaproject.task.domain.model.CollabTaskShareLog;
import org.flowengine.oaproject.task.domain.model.CollabTaskShare;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskShareLogStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskShareStorePort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 分享链接服务实现（B-P3-01）
 *
 * <p>令牌校验遵循「过期即失效、撤销即停用、密码一致才放行」，支持水印与访问日志留痕。
 *
 */
@Service
public class OaTaskShareServiceImpl implements OaTaskShareService {

    private static final int STATUS_VALID = 1;

    private final CollabTaskShareStorePort sharePort;
    private final CollabTaskShareLogStorePort shareLogPort;
    private final CollabTaskStorePort taskPort;
    private final OaTaskPermService taskPermService;
    private final OaTaskLogService taskLogService;

    public OaTaskShareServiceImpl(CollabTaskShareStorePort sharePort,
                                  CollabTaskShareLogStorePort shareLogPort,
                                  CollabTaskStorePort taskPort,
                                  OaTaskPermService taskPermService,
                                  OaTaskLogService taskLogService) {
        this.sharePort = sharePort;
        this.shareLogPort = shareLogPort;
        this.taskPort = taskPort;
        this.taskPermService = taskPermService;
        this.taskLogService = taskLogService;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public String create(OaTaskShareCreateDTO dto, Long userId) {
        if (dto.createTaskId() == null) {
            throw new MybatisPlusException("被分享任务不能为空");
        }
        CollabTaskShare po = sharePort.create();
        po.setTaskId(dto.createTaskId());
        po.setToken(UUID.randomUUID().toString().replace("-", ""));
        po.setCreatorId(userId);
        po.setPermission(dto.permission() == null ? "view" : dto.permission());
        po.setPassword(dto.password());
        po.setExpireTime(dto.expireTime());
        po.setWatermark(dto.watermark() == null ? 0 : dto.watermark());
        po.setStatus(STATUS_VALID);
        po.setViewCount(0);
        po.setCreateBy(userId);
        sharePort.insert(po);
        // 补操作日志：创建分享
        taskLogService.record(dto.createTaskId(), "share", "创建分享", null, po.getPermission(),
                userId, LoginHelper.getUsername());
        return po.getToken();
    }

    @Override
    public List<OaTaskShareVO> listByTask(Long taskId) {
        Long currentUser = LoginHelper.getUserId();
        boolean privileged = isPrivileged(currentUser);
        return sharePort.selectList(Wrappers.<CollabTaskShare>query()
                        .eq(taskId != null, "task_id", taskId)
                        .orderByDesc("create_time"))
                .stream()
                .filter(po -> privileged || java.util.Objects.equals(po.getCreatorId(), currentUser))
                .map(this::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void revoke(Long shareId, Long userId) {
        CollabTaskShare po = getExisting(shareId);
        po.setStatus(0);
        po.setCreateBy(userId);
        sharePort.updateById(po);
        // 补操作日志：撤销分享
        taskLogService.record(po.getTaskId(), "share", "撤销分享", "有效", "已撤销",
                userId, LoginHelper.getUsername());
    }

    @Override
    public OaTaskShareVO verify(String token, String password) {
        if (token == null || token.isBlank()) {
            return null;
        }
        CollabTaskShare po = sharePort.selectOne(Wrappers.<CollabTaskShare>query()
                .eq("token", token)
                .eq("status", STATUS_VALID));
        if (po == null || isExpired(po)) {
            return null;
        }
        // 有密码时须校验；校验失败返回 null
        if (po.getPassword() != null && !po.getPassword().isBlank()
                && !po.getPassword().equals(password)) {
            return null;
        }
        return toVO(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void logAccess(Long shareId, String visitorName, String visitorIp, String visitorUa, String action) {
        CollabTaskShareLog log = shareLogPort.create();
        log.setShareId(shareId);
        log.setVisitorName(visitorName);
        log.setVisitorIp(visitorIp);
        log.setVisitorUa(visitorUa);
        log.setAction(action);
        log.setAccessTime(LocalDateTime.now());
        shareLogPort.insert(log);

        CollabTaskShare po = getExisting(shareId);
        po.setViewCount(po.getViewCount() == null ? 1 : po.getViewCount() + 1);
        sharePort.updateById(po);
    }

    @Override
    public List<OaTaskShareLogVO> listLog(Long shareId) {
        CollabTaskShare po = getExisting(shareId);
        Long currentUser = LoginHelper.getUserId();
        if (!isPrivileged(currentUser) && !java.util.Objects.equals(po.getCreatorId(), currentUser)) {
            // 不区分"不存在/无权"，避免枚举 shareId 探测他人分享访问日志
            throw new ServiceException("分享不存在");
        }
        return shareLogPort.selectList(Wrappers.<CollabTaskShareLog>query()
                        .eq("share_id", shareId)
                        .orderByDesc("access_time"))
                .stream().map(l -> new OaTaskShareLogVO(l.getId(), l.getShareId(), l.getVisitorName(),
                        l.getVisitorIp(), l.getVisitorUa(), l.getAction(), l.getAccessTime()))
                .collect(Collectors.toList());
    }

    private boolean isPrivileged(Long userId) {
        String role = taskPermService.roleOf(userId);
        return OaTaskPermService.ROLE_SYSTEM.equals(role) || OaTaskPermService.ROLE_LEADER.equals(role);
    }

    private CollabTaskShare getExisting(Long id) {
        CollabTaskShare po = sharePort.selectById(id);
        if (po == null) {
            throw new MybatisPlusException("分享不存在: id=" + id);
        }
        return po;
    }

    private boolean isExpired(CollabTaskShare po) {
        return po.getExpireTime() != null && po.getExpireTime().isBefore(LocalDateTime.now());
    }

    private OaTaskShareVO toVO(CollabTaskShare po) {
        CollabTask task = po.getTaskId() == null ? null : taskPort.selectById(po.getTaskId());
        return new OaTaskShareVO(po.getId(), po.getTaskId(),
                task == null ? null : task.getTitle(),
                po.getToken(), po.getPermission(), po.getExpireTime(), po.getWatermark(),
                po.getStatus(), po.getViewCount(), po.getCreateBy());
    }
}