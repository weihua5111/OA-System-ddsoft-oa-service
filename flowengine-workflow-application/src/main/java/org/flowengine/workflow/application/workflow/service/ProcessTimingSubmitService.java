package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.InstTimingSubmitVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstTimingSubmitMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstTimingSubmitPO;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 定时提交服务
 * 职责：流程定时提交的管理功能
 * 开发时间：2026-09-05
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含定时提交查询和管理，用于流程定时提交功能，不适合简单的Repository端口抽象")
public class ProcessTimingSubmitService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessTimingSubmitService.class);
    private static final String TIMING_SUBMIT_KEY = "flowengine:timing:submit:";

    private final InstTimingSubmitMapper instTimingSubmitMapper;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 删除定时提交
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean deleteInstTimingSubmit(String instId, String me) {
        log.info("删除定时提交: instId={}, me={}", instId, me);

        if (instId == null || instId.isBlank()) {
            throw new IllegalArgumentException("流程实例ID不能为空");
        }

        String redisKey = TIMING_SUBMIT_KEY + instId;
        Boolean redisDeleted = redisTemplate.delete(redisKey);
        log.debug("[定时提交] 删除Redis缓存: key={}, success={}", redisKey, redisDeleted);

        int dbDeleted = instTimingSubmitMapper.deleteByInstId(instId);
        log.debug("[定时提交] 删除数据库记录: instId={}, count={}", instId, dbDeleted);

        int cancelled = instTimingSubmitMapper.cancelByInstId(instId);
        log.debug("[定时提交] 取消待执行任务: instId={}, count={}", instId, cancelled);

        // 兼容旧端删除语义：缓存或数据库任一层删除/取消成功即视为成功，双0时按"记录不存在"失败处理。
        boolean success = Boolean.TRUE.equals(redisDeleted) || dbDeleted > 0 || cancelled > 0;
        if (!success) {
            throw new IllegalStateException("未找到可删除的定时提交记录");
        }

        log.info("[定时提交] 删除定时提交成功: instId={}, redisDeleted={}, dbDeleted={}, cancelled={}",
                instId, redisDeleted, dbDeleted, cancelled);
        return true;
    }

    /**
     * 查询定时提交记录
     */
    public List<InstTimingSubmitVO> getTimingSubmitByInstId(String instId) {
        log.info("查询定时提交记录: instId={}", instId);

        try {
            List<InstTimingSubmitPO> poList = instTimingSubmitMapper.selectByInstId(instId);
            return WorkflowPOConverter.INSTANCE.toInstTimingSubmitVOList(poList);
        } catch (Exception e) {
            log.error("查询定时提交记录异常: instId={}", instId, e);
            return List.of();
        }
    }

    /**
     * 获取待执行的定时提交列表
     */
    public List<InstTimingSubmitVO> getPendingTimingSubmitList() {
        log.info("获取待执行的定时提交列表");

        try {
            List<InstTimingSubmitPO> poList = instTimingSubmitMapper.selectPendingSubmit();
            return WorkflowPOConverter.INSTANCE.toInstTimingSubmitVOList(poList);
        } catch (Exception e) {
            log.error("获取待执行定时提交列表异常", e);
            return List.of();
        }
    }
}