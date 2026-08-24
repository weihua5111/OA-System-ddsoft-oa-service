package org.flowengine.workflow.infrastructure.service;

import org.flowengine.workflow.domain.enums.FavoriteStatusEnum;
import org.flowengine.workflow.domain.enums.FavoriteTypeEnum;
import org.flowengine.workflow.domain.enums.SubscribeStatusEnum;
import org.flowengine.workflow.domain.enums.SubscribeTypeEnum;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfFavoriteMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.WfSubscribeMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfFavoritePO;
import org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribePO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * 订阅与收藏基础设施服务
 * 负责订阅和收藏的数据持久化操作，属于 Infrastructure 层。
 * 移动自原 domain.service.SubscriptionDomainService。
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
public class SubscriptionInfraService {

    private static final Logger log = LoggerFactory.getLogger(SubscriptionInfraService.class);

    private final WfSubscribeMapper subscribeMapper;
    private final WfFavoriteMapper favoriteMapper;

    public SubscriptionInfraService(WfSubscribeMapper subscribeMapper,
                                    WfFavoriteMapper favoriteMapper) {
        this.subscribeMapper = subscribeMapper;
        this.favoriteMapper = favoriteMapper;
    }

    public SubscribeResult subscribe(SubscribeTypeEnum subscribeType,
                                     String procKey, String procId, String procName,
                                     String instId, String userId, String userName,
                                     String notifyTypes) {
        log.info("订阅流程: type={}, procKey={}, instId={}, userId={}",
                subscribeType, procKey, instId, userId);

        WfSubscribePO existing = subscribeMapper.selectByUserAndTarget(
                userId,
                subscribeType.getCode(),
                procKey,
                instId,
                SubscribeStatusEnum.ACTIVE.getCode()
        );

        if (existing != null) {
            log.info("用户已订阅: userId={}, procKey={}", userId, procKey);
            return new SubscribeResult(existing.getSubscribeId(), true, "已订阅");
        }

        WfSubscribePO subscribe = new WfSubscribePO();
        subscribe.setSubscribeId(UUID.randomUUID().toString().replace("-", ""));
        subscribe.setSubscribeType(subscribeType.getCode());
        subscribe.setProcKey(procKey);
        subscribe.setProcId(procId);
        subscribe.setProcName(procName);
        subscribe.setInstId(instId);
        subscribe.setUserId(userId);
        subscribe.setUserName(userName);
        subscribe.setStatus(SubscribeStatusEnum.ACTIVE.getCode());
        subscribe.setNotifyTypes(notifyTypes != null ? notifyTypes : "IN_APP");
        subscribe.setSubscribeTime(LocalDateTime.now());
        subscribe.setCreateTime(LocalDateTime.now());
        subscribe.setUpdateTime(LocalDateTime.now());
        subscribe.setDelFlag(0);

        subscribeMapper.insert(subscribe);
        log.info("订阅创建成功: subscribeId={}", subscribe.getSubscribeId());

        return new SubscribeResult(subscribe.getSubscribeId(), true, "订阅成功");
    }

    public boolean unsubscribe(String userId, SubscribeTypeEnum subscribeType,
                               String procKey, String instId) {
        log.info("取消订阅: userId={}, procKey={}, instId={}", userId, procKey, instId);

        WfSubscribePO existing = subscribeMapper.selectByUserAndTarget(
                userId,
                subscribeType.getCode(),
                procKey,
                instId,
                SubscribeStatusEnum.ACTIVE.getCode()
        );

        if (existing == null) {
            log.info("订阅不存在: userId={}, procKey={}", userId, procKey);
            return false;
        }

        existing.setStatus(SubscribeStatusEnum.INACTIVE.getCode());
        existing.setUnsubscribeTime(LocalDateTime.now());
        existing.setUpdateTime(LocalDateTime.now());

        subscribeMapper.updateById(existing);
        log.info("取消订阅成功: subscribeId={}", existing.getSubscribeId());

        return true;
    }

    public List<WfSubscribePO> getUserSubscriptions(String userId, String status) {
        if (status != null && !status.isBlank()) {
            return subscribeMapper.selectByUserIdAndStatus(userId, status);
        }
        return subscribeMapper.selectByUserId(userId);
    }

    public List<WfSubscribePO> getInstanceSubscribers(String instId) {
        return subscribeMapper.selectByInstId(instId, SubscribeStatusEnum.ACTIVE.getCode());
    }

