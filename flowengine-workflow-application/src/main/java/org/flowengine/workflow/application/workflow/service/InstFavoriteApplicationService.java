package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.InstInfoMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstFavoritePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.InstInfoPO;
import org.flowengine.workflow.application.workflow.util.BatchQueryUtil;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程实例收藏应用服务
 */
@Service
@RequiredArgsConstructor
public class InstFavoriteApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(InstFavoriteApplicationService.class);

    private final InstFavoriteMapper instFavoriteMapper;
    private final InstInfoMapper instInfoMapper;

    /**
     * 收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public void favorite(String userId, String procInstId) {
        log.info("收藏流程实例: userId={}, procInstId={}", userId, procInstId);
        validateFavoriteArgs(userId, procInstId);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(procInstId);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在: " + procInstId);
        }

        int exists = instFavoriteMapper.existsByUserAndInst(userId, procInstId);
        if (exists > 0) {
            // 与旧端兼容：重复收藏按幂等成功处理，避免前端重复点击被误判失败。
            return;
        }

        InstFavoritePO favorite = new InstFavoritePO();
        favorite.setUserId(userId);
        favorite.setInstId(procInstId);
        favorite.setCreateTime(LocalDateTime.now());
        instFavoriteMapper.insert(favorite);
    }

    /**
     * 取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelFavorite(String userId, String procInstId) {
        log.info("取消收藏: userId={}, procInstId={}", userId, procInstId);
        validateFavoriteArgs(userId, procInstId);
        instFavoriteMapper.deleteByUserAndInst(userId, procInstId);
    }

    /**
     * 检查是否已收藏
     */
    public boolean isFavorite(String userId, String procInstId) {
        validateFavoriteArgs(userId, procInstId);
        return instFavoriteMapper.existsByUserAndInst(userId, procInstId) > 0;
    }

    /**
     * 获取收藏数量
     */
    public long getFavoriteCount(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }
        return instFavoriteMapper.countByUser(userId);
    }

    /**
     * 获取收藏列表
     */
    public List<InstInfoVO> getFavoriteList(String userId, String keyword, int pageNum, int pageSize) {
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }
        int safePageNum = Math.max(pageNum, 1);
        int safePageSize = pageSize <= 0 ? 20 : pageSize;

        int offset = (safePageNum - 1) * safePageSize;
        List<String> instIds = instFavoriteMapper.selectInstIdsByUser(userId, safePageSize, offset);
        if (instIds == null || instIds.isEmpty()) {
            return List.of();
        }

        // 批量取回实例，替代循环内逐个 selectByInstId（原本 N 次查询）。
        // 结果顺序由 selectInstIdsByUser 的收藏顺序决定，而 IN 查询不保证顺序，
        // 因此先建索引再按 instIds 原序回填，保证列表顺序和空值跳过行为都不变。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<InstInfoPO> instInfos = BatchQueryUtil.queryInBatches(
                instIds, BatchQueryUtil.DEFAULT_BATCH_SIZE, instInfoMapper::selectByInstIds);
        Map<String, InstInfoPO> instMap = new HashMap<>(Math.max(16, instInfos.size() * 2));
        for (InstInfoPO po : instInfos) {
            instMap.putIfAbsent(po.getInstId(), po);
        }

        List<InstInfoVO> result = new ArrayList<>();
        for (String instId : instIds) {
            InstInfoPO instInfo = instMap.get(instId);
            if (instInfo == null) {
                continue;
            }
            if (keyword != null && !keyword.isBlank()) {
                String name = instInfo.getName() == null ? "" : instInfo.getName();
                String sn = instInfo.getSn() == null ? "" : instInfo.getSn();
                if (!name.contains(keyword) && !sn.contains(keyword)) {
                    continue;
                }
            }
            result.add(WorkflowPOConverter.INSTANCE.toInstInfoVO(instInfo));
        }
        return result;
    }

    private void validateFavoriteArgs(String userId, String procInstId) {
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }
        if (procInstId == null || procInstId.isBlank()) {
            throw new WorkflowBusinessException("流程实例ID不能为空");
        }
    }
}
