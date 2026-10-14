package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.workflow.dto.FavoriteRequest;
import org.flowengine.workflow.application.workflow.dto.FavoriteResult;
import org.flowengine.workflow.application.workflow.dto.SubscribeRequest;
import org.flowengine.workflow.application.workflow.dto.SubscribeResult;
import org.flowengine.workflow.application.workflow.vo.FavoriteVO;
import org.flowengine.workflow.application.workflow.vo.SubscribeVO;
import org.flowengine.workflow.domain.enums.FavoriteTypeEnum;
import org.flowengine.workflow.domain.enums.SubscribeTypeEnum;
import org.flowengine.workflow.domain.gateway.SubscriptionGateway;
import org.flowengine.workflow.domain.model.instance.InstInfo;
import org.flowengine.workflow.domain.model.subscription.FavoriteOutcome;
import org.flowengine.workflow.domain.model.subscription.SubscribeOutcome;
import org.flowengine.workflow.domain.model.subscription.WfFavorite;
import org.flowengine.workflow.domain.model.subscription.WfSubscribe;
import org.flowengine.workflow.domain.repository.InstInfoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 订阅与收藏应用服务- 负责订阅和收藏业务流编排 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class SubscriptionApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(SubscriptionApplicationService.class);

    private final SubscriptionGateway subscriptionGateway;
    private final InstInfoRepository instInfoRepository;

    // ==================== 订阅相关 ====================

    /**
     * 订阅流程 - 兼容时报接口 /process/flowSubscribe
     *
     * @param request 订阅请求
     * @param userId 用户ID
     * @param userName 用户昵称
     * @return 订阅结果
     */
    @Transactional(rollbackFor = Exception.class)
    public SubscribeResult subscribe(SubscribeRequest request, String userId, String userName) {
        log.info("订阅流程: type={}, procKey={}, instId={}, userId={}",
                request.getSubscribeType(), request.getProcKey(), request.getInstId(), userId);

        // 解析订阅类型
        SubscribeTypeEnum subscribeType = SubscribeTypeEnum.getByCode(request.getSubscribeType());

        // 获取流程信息
        String procId = null;
        String procName = null;

        if (request.getInstId() != null && !request.getInstId().isBlank()) {
            InstInfo instInfo = instInfoRepository.findByInstId(request.getInstId()).orElse(null);
            if (instInfo != null) {
                procId = instInfo.getProcId();
                procName = instInfo.getProcessName();
                // 如果没有指定procKey，从实例获取
                if (request.getProcKey() == null || request.getProcKey().isBlank()) {
                    // procKey从实例信息获取
                }
            }
        } else if (request.getProcKey() != null && !request.getProcKey().isBlank()) {
            InstInfo procInfo = instInfoRepository.findOneByProcKey(request.getProcKey()).orElse(null);
            if (procInfo != null) {
                procId = procInfo.getProcId();
                procName = procInfo.getProcessName();
            }
        }

        // 调用领域服务订阅
        SubscribeOutcome result = subscriptionGateway.subscribe(
                subscribeType,
                request.getProcKey(),
                procId,
                procName,
                request.getInstId(),
                userId,
                userName,
                request.getNotifyTypes()
        );

        return new SubscribeResult(
                result.subscribeId(),
                result.success(),
                result.message()
        );
    }

    /**
     * 取消订阅
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean unsubscribe(String subscribeType, String procKey, String instId, String userId) {
        SubscribeTypeEnum type = SubscribeTypeEnum.getByCode(subscribeType);
        return subscriptionGateway.unsubscribe(userId, type, procKey, instId);
    }

    /**
     * 获取用户的订阅列表
     */
    public List<SubscribeVO> getUserSubscriptions(String userId, String status) {
        return subscriptionGateway.getUserSubscriptions(userId, status).stream()
                .map(this::toSubscribeVO)
                .toList();
    }

    /**
     * 检查用户是否已订阅
     */
    public boolean isSubscribed(String userId, String subscribeType, String procKey, String instId) {
        SubscribeTypeEnum type = SubscribeTypeEnum.getByCode(subscribeType);
        return subscriptionGateway.isSubscribed(userId, type, procKey, instId);
    }

    // ==================== 收藏相关 ====================

    /**
     * 收藏流程实例 - 兼容时报接口 /process/favoriteProcess
     *
     * @param request 收藏请求
     * @param userId 用户ID
     * @param userName 用户昵称
     * @return 收藏结果
     */
    @Transactional(rollbackFor = Exception.class)
    public FavoriteResult favoriteProcess(FavoriteRequest request, String userId, String userName) {
        log.info("收藏流程实例: procKey={}, instId={}, userId={}",
                request.getProcKey(), request.getInstId(), userId);

        // 解析收藏类型
        FavoriteTypeEnum favoriteType = FavoriteTypeEnum.getByCode(request.getFavoriteType());

        // 获取流程信息
        String procId = null;
        String procName = null;
        String instName = null;

        if (request.getInstId() != null && !request.getInstId().isBlank()) {
            InstInfo instInfo = instInfoRepository.findByInstId(request.getInstId()).orElse(null);
            if (instInfo != null) {
                procId = instInfo.getProcId();
                procName = instInfo.getProcessName();
                instName = instInfo.getName();
            }
        } else if (request.getProcKey() != null && !request.getProcKey().isBlank()) {
            InstInfo procInfo = instInfoRepository.findOneByProcKey(request.getProcKey()).orElse(null);
            if (procInfo != null) {
                procId = procInfo.getProcId();
                procName = procInfo.getProcessName();
            }
        }

        // 调用领域服务收藏
        FavoriteOutcome result = subscriptionGateway.favorite(
                favoriteType,
                request.getProcKey(),
                procId,
                procName,
                request.getInstId(),
                instName,
                userId,
                userName,
                request.getFolderName()
        );

        return new FavoriteResult(
                result.favoriteId(),
                result.success(),
                result.message()
        );
    }

    /**
     * 取消收藏 - 兼容时报接口 /process/cancelFavoriteProcess
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelFavoriteProcess(String favoriteType, String procKey, String instId, String userId) {
        log.info("取消收藏: procKey={}, instId={}, userId={}", procKey, instId, userId);
        FavoriteTypeEnum type = FavoriteTypeEnum.getByCode(favoriteType);
        return subscriptionGateway.cancelFavorite(userId, type, procKey, instId);
    }

    /**
     * 获取用户的收藏列表
     */
    public List<FavoriteVO> getUserFavorites(String userId, String status) {
        return subscriptionGateway.getUserFavorites(userId, status).stream()
                .map(this::toFavoriteVO)
                .toList();
    }

    /**
     * 获取用户收藏夹列表
     */
    public List<String> getUserFavoriteFolders(String userId) {
        return subscriptionGateway.getUserFavoriteFolders(userId);
    }

    /**
     * 检查用户是否已收藏
     */
    public boolean isFavorited(String userId, String favoriteType, String procKey, String instId) {
        FavoriteTypeEnum type = FavoriteTypeEnum.getByCode(favoriteType);
        return subscriptionGateway.isFavorited(userId, type, procKey, instId);
    }

    // ==================== 领域模型 → VO（20261014-A0-2 第 6 批，复刻原 PO→VO 映射） ====================

    /**
     * 订阅领域模型转 VO（映射口径与迁移前 WorkflowPOConverter.toSubscribeVO 逐字一致：
     * subscribeUserId←userId、subscribeUserName←userName，其余同名字段直映）。
     */
    private SubscribeVO toSubscribeVO(WfSubscribe subscribe) {
        if (subscribe == null) {
            return null;
        }
        SubscribeVO vo = new SubscribeVO();
        vo.setId(subscribe.getId());
        vo.setSubscribeId(subscribe.getSubscribeId());
        vo.setSubscribeType(subscribe.getSubscribeType());
        vo.setSubscribeUserId(subscribe.getUserId());
        vo.setSubscribeUserName(subscribe.getUserName());
        vo.setProcKey(subscribe.getProcKey());
        vo.setProcName(subscribe.getProcName());
        vo.setInstId(subscribe.getInstId());
        vo.setStatus(subscribe.getStatus());
        vo.setSubscribeTime(subscribe.getSubscribeTime());
        vo.setCreateTime(subscribe.getCreateTime());
        vo.setUpdateTime(subscribe.getUpdateTime());
        vo.setDelFlag(subscribe.getDelFlag());
        return vo;
    }

    /**
     * 收藏领域模型转 VO（映射口径与迁移前 WorkflowPOConverter.toFavoriteVO 逐字一致：
     * favoriteUserId←userId、favoriteUserName←userName、updateTime←removeTime，
     * sortOrder 无数据源保持 null）。
     */
    private FavoriteVO toFavoriteVO(WfFavorite favorite) {
        if (favorite == null) {
            return null;
        }
        FavoriteVO vo = new FavoriteVO();
        vo.setId(favorite.getId());
        vo.setFavoriteId(favorite.getFavoriteId());
        vo.setFavoriteType(favorite.getFavoriteType());
        vo.setFavoriteUserId(favorite.getUserId());
        vo.setFavoriteUserName(favorite.getUserName());
        vo.setProcKey(favorite.getProcKey());
        vo.setProcName(favorite.getProcName());
        vo.setInstId(favorite.getInstId());
        vo.setFolderName(favorite.getFolderName());
        vo.setStatus(favorite.getStatus());
        vo.setFavoriteTime(favorite.getFavoriteTime());
        vo.setCreateTime(favorite.getCreateTime());
        vo.setUpdateTime(favorite.getRemoveTime());
        vo.setDelFlag(favorite.getDelFlag());
        return vo;
    }
}
