package org.flowengine.workflow.application.workflow.service;

import cn.dev33.satoken.stp.StpUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.model.instance.ProcessInstance;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.ProcessInstanceRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * 流程实例收藏服务
 * 负责流程实例的收藏管理
 * 
 * 开发时间：2026-09-05
 * 作者：陈伟华
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ProcessInstanceFavoriteService {

    private final InstFavoriteRepository instFavoriteRepository;
    private final ProcessInstanceRepository processInstanceRepository;
    private final ProcessOperateLogService processOperateLogService;

    // 20261018-chenweihua：收藏必须先过参与人校验，否则「收藏」就是一个绕过读权限的旁路。
    // 见 favorite() 注释。
    private final ProcessInstanceAccessGuard accessGuard;

    /**
     * 收藏流程实例
     *
     * <p>20261018-chenweihua 补归属校验。本方法原先只确认「实例存在」，任何登录用户都能对
     * 任意 {@code instId} 建收藏；而 {@code GET /workflow/process/instance/favorites}
     * 会把该用户收藏的实例逐条 {@code selectByInstIds} 取回完整 {@code InstInfoVO} 返回。
     * 两者一拼就是一条完整的读越权通道——先 POST 收藏、再 GET 列表，即可读到本该被
     * {@code ProcessInstanceAccessGuard} 拦下的实例，且完全不需要知道该实例是否属于自己。</p>
     *
     * <p>用 {@code assertReadableWithSession}（无会话即拒绝）而不是 {@code assertReadable}
     * （无会话放行）：收藏是纯用户侧交互，没有 legacy 集成链路依赖它。</p>
     *
     * @param instId 流程实例ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void favorite(String instId) {
        log.info("收藏流程实例: instId={}", instId);

        accessGuard.assertReadableWithSession(instId);

        String userId = getCurrentUserId();
        boolean exists = instFavoriteRepository.existsByUserAndInst(userId, instId);
        
        if (exists) {
            log.info("已收藏，跳过: instId={}, userId={}", instId, userId);
            return;
        }
        
        // 检查流程实例是否存在
        processInstanceRepository.findById(instId)
                .orElseThrow(() -> new WorkflowBusinessException("流程实例不存在 " + instId));
        
        InstFavorite instFavorite = InstFavorite.builder()
                .userId(userId)
                .instId(instId)
                .createTime(LocalDateTime.now())
                .build();
        instFavoriteRepository.save(instFavorite);
        
        log.info("收藏成功: instId={}, userId={}", instId, userId);

        // 记录操作日志
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "FAVORITE",
                    userId, userId,
                    "收藏流程",
                    null, null, null, "{}");
        } catch (Exception e) {
            log.warn("记录操作日志失败: instId={}, error={}", instId, e.getMessage());
        }
    }

    /**
     * 取消收藏流程实例
     * 
     * @param instId 流程实例ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelFavorite(String instId) {
        log.info("取消收藏流程实例: instId={}", instId);
        
        String userId = getCurrentUserId();
        instFavoriteRepository.delete(userId, instId);

        // 记录操作日志
        try {
            processOperateLogService.addInstOperateLog(
                    instId, null, null,
                    "CANCEL_FAVORITE",
                    userId, userId,
                    "取消收藏",
                    null, null, null, "{}");
        } catch (Exception e) {
            log.warn("记录操作日志失败: instId={}, error={}", instId, e.getMessage());
        }
    }

    /**
     * 判断流程实例是否已收藏
     * 
     * @param instId 流程实例ID
     * @return 已收藏返回 true，否则返回 false
     */
    public boolean isFavorited(String instId) {
        String userId = getCurrentUserId();
        return instFavoriteRepository.existsByUserAndInst(userId, instId);
    }

    /**
     * 获取当前用户ID
     * 
     * @return 用户ID
     */
    private String getCurrentUserId() {
        try {
            return StpUtil.getLoginIdAsString();
        } catch (Exception e) {
            log.warn("获取当前用户ID失败: {}", e.getMessage());
            return null;
        }
    }
}