    public List<WfSubscribePO> getProcessSubscribers(String procKey) {
        return subscribeMapper.selectByProcKey(procKey, SubscribeStatusEnum.ACTIVE.getCode());
    }

    public boolean isSubscribed(String userId, SubscribeTypeEnum subscribeType,
                                String procKey, String instId) {
        WfSubscribePO existing = subscribeMapper.selectByUserAndTarget(
                userId,
                subscribeType.getCode(),
                procKey,
                instId,
                SubscribeStatusEnum.ACTIVE.getCode()
        );
        return existing != null;
    }

    public FavoriteResult favorite(FavoriteTypeEnum favoriteType,
                                   String procKey, String procId, String procName,
                                   String instId, String instName,
                                   String userId, String userName,
                                   String folderName) {
        log.info("收藏流程: type={}, procKey={}, instId={}, userId={}",
                favoriteType, procKey, instId, userId);

        WfFavoritePO existing = favoriteMapper.selectByUserAndTarget(
                userId,
                favoriteType.getCode(),
                procKey,
                instId,
                FavoriteStatusEnum.ACTIVE.getCode()
        );

        if (existing != null) {
            log.info("用户已收藏: userId={}, procKey={}", userId, procKey);
            return new FavoriteResult(existing.getFavoriteId(), true, "已收藏");
        }

        WfFavoritePO favorite = new WfFavoritePO();
        favorite.setFavoriteId(UUID.randomUUID().toString().replace("-", ""));
        favorite.setFavoriteType(favoriteType.getCode());
        favorite.setProcKey(procKey);
        favorite.setProcId(procId);
        favorite.setProcName(procName);
        favorite.setInstId(instId);
        favorite.setInstName(instName);
        favorite.setUserId(userId);
        favorite.setUserName(userName);
        favorite.setFolderName(folderName != null ? folderName : "默认收藏夹");
        favorite.setStatus(FavoriteStatusEnum.ACTIVE.getCode());
        favorite.setFavoriteTime(LocalDateTime.now());
        favorite.setCreateTime(LocalDateTime.now());
        favorite.setDelFlag(0);

        favoriteMapper.insert(favorite);
        log.info("收藏创建成功: favoriteId={}", favorite.getFavoriteId());

        return new FavoriteResult(favorite.getFavoriteId(), true, "收藏成功");
    }

    public boolean cancelFavorite(String userId, FavoriteTypeEnum favoriteType,
                                 String procKey, String instId) {
        log.info("取消收藏: userId={}, procKey={}, instId={}", userId, procKey, instId);

        WfFavoritePO existing = favoriteMapper.selectByUserAndTarget(
                userId,
                favoriteType.getCode(),
                procKey,
                instId,
                FavoriteStatusEnum.ACTIVE.getCode()
        );

        if (existing == null) {
            log.info("收藏不存在: userId={}, procKey={}", userId, procKey);
            return false;
        }

        existing.setStatus(FavoriteStatusEnum.REMOVED.getCode());
        existing.setRemoveTime(LocalDateTime.now());

        favoriteMapper.updateById(existing);
        log.info("取消收藏成功: favoriteId={}", existing.getFavoriteId());

        return true;
    }

    public List<WfFavoritePO> getUserFavorites(String userId, String status) {
        if (status != null && !status.isBlank()) {
            return favoriteMapper.selectByUserIdAndStatus(userId, status);
        }
        return favoriteMapper.selectByUserId(userId);
    }

    public List<String> getUserFavoriteFolders(String userId) {
        return favoriteMapper.selectFolderNamesByUserId(userId);
    }

    public List<WfFavoritePO> getUserFavoritesByFolder(String userId, String folderName) {
        return favoriteMapper.selectByUserIdAndFolder(
                userId,
                folderName,
                FavoriteStatusEnum.ACTIVE.getCode()
        );
    }

    public boolean isFavorited(String userId, FavoriteTypeEnum favoriteType,
                              String procKey, String instId) {
        WfFavoritePO existing = favoriteMapper.selectByUserAndTarget(
                userId,
                favoriteType.getCode(),
                procKey,
                instId,
                FavoriteStatusEnum.ACTIVE.getCode()
        );
        return existing != null;
    }

    public record SubscribeResult(
            String subscribeId,
            boolean success,
            String message
    ) {}

    public record FavoriteResult(
            String favoriteId,
            boolean success,
            String message
    ) {}
}
