package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.dto.FavoriteProcessDTO;
import org.flowengine.workflow.application.workflow.vo.InstInfoVO;
import org.flowengine.workflow.domain.model.instance.InstFavorite;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.repository.InstFavoriteRepository;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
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
 * <p>20261213-chenweihua：AD-002 第十一批端口化。InstFavoriteMapper/InstInfoMapper 直连
 * 换成 InstFavoriteRepository/InstInfoRepository 既有端口（复用，不新建），
 * 校验顺序、异常文案、幂等跳过、分页口径与日志逐字不变；
 * 行为由 WorkflowFavoriteApplicationServiceBehaviorLockTest 先行锁定。
 */
@Service
@RequiredArgsConstructor
public class WorkflowFavoriteApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(WorkflowFavoriteApplicationService.class);

    private final InstFavoriteRepository instFavoriteRepository;
    private final InstInfoRepository instInfoRepository;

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

        InstInfo instInfo = instInfoRepository.findByInstId(dto.getInstId()).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在: " + dto.getInstId());
        }

        boolean exists = instFavoriteRepository.existsByUserAndInst(userId, dto.getInstId());
        if (exists) {
            log.info("已收藏，跳过: instId={}, userId={}", dto.getInstId(), userId);
            return;
        }

        InstFavorite favorite = InstFavorite.builder()
                .userId(userId)
                .instId(dto.getInstId())
                .createTime(LocalDateTime.now())
                .build();
        instFavoriteRepository.save(favorite);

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
        int result = instFavoriteRepository.deleteByUserAndInst(userId, instId);
        log.info("取消收藏结果: result={}", result);
    }

    /**
     * 检查是否已收藏
     */
    public boolean isFavorite(String userId, String instId) {
        return instFavoriteRepository.existsByUserAndInst(userId, instId);
    }

    /**
     * 获取收藏数量
     */
    public int getFavoriteCount(String userId) {
        return instFavoriteRepository.countByUser(userId);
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
        List<String> instIds = instFavoriteRepository.selectInstIdsByUser(userId, pageSize, offset);

        if (instIds == null || instIds.isEmpty()) {
            return List.of();
        }

        // 批量取回实例，替代循环内逐个 selectByInstId（原本 N 次查询）。
        // IN 查询不保证顺序，按收藏顺序回填见下方索引查找。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<InstInfo> instInfos = BatchQueryUtil.queryInBatches(
                instIds, BatchQueryUtil.DEFAULT_BATCH_SIZE, instInfoRepository::findByInstIds);
        Map<String, InstInfo> instMap = new HashMap<>(Math.max(16, instInfos.size() * 2));
        for (InstInfo po : instInfos) {
            instMap.putIfAbsent(po.getInstId(), po);
        }

        List<InstInfoVO> favorites = new ArrayList<>();
        for (String instId : instIds) {
            InstInfo instInfo = instMap.get(instId);
            if (instInfo != null) {
                if (keyword == null || keyword.isBlank()
                        || instInfo.getName() != null && instInfo.getName().contains(keyword)
                        || instInfo.getSn() != null && instInfo.getSn().contains(keyword)) {
                    // 20261213-chenweihua：AD-002 第十一批端口化。InstInfoRepositoryAdapter.toDomain
                    // 已补齐 updateTime 映射（#6），改用字段集与旧 PO→VO 逐字对应的 Full 版映射，
                    // 差分=0 由 InstInfoVoFullMappingEquivalenceTest 钉死。
                    favorites.add(WorkflowPOConverter.INSTANCE.toInstInfoVOFromInstInfoFull(instInfo));
                }
            }
        }

        return favorites;
    }
}
