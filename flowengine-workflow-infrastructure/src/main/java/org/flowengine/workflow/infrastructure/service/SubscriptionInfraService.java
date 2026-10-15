package org.flowengine.workflow.infrastructure.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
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
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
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

    /**
     * 订阅（P2-9）
     * <p>
     * 原实现是裸的 check-then-insert：先查有没有 ACTIVE 订阅，没有就 insert。双击或并发重试时
     * 两个请求都会查到"没有"，于是插入两条 ACTIVE 记录，后续每一步都给同一用户推两份通知。
     * 这里改为：先在事务内按「用户 + 类型 + 目标」取 PostgreSQL 事务级咨询锁，再做查重与插入，
     * 锁在事务提交时自动释放。之所以不用唯一索引兜底，是因为仓库里没有 fe_wf_subscribe 的 DDL，
     * 无法确认目标库是否已建约束；咨询锁不依赖表结构，改动自包含。
     */
    @Transactional(rollbackFor = Exception.class)
    public SubscribeResult subscribe(SubscribeTypeEnum subscribeType,
                                     String procKey, String procId, String procName,
                                     String instId, String userId, String userName,
                                     String notifyTypes) {
        log.info("订阅流程: type={}, procKey={}, instId={}, userId={}",
                subscribeType, procKey, instId, userId);

        subscribeMapper.lockSubscribeKey(
                advisoryKey("sub", userId, subscribeType.getCode(), procKey, instId));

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

    /**
     * 取消订阅（20261015-chenweihua 补事务与锁）。
     * <p>
     * 原实现是裸的 check-then-update，与 {@link #subscribe} 修复前的形态完全一致：
     * 两个"取消订阅"请求并发进来，都查到 ACTIVE 记录，各自 updateById 一遍。
     * 单看结果状态（都是 INACTIVE）似乎无害，但 {@code unsubscribeTime} 会被后到者覆盖，
     * 且若与 subscribe 并发（用户取消的同时另一端重新订阅），会落到
     * 「先 insert 新 ACTIVE，再被旧请求的 update 改成 INACTIVE」的次序 —— 订阅凭空消失。
     * 因此取消侧必须与订阅侧共用同一把咨询锁，把「同一业务键的订阅/取消」串行化。
     * 锁键与 {@link #subscribe} 完全一致（同 namespace、同参数顺序），否则两把锁互不互斥。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean unsubscribe(String userId, SubscribeTypeEnum subscribeType,
                               String procKey, String instId) {
        log.info("取消订阅: userId={}, procKey={}, instId={}", userId, procKey, instId);

        subscribeMapper.lockSubscribeKey(
                advisoryKey("sub", userId, subscribeType.getCode(), procKey, instId));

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

    /**
     * 按业务键查询单条订阅（20261015-chenweihua 为旧端兼容接口补）。
     * <p>
     * 与 {@link #isSubscribed} 的区别是 <b>status 由调用方传入</b>：
     * 旧端 /use/subscribe 认 ACTIVE（判断是否已订阅，避免重复插入），
     * /use/getSubscription 传 null（要能读回 INACTIVE 用于回显已取消状态）。
     * 因此这里不对 status 做任何兜底替换 —— 传 null 即「不加状态条件」。
     */
    public WfSubscribePO findSubscribe(String userId, SubscribeTypeEnum subscribeType,
                                       String procKey, String instId, String status) {
        return subscribeMapper.selectByUserAndTarget(
                userId,
                subscribeType.getCode(),
                procKey,
                instId,
                status
        );
    }

    /**
     * 按订阅ID查询订阅（20261015-chenweihua 为旧端兼容接口补）。
     * <p>沿用 Mapper 的 {@code selectBySubscribeId} 口径，不额外过滤 del_flag。
     */
    public WfSubscribePO findSubscribeById(String subscribeId) {
        return subscribeMapper.selectBySubscribeId(subscribeId);
    }

    /**
     * 按订阅ID取消订阅（20261015-chenweihua 为旧端兼容接口补）。
     * <p>
     * 旧端 /use/unsubscribe 只拿到 subscriptionId，没带业务键，无法复用
     * {@link #unsubscribe} 的「按业务键查 ACTIVE 再取消 + 咨询锁」路径。
     * 这里走定向列更新（status / unsubscribeTime / updateTime），
     * <b>不整行 updateById</b> —— 否则会把并发期间其它列（如 notifyTypes）的改动冲掉。
     * 订阅不存在时返回 0 行，由调用方决定是否报错。
     */
    @Transactional(rollbackFor = Exception.class)
    public int cancelSubscribeById(String subscribeId) {
        log.info("按订阅ID取消订阅: subscribeId={}", subscribeId);

        WfSubscribePO update = new WfSubscribePO();
        update.setStatus(SubscribeStatusEnum.INACTIVE.getCode());
        update.setUnsubscribeTime(LocalDateTime.now());
        update.setUpdateTime(LocalDateTime.now());

        return subscribeMapper.update(update,
                new LambdaUpdateWrapper<WfSubscribePO>()
                        .eq(WfSubscribePO::getSubscribeId, subscribeId));
    }

    /**
     * 收藏（P2-9）：与 {@link #subscribe} 同样的 check-then-insert 并发问题，同样用事务级咨询锁串行化。
     */
    @Transactional(rollbackFor = Exception.class)
    public FavoriteResult favorite(FavoriteTypeEnum favoriteType,
                                   String procKey, String procId, String procName,
                                   String instId, String instName,
                                   String userId, String userName,
                                   String folderName) {
        log.info("收藏流程: type={}, procKey={}, instId={}, userId={}",
                favoriteType, procKey, instId, userId);

        favoriteMapper.lockFavoriteKey(
                advisoryKey("fav", userId, favoriteType.getCode(), procKey, instId));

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

    /**
     * 取消收藏（20261015-chenweihua 补事务与锁）。
     * <p>
     * 与 {@link #unsubscribe} 同理：原实现无事务、无加锁，并发取消会互相覆盖 removeTime，
     * 与 {@link #favorite} 并发时会丢失刚建立的收藏。锁键与 {@link #favorite} 保持一致。
     */
    @Transactional(rollbackFor = Exception.class)
    public boolean cancelFavorite(String userId, FavoriteTypeEnum favoriteType,
                                 String procKey, String instId) {
        log.info("取消收藏: userId={}, procKey={}, instId={}", userId, procKey, instId);

        favoriteMapper.lockFavoriteKey(
                advisoryKey("fav", userId, favoriteType.getCode(), procKey, instId));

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

    /**
     * 把「用户 + 类型 + 目标」这组业务键折成一个 64 位咨询锁键（P2-9）。
     * 用 FNV-1a 64 而不是 String.hashCode，是为了把碰撞面从 32 位降到 64 位：
     * 咨询锁碰撞只会让两个无关订阅互相多等一会，不影响正确性，但概率越低越好。
     * 与 0 取或是为了避开 pg_advisory_xact_lock 对负数 bigint 的歧义。
     */
    private static long advisoryKey(String namespace, String... parts) {
        long hash = fnv1a(0xcbf29ce484222325L, namespace);
        for (String part : parts) {
            hash = fnv1a(hash, part != null ? part : "");
        }
        return hash & 0x7fffffffffffffffL;
    }

    private static long fnv1a(long hash, String value) {
        for (byte b : value.getBytes(StandardCharsets.UTF_8)) {
            hash ^= b;
            hash *= 0x100000001b3L;
        }
        hash ^= '|';
        hash *= 0x100000001b3L;
        return hash;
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
