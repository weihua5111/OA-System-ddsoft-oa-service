package org.flowengine.workflow.domain.gateway;

import org.flowengine.workflow.domain.enums.FavoriteTypeEnum;
import org.flowengine.workflow.domain.enums.SubscribeTypeEnum;
import org.flowengine.workflow.domain.model.subscription.FavoriteOutcome;
import org.flowengine.workflow.domain.model.subscription.SubscribeOutcome;
import org.flowengine.workflow.domain.model.subscription.WfFavorite;
import org.flowengine.workflow.domain.model.subscription.WfSubscribe;

import java.util.List;

/**
 * 订阅与收藏网关（domain 端口）。
 *
 * <p><b>为什么存在</b>：架构红线 R4 规定「application 层不得依赖 infrastructure 层」。
 * {@code SubscriptionApplicationService} 此前直接注入
 * {@code org.flowengine.workflow.infrastructure.service.SubscriptionInfraService}
 * （其返回 WfSubscribePO/WfFavoritePO 与内部 record），产生反向依赖与 PO 泄漏。
 * 本端口把该门面收敛为领域语义：入参用 domain 枚举，出参用领域模型
 * （{@link WfSubscribe}/{@link WfFavorite}）与领域 record
 * （{@link SubscribeOutcome}/{@link FavoriteOutcome}），由 infrastructure
 * 薄委托适配器落地。
 *
 * <p><b>绞杀者模式：只放当前真正被调用的方法</b>。{@code SubscriptionInfraService}
 * 另有 getInstanceSubscribers / getProcessSubscribers / getUserFavoritesByFolder
 * 三个方法当前无 application 调用方，刻意不搬进端口；后续按需逐个加。
 *
 * @author chenweihua
 * @since JDK 25
 */
public interface SubscriptionGateway {

    /**
     * 订阅流程（已订阅时返回既有订阅，不重复创建）。
     *
     * @param subscribeType 订阅类型
     * @param procKey       流程定义Key
     * @param procId        流程定义ID
     * @param procName      流程定义名称
     * @param instId        流程实例ID
     * @param userId        用户ID
     * @param userName      用户昵称
     * @param notifyTypes   通知方式（null 时由基础设施侧默认 IN_APP）
     * @return 订阅结果（subscribeId / success / message）
     */
    SubscribeOutcome subscribe(SubscribeTypeEnum subscribeType,
                               String procKey, String procId, String procName,
                               String instId, String userId, String userName,
                               String notifyTypes);

    /**
     * 取消订阅（订阅不存在返回 false）。
     */
    boolean unsubscribe(String userId, SubscribeTypeEnum subscribeType,
                        String procKey, String instId);

    /**
     * 查询用户的订阅列表（status 为空白时查全部）。
     */
    List<WfSubscribe> getUserSubscriptions(String userId, String status);

    /**
     * 判断用户是否已订阅指定目标。
     */
    boolean isSubscribed(String userId, SubscribeTypeEnum subscribeType,
                         String procKey, String instId);

    /**
     * 收藏流程（已收藏时返回既有收藏，不重复创建）。
     *
     * @param favoriteType 收藏类型
     * @param procKey      流程定义Key
     * @param procId       流程定义ID
     * @param procName     流程定义名称
     * @param instId       流程实例ID
     * @param instName     流程实例名称
     * @param userId       用户ID
     * @param userName     用户昵称
     * @param folderName   收藏夹名称（null 时由基础设施侧默认「默认收藏夹」）
     * @return 收藏结果（favoriteId / success / message）
     */
    FavoriteOutcome favorite(FavoriteTypeEnum favoriteType,
                             String procKey, String procId, String procName,
                             String instId, String instName,
                             String userId, String userName,
                             String folderName);

    /**
     * 取消收藏（收藏不存在返回 false）。
     */
    boolean cancelFavorite(String userId, FavoriteTypeEnum favoriteType,
                           String procKey, String instId);

    /**
     * 查询用户的收藏列表（status 为空白时查全部）。
     */
    List<WfFavorite> getUserFavorites(String userId, String status);

    /**
     * 查询用户的收藏夹名称列表。
     */
    List<String> getUserFavoriteFolders(String userId);

    /**
     * 判断用户是否已收藏指定目标。
     */
    boolean isFavorited(String userId, FavoriteTypeEnum favoriteType,
                        String procKey, String instId);

    /**
     * 按「用户 + 类型 + 目标」查询单条订阅（用于读取订阅详情与状态）。
     *
     * <p>20261015-A0-2 第 7 批新增：ExternalUseLegacyController 的旧端 /use/subscribe
     * 与 /use/getSubscription 原先直连 {@code WfSubscribeMapper.selectByUserAndTarget}。
     * 与 {@link #isSubscribed} 的差别在于 <b>status 由调用方决定</b>：
     * 旧端 /use/subscribe 只认 ACTIVE（避免重复建订阅），
     * /use/getSubscription 传 null（要能读回 INACTIVE，用于回显「已取消」状态）。
     * 故本方法不做任何状态兜底，null 即「不加 status 条件」。
     *
     * @param status 订阅状态过滤；传 null / 空白表示不限状态
     * @return 命中的订阅，未命中返回 null
     */
    WfSubscribe findSubscribe(String userId, SubscribeTypeEnum subscribeType,
                              String procKey, String instId, String status);

    /**
     * 按订阅ID查询订阅。
     *
     * <p>20261015-A0-2 第 7 批新增：沿用 {@code WfSubscribeMapper.selectBySubscribeId}
     * 语义（不额外过滤 del_flag），未命中返回 null。
     */
    WfSubscribe findSubscribeById(String subscribeId);

    /**
     * 按订阅ID取消订阅（定向置为 INACTIVE）。
     *
     * <p>20261015-A0-2 第 7 批新增：旧端 /use/unsubscribe 是「按 subscriptionId 直接取消」，
     * 与 {@link #unsubscribe} 的「按业务键查 ACTIVE 再取消」不是同一个入口。
     * 实现上只更新 status / unsubscribeTime / updateTime 三列，
     * 不整行快照覆盖，避免把并发期间的其它列改动冲掉。
     *
     * @return 受影响行数（0 表示订阅不存在）
     */
    int cancelSubscribeById(String subscribeId);
}
