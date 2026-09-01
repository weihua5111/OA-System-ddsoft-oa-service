package org.flowengine.common.redis.diagnostics;

import org.redisson.Redisson;
import org.redisson.api.RedissonClient;
import org.redisson.config.Config;

/**
 * Redisson 客户端创建工厂
 * <p>
 * 包装 {@link Redisson#create(Config)}：一旦连接失败，先实际连一次 Redis 做诊断，
 * 把白话结论和修复建议打到 ERROR 日志，再抛出带结论的异常。
 * 这样控制台上是「原始堆栈 + 白话诊断」两份输出，互不丢失。
 *
 * @author 陈伟华
 */
public final class RedissonClientFactory {

    private RedissonClientFactory() {
    }

    /**
     * 创建 Redisson 客户端（带失败诊断）
     *
     * @param target    连接目标，用于诊断时重连
     * @param config    Redisson 配置
     * @param component 组件名，会显示在诊断报告里，方便定位是哪个 Bean 挂了
     */
    public static RedissonClient create(RedisTarget target, Config config, String component) {
        try {
            return Redisson.create(config);
        } catch (Exception e) {
            RedisDiagnosis diagnosis = RedisConnectionDiagnostics.diagnose(target, e);
            RedisConnectionDiagnostics.logDiagnosis(diagnosis, target, component, e);
            throw new IllegalStateException(
                    "[Redis连接失败] " + diagnosis.headline() + "（详细诊断与修复建议见上方日志）", e);
        }
    }
}
