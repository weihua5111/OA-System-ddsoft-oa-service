package org.flowengine.infrastructure.cache.idempotent;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.idempotent.IdempotentSupport;
import org.flowengine.domain.idempotent.CommandIdempotencyService;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * 命令幂等服务的 Redis 实现。
 *
 * <p>键格式与收敛前保持逐字一致：锁键 {@code idempotent:command:{key}}、
 * 结果键 {@code idempotent:result:{key}}、默认 TTL 24 小时。前缀是线上在途键的一部分，
 * 收敛实现时统一前缀会直接作废已持有的锁，所以前缀留在本类、只把 SETNX 动作交给
 * {@link IdempotentSupport}。
 *
 * <p>失败取向也按原样保留：占位异常时<b>放行</b>（保可用，代价是这段时间可能重复执行），
 * 结果查询异常时按「未处理」返回。这与 {@code @Idempotent} 切面选的「上抛」相反，
 * 是两处业务各自的既有口径，收敛不替它们改主意。
 */
@Slf4j
@Service
public class RedisIdempotentService implements CommandIdempotencyService {

    private static final String COMMAND_KEY_PREFIX = "idempotent:command:";
    private static final String RESULT_KEY_PREFIX = "idempotent:result:";

    /** 默认TTL：24小时（命令执行结果缓存时间） */
    private static final long DEFAULT_TTL_SECONDS = 86400L;

    /**
     * 用 ObjectProvider 而非直接注入：幂等 bean 以 RedissonClient 存在为前置，
     * 精简部署里可以没有。原实现对「Redis 客户端缺失」的语义是放行/跳过，
     * 改成硬注入会把这种部署变成启动失败——那是功能回退。
     */
    private final ObjectProvider<IdempotentSupport> supportProvider;

    public RedisIdempotentService(ObjectProvider<IdempotentSupport> supportProvider) {
        this.supportProvider = supportProvider;
    }

    private IdempotentSupport support() {
        return supportProvider.getIfAvailable();
    }

    @Override
    public boolean tryLock(String idempotentKey, long expireSeconds) {
        if (idempotentKey == null || idempotentKey.isBlank()) {
            return false;
        }
        IdempotentSupport support = support();
        if (support == null) {
            return true;
        }
        Duration ttl = Duration.ofSeconds(expireSeconds > 0 ? expireSeconds : DEFAULT_TTL_SECONDS);
        return support.tryAcquire(COMMAND_KEY_PREFIX + idempotentKey, ttl, true);
    }

    @Override
    public void releaseLock(String idempotentKey) {
        if (idempotentKey == null || idempotentKey.isBlank()) {
            return;
        }
        IdempotentSupport support = support();
        if (support == null) {
            return;
        }
        support.release(COMMAND_KEY_PREFIX + idempotentKey);
        support.release(RESULT_KEY_PREFIX + idempotentKey);
        log.debug("幂等令牌已释放: idempotentKey={}", idempotentKey);
    }

    @Override
    public boolean isProcessed(String idempotentKey) {
        if (idempotentKey == null || idempotentKey.isBlank()) {
            return false;
        }
        IdempotentSupport support = support();
        if (support == null) {
            return false;
        }
        // peek 在键不存在与读失败两种情况下都返回 null，与原实现的「异常按未处理」一致。
        return support.peek(COMMAND_KEY_PREFIX + idempotentKey) != null;
    }

    @Override
    public void markProcessed(String idempotentKey, String result, long ttlSeconds) {
        if (idempotentKey == null || idempotentKey.isBlank()) {
            return;
        }
        IdempotentSupport support = support();
        if (support == null) {
            return;
        }
        support.putResult(RESULT_KEY_PREFIX + idempotentKey, result,
                Duration.ofSeconds(ttlSeconds > 0 ? ttlSeconds : DEFAULT_TTL_SECONDS));
        log.debug("幂等结果已保存: idempotentKey={}, ttl={}s", idempotentKey, ttlSeconds);
    }
}