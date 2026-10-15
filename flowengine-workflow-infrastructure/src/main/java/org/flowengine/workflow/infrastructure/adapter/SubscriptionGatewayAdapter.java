package org.flowengine.workflow.infrastructure.adapter;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.domain.enums.FavoriteTypeEnum;
import org.flowengine.workflow.domain.enums.SubscribeTypeEnum;
import org.flowengine.workflow.domain.gateway.SubscriptionGateway;
import org.flowengine.workflow.domain.model.subscription.FavoriteOutcome;
import org.flowengine.workflow.domain.model.subscription.SubscribeOutcome;
import org.flowengine.workflow.domain.model.subscription.WfFavorite;
import org.flowengine.workflow.domain.model.subscription.WfSubscribe;
import org.flowengine.workflow.infrastructure.service.SubscriptionInfraService;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link SubscriptionGateway} 的 infrastructure 实现（薄委托）。
 *
 * <p>把领域端口转接到 {@link SubscriptionInfraService}（订阅/收藏持久化门面，
 * 内部走 WfSubscribeMapper / WfFavoriteMapper）。本类只做三件事：
 * <ol>
 *   <li><b>参数原样转交</b>：不判空、不 trim、不兜底替换；</li>
 *   <li><b>类型收敛</b>：基础设施的 PO / 内部 record 在本类内转换为领域模型与领域 record，
 *       PO 与 infrastructure 内部类型不外泄到 domain/application；</li>
 *   <li><b>不吞异常</b>：基础设施抛什么就往上抛什么。</li>
 * </ol>
 * 本类刻意不加 {@code @Primary}：按接口类型注入即可被 Spring 唯一匹配。
 *
 * @author chenweihua
 * @since JDK 25
 */
@Component
@RequiredArgsConstructor
public class SubscriptionGatewayAdapter implements SubscriptionGateway {

    private final SubscriptionInfraService subscriptionInfraService;

    @Override
    public SubscribeOutcome subscribe(SubscribeTypeEnum subscribeType,
                                      String procKey, String procId, String procName,
                                      String instId, String userId, String userName,
                                      String notifyTypes) {
        SubscriptionInfraService.SubscribeResult result = subscriptionInfraService.subscribe(
                subscribeType, procKey, procId, procName, instId, userId, userName, notifyTypes);
        return new SubscribeOutcome(result.subscribeId(), result.success(), result.message());
    }

    @Override
    public boolean unsubscribe(String userId, SubscribeTypeEnum subscribeType,
                               String procKey, String instId) {
        return subscriptionInfraService.unsubscribe(userId, subscribeType, procKey, instId);
    }

    @Override
    public List<WfSubscribe> getUserSubscriptions(String userId, String status) {
        return toWfSubscribeList(subscriptionInfraService.getUserSubscriptions(userId, status));
    }

    @Override
    public boolean isSubscribed(String userId, SubscribeTypeEnum subscribeType,
                                String procKey, String instId) {
        return subscriptionInfraService.isSubscribed(userId, subscribeType, procKey, instId);
    }

    @Override
    public FavoriteOutcome favorite(FavoriteTypeEnum favoriteType,
                                    String procKey, String procId, String procName,
                                    String instId, String instName,
                                    String userId, String userName,
                                    String folderName) {
        SubscriptionInfraService.FavoriteResult result = subscriptionInfraService.favorite(
                favoriteType, procKey, procId, procName, instId, instName, userId, userName, folderName);
        return new FavoriteOutcome(result.favoriteId(), result.success(), result.message());
    }

    @Override
    public boolean cancelFavorite(String userId, FavoriteTypeEnum favoriteType,
                                  String procKey, String instId) {
        return subscriptionInfraService.cancelFavorite(userId, favoriteType, procKey, instId);
    }

    @Override
    public List<WfFavorite> getUserFavorites(String userId, String status) {
        return toWfFavoriteList(subscriptionInfraService.getUserFavorites(userId, status));
    }

    @Override
    public List<String> getUserFavoriteFolders(String userId) {
        return subscriptionInfraService.getUserFavoriteFolders(userId);
    }

