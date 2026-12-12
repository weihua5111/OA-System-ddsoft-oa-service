package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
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
 *
 * <p>20261213-chenweihua：AD-002 第十一批端口化。InstFavoriteMapper/InstInfoMapper 直连
 * 换成 InstFavoriteRepository/InstInfoRepository 既有端口（复用，不新建），
 * validateFavoriteArgs 校验顺序、异常文案、幂等成功、分页归一与 null 兜底语义逐字不变；
 * 行为由 InstFavoriteApplicationServiceBehaviorLockTest 先行锁定。
 */
@Service
@RequiredArgsConstructor
public class InstFavoriteApplicationService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(InstFavoriteApplicationService.class);

    private final InstFavoriteRepository instFavoriteRepository;
    private final InstInfoRepository instInfoRepository;

    /**
     * 收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public void favorite(String userId, String procInstId) {
        log.info("收藏流程实例: userId={}, procInstId={}", userId, procInstId);
        validateFavoriteArgs(userId, procInstId);

        InstInfo instInfo = instInfoRepository.findByInstId(procInstId).orElse(null);
        if (instInfo == null) {
            throw new WorkflowBusinessException("流程实例不存在: " + procInstId);
        }

        boolean exists = instFavoriteRepository.existsByUserAndInst(userId, procInstId);
        if (exists) {
            // 与旧端兼容：重复收藏按幂等成功处理，避免前端重复点击被误判失败。
            return;
        }

        InstFavorite favorite = InstFavorite.builder()
                .userId(userId)
                .instId(procInstId)
                .createTime(LocalDateTime.now())
                .build();
        instFavoriteRepository.save(favorite);
    }

    /**
     * 取消收藏
     */
    @Transactional(rollbackFor = Exception.class)
    public void cancelFavorite(String userId, String procInstId) {
        log.info("取消收藏: userId={}, procInstId={}", userId, procInstId);
        validateFavoriteArgs(userId, procInstId);
        instFavoriteRepository.deleteByUserAndInst(userId, procInstId);
    }

    /**
     * 检查是否已收藏
     */
    public boolean isFavorite(String userId, String procInstId) {
        validateFavoriteArgs(userId, procInstId);
        return instFavoriteRepository.existsByUserAndInst(userId, procInstId);
    }

    /**
     * 获取收藏数量
     */
    public long getFavoriteCount(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new WorkflowBusinessException("用户ID不能为空");
        }
        return instFavoriteRepository.countByUser(userId);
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
        List<String> instIds = instFavoriteRepository.selectInstIdsByUser(userId, safePageSize, offset);
        if (instIds == null || instIds.isEmpty()) {
            return List.of();
        }

        // 批量取回实例，替代循环内逐个 selectByInstId（原本 N 次查询）。
        // 结果顺序由 selectInstIdsByUser 的收藏顺序决定，而 IN 查询不保证顺序，
        // 因此先建索引再按 instIds 原序回填，保证列表顺序和空值跳过行为都不变。
        // 开发时间：2026-10-05
        // 作者：chenweihua
        List<InstInfo> instInfos = BatchQueryUtil.queryInBatches(
                instIds, BatchQueryUtil.DEFAULT_BATCH_SIZE, instInfoRepository::findByInstIds);
        Map<String, InstInfo> instMap = new HashMap<>(Math.max(16, instInfos.size() * 2));
        for (InstInfo po : instInfos) {
            instMap.putIfAbsent(po.getInstId(), po);
        }

        List<InstInfoVO> result = new ArrayList<>();
        for (String instId : instIds) {
            InstInfo instInfo = instMap.get(instId);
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
            // 20261213-chenweihua：AD-002 第十一批端口化。InstInfoRepositoryAdapter.toDomain
            // 已补齐 updateTime 映射（#6），改用字段集与旧 PO→VO 逐字对应的 Full 版映射，
            // 差分=0 由 InstInfoVoFullMappingEquivalenceTest 钉死。
            result.add(WorkflowPOConverter.INSTANCE.toInstInfoVOFromInstInfoFull(instInfo));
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
