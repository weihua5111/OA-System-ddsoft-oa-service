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

    /**
     * 收藏流程实例
     * 
     * @param instId 流程实例ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void favorite(String instId) {
        log.info("收藏流程实例: instId={}", instId);
        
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
