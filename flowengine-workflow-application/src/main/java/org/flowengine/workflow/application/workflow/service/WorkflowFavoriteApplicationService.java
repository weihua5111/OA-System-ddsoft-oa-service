package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.FavoriteProcessDTO;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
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
 * 提供流程实例收藏功能，用户可以将流程实例收藏到个人收藏夹
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class WorkflowFavoriteApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowFavoriteApplicationService.class);

    private final InstFavoriteMapper instFavoriteMapper;
    private final InstInfoMapper instInfoMapper;
    private final FlowableEngineService flowableEngineService;

    /**
     * 收藏流程实例
     * 对应前端 /process/favoriteProcess
     *
     * @param dto 收藏请求
     * @param userId 用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void favorite(FavoriteProcessDTO dto, String userId) {
        log.info("收藏流程实例: instId={}, userId={}", dto.getInstId(), userId);

        InstInfoPO instInfo = instInfoMapper.selectByInstId(dto.getInstId());
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在: " + dto.getInstId());
        }

        int exists = instFavoriteMapper.existsByUserAndInst(userId, dto.getInstId());
        if (exists > 0) {
            log.info("已收藏，跳过: instId={}, userId={}", dto.getInstId(), userId);
            return;
        }

        InstFavoritePO favorite = new InstFavoritePO();
        favorite.setUserId(userId);
        favorite.setInstId(dto.getInstId());
        favorite.setCreateTime(LocalDateTime.now());
        instFavoriteMapper.insert(favorite);

        log.info("收藏成功: instId={}, userId={}", dto.getInstId(), userId);
    }

    /**
     * 取消收藏流程实例
     * 对应前端 /process/cancelFavoriteProcess
     *
     * @param instId 流程实例ID
     * @param userId 用户ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelFavorite(String instId, String userId) {
        log.info("取消收藏: instId={}, userId={}", instId, userId);
        int result = instFavoriteMapper.deleteByUserAndInst(userId, instId);
        log.info("取消收藏结果: result={}", result);
    }

    /**
     * 检查是否已收藏
     */
    public boolean isFavorite(String userId, String instId) {
        return instFavoriteMapper.existsByUserAndInst(userId, instId) > 0;
    }

    /**
     * 获取收藏数量
     */
    public int getFavoriteCount(String userId) {
        return instFavoriteMapper.countByUser(userId);
    }

    /**
     * 获取收藏的流程实例列表
     *
     * @param userId 用户ID
     * @param keyword 关键词（可选）
     * @param pageNum 页码
     * @param pageSize 每页数量
     * @return 收藏的流程实例列表
     */
    public List<InstInfoVO> getFavoriteList(String userId, String keyword, int pageNum, int pageSize) {
        log.info("获取收藏列表: userId={}, keyword={}, pageNum={}, pageSize={}", userId, keyword, pageNum, pageSize);

        int offset = (pageNum - 1) * pageSize;
        List<String> instIds = instFavoriteMapper.selectInstIdsByUser(userId, pageSize, offset);

        if (instIds == null || instIds.isEmpty()) {
            return List.of();
        }

        // 批量取回实例，替代循环内逐个 selectByInstId（原本 N 次查询）。
        // IN 查询不保证顺序，按收藏顺序回填见下方索引查找。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<InstInfoPO> instInfos = BatchQueryUtil.queryInBatches(
                instIds, BatchQueryUtil.DEFAULT_BATCH_SIZE, instInfoMapper::selectByInstIds);
        Map<String, InstInfoPO> instMap = new HashMap<>(Math.max(16, instInfos.size() * 2));
        for (InstInfoPO po : instInfos) {
            instMap.putIfAbsent(po.getInstId(), po);
        }

        List<InstInfoVO> favorites = new ArrayList<>();
        for (String instId : instIds) {
            InstInfoPO instInfo = instMap.get(instId);
            if (instInfo != null) {
                if (keyword == null || keyword.isBlank()
                        || instInfo.getName() != null && instInfo.getName().contains(keyword)
                        || instInfo.getSn() != null && instInfo.getSn().contains(keyword)) {
                    favorites.add(WorkflowPOConverter.INSTANCE.toInstInfoVO(instInfo));
                }
            }
        }

        return favorites;
    }
}