    @Override
    public boolean isFavorited(String userId, FavoriteTypeEnum favoriteType,
                               String procKey, String instId) {
        return subscriptionInfraService.isFavorited(userId, favoriteType, procKey, instId);
    }

    /**
     * 按业务键查询单条订阅。
     * <p>status 由调用方决定：传 null 时不做状态过滤（旧端 /use/getSubscription 要能读回 INACTIVE）。
     * 沿用 Mapper 的查询口径，不在此处补 ACTIVE 默认值。
     */
    @Override
    public WfSubscribe findSubscribe(String userId, SubscribeTypeEnum subscribeType,
                                     String procKey, String instId, String status) {
        return toWfSubscribe(subscriptionInfraService.findSubscribe(
                userId, subscribeType, procKey, instId, status));
    }

    /**
     * 按订阅ID查询订阅。
     */
    @Override
    public WfSubscribe findSubscribeById(String subscribeId) {
        return toWfSubscribe(subscriptionInfraService.findSubscribeById(subscribeId));
    }

    /**
     * 按订阅ID取消订阅（定向列更新，不整行快照覆盖）。
     */
    @Override
    public int cancelSubscribeById(String subscribeId) {
        return subscriptionInfraService.cancelSubscribeById(subscribeId);
    }

    // ==================== PO → 领域模型（手写逐字段，禁反射/BeanUtils） ====================

    private static List<WfSubscribe> toWfSubscribeList(List<org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribePO> poList) {
        if (poList == null) {
            return Collections.emptyList();
        }
        return poList.stream()
                .map(SubscriptionGatewayAdapter::toWfSubscribe)
                .collect(Collectors.toList());
    }

    private static WfSubscribe toWfSubscribe(org.flowengine.workflow.infrastructure.workflow.persistence.WfSubscribePO po) {
        WfSubscribe domain = new WfSubscribe();
        domain.setId(po.getId());
        domain.setSubscribeId(po.getSubscribeId());
        domain.setSubscribeType(po.getSubscribeType());
        domain.setProcKey(po.getProcKey());
        domain.setProcId(po.getProcId());
        domain.setProcName(po.getProcName());
        domain.setInstId(po.getInstId());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setStatus(po.getStatus());
        domain.setNotifyTypes(po.getNotifyTypes());
        domain.setSubscribeTime(po.getSubscribeTime());
        domain.setUnsubscribeTime(po.getUnsubscribeTime());
        domain.setCreateTime(po.getCreateTime());
        domain.setUpdateTime(po.getUpdateTime());
        domain.setTenantId(po.getTenantId());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }

    private static List<WfFavorite> toWfFavoriteList(List<org.flowengine.workflow.infrastructure.workflow.persistence.WfFavoritePO> poList) {
        if (poList == null) {
            return Collections.emptyList();
        }
        return poList.stream()
                .map(SubscriptionGatewayAdapter::toWfFavorite)
                .collect(Collectors.toList());
    }

    private static WfFavorite toWfFavorite(org.flowengine.workflow.infrastructure.workflow.persistence.WfFavoritePO po) {
        WfFavorite domain = new WfFavorite();
        domain.setId(po.getId());
        domain.setFavoriteId(po.getFavoriteId());
        domain.setFavoriteType(po.getFavoriteType());
        domain.setProcKey(po.getProcKey());
        domain.setProcId(po.getProcId());
        domain.setProcName(po.getProcName());
        domain.setInstId(po.getInstId());
        domain.setInstName(po.getInstName());
        domain.setUserId(po.getUserId());
        domain.setUserName(po.getUserName());
        domain.setFolderName(po.getFolderName());
        domain.setStatus(po.getStatus());
        domain.setFavoriteTime(po.getFavoriteTime());
        domain.setRemoveTime(po.getRemoveTime());
        domain.setCreateTime(po.getCreateTime());
        domain.setTenantId(po.getTenantId());
        domain.setDelFlag(po.getDelFlag());
        return domain;
    }
}
