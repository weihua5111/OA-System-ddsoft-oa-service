package org.flowengine.common.satoken.core.dao;

import cn.dev33.satoken.dao.auto.SaTokenDaoBySessionFollowObject;
import cn.dev33.satoken.util.SaFoxUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.flowengine.common.redis.utils.RedisUtils;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Sa-Token持久层接口(使用框架自带RedisUtils实现 协议统一)
 * <p>
 * 采用 caffeine + redis 多级缓存 优化并发查询效率
 * <p>
 * SaTokenDaoBySessionFollowObject 是 SaTokenDao 子集简化了session方法处理
 *
 * @author 陈伟华
 */
public class PlusSaTokenDao implements SaTokenDaoBySessionFollowObject {

    private static final Cache<String, Object> CAFFEINE = Caffeine.newBuilder()
        // 设置最后一次写入或访问后经过固定时间过期
        .expireAfterWrite(5, TimeUnit.SECONDS)
        // 初始的缓存空间大小
        .initialCapacity(100)
        // 缓存的最大条数
        .maximumSize(1000)
        .build();

    /** 会话键标识：sa-token 的会话键形如 `{tokenName}:login:session:{id}`（见 SaSession#id） */
    private static final String SESSION_KEY_MARK = ":session:";

    /**
     * 🔴 20261014-chenweihua：会话对象（SaSession）**禁止走 JVM 本地缓存**。
     *
     * <p><b>症状</b>：同一账号并发登录/续期时抛
     * {@code KryoException: java.util.ConcurrentModificationException}
     * （Serialization trace: terminalList (SaSession)），`/auth/refresh` 直接 500，
     * 前端只能清登录态重新登录（表现为「换发请求异常：凭据已失效」+ 弹窗）。</p>
     *
     * <p><b>根因</b>：caffeine 把 SaSession 这个**可变对象**按 key 缓存在 JVM 里，
     * 同一 key 的并发请求拿到的是<b>同一个实例</b>；而 sa-token 的写路径是
     * 「改内存对象 → 整体序列化写回」（SaSession.addTerminal → update →
     * setObject/updateObject）。于是一个线程在 Kryo 遍历 terminalList 时，
     * 另一个线程正往里 addTerminal —— 结构性修改撞上迭代器，
     * 抛 ConcurrentModificationException 并被 Redisson 包成 KryoException。</p>
     *
     * <p><b>对策</b>：会话键一律回源 Redis，每次反序列化出**独立实例**，
     * 从结构上消除「跨线程共享可变对象」。sa-token 的集中式会话读写全走这里，
     * 因此 login / refresh / logout / 会话属性写入都被覆盖。</p>
     *
     * <p><b>代价可忽略</b>：本项目取当前用户走 {@code LoginHelper.getLoginUser()}
     * → {@code RedisUtils.getCacheObject(...)} 直读，本就不经这层对象缓存；
     * String 型键（token→loginId 映射）与超时读写照旧命中本地缓存。</p>
     */
    private static boolean isSessionKey(String key) {
        return key != null && key.contains(SESSION_KEY_MARK);
    }

    /**
     * 获取Value，如无返空
     */
    @Override
    public String get(String key) {
        Object o = CAFFEINE.get(key, k -> RedisUtils.getCacheObject(key));
        return (String) o;
    }

    /**
     * 写入Value，并设定存活时间 (单位: 秒)
     */
    @Override
    public void set(String key, String value, long timeout) {
        if (timeout == 0 || timeout <= NOT_VALUE_EXPIRE) {
            return;
        }
        // 判断是否为永不过期
        if (timeout == NEVER_EXPIRE) {
            RedisUtils.setCacheObject(key, value);
        } else {
            RedisUtils.setCacheObject(key, value, Duration.ofSeconds(timeout));
        }
        CAFFEINE.invalidate(key);
    }

    /**
     * 修修改指定key-value键值对 (过期时间不变)
     */
    @Override
    public void update(String key, String value) {
        if (RedisUtils.hasKey(key)) {
            RedisUtils.setCacheObject(key, value, true);
            CAFFEINE.invalidate(key);
        }
    }

    /**
     * 删除Value
     */
    @Override
    public void delete(String key) {
        if (RedisUtils.deleteObject(key)) {
            CAFFEINE.invalidate(key);
        }
    }

    /**
     * 获取Value的剩余存活时间 (单位: 秒)
     */
    @Override
    public long getTimeout(String key) {
        long timeout = RedisUtils.getTimeToLive(key);
        // 加1的目的 解决sa-token使用秒 redis是毫秒导致1秒的精度问题 手动补偿
        return timeout < 0 ? timeout : timeout / 1000 + 1;
    }

    /**
     * 修改Value的剩余存活时间 (单位: 秒)
     */
    @Override
    public void updateTimeout(String key, long timeout) {
        RedisUtils.expire(key, Duration.ofSeconds(timeout));
    }


    /**
     * 获取Object，如无返空
     */
    @Override
    public Object getObject(String key) {
        // 会话对象不进本地缓存，见 isSessionKey 的说明
        if (isSessionKey(key)) {
            return RedisUtils.getCacheObject(key);
        }
        Object o = CAFFEINE.get(key, k -> RedisUtils.getCacheObject(key));
        return o;
    }

    /**
     * 获取 Object (指定反序列化类型)，如无返空
     *
     * @param key 键名称
     * @return object
     */
    @SuppressWarnings("unchecked")
    @Override
    public <T> T getObject(String key, Class<T> classType) {
        // SaSession 取会话走的是这个重载（SaTokenDaoBySessionFollowObject#getSession），
        // 同样必须绕开本地缓存，否则并发写会话时会撞 ConcurrentModificationException
        if (isSessionKey(key)) {
            return (T) RedisUtils.getCacheObject(key);
        }
        Object o = CAFFEINE.get(key, k -> RedisUtils.getCacheObject(key));
        return (T) o;
    }

    /**
     * 写入Object，并设定存活时间 (单位: 秒)
     */
    @Override
    public void setObject(String key, Object object, long timeout) {
        if (timeout == 0 || timeout <= NOT_VALUE_EXPIRE) {
            return;
        }
        // 判断是否为永不过期
        if (timeout == NEVER_EXPIRE) {
            RedisUtils.setCacheObject(key, object);
        } else {
            RedisUtils.setCacheObject(key, object, Duration.ofSeconds(timeout));
        }
        CAFFEINE.invalidate(key);
    }

    /**
     * 更新Object (过期时间不变)
     */
    @Override
    public void updateObject(String key, Object object) {
        if (RedisUtils.hasKey(key)) {
            RedisUtils.setCacheObject(key, object, true);
            CAFFEINE.invalidate(key);
        }
    }

    /**
     * 删除Object
     */
    @Override
    public void deleteObject(String key) {
        if (RedisUtils.deleteObject(key)) {
            CAFFEINE.invalidate(key);
        }
    }

    /**
     * 获取Object的剩余存活时间 (单位: 秒)
     */
    @Override
    public long getObjectTimeout(String key) {
        long timeout = RedisUtils.getTimeToLive(key);
        // 加1的目的 解决sa-token使用秒 redis是毫秒导致1秒的精度问题 手动补偿
        return timeout < 0 ? timeout : timeout / 1000 + 1;
    }

    /**
     * 修改Object的剩余存活时间 (单位: 秒)
     */
    @Override
    public void updateObjectTimeout(String key, long timeout) {
        RedisUtils.expire(key, Duration.ofSeconds(timeout));
    }

    /**
     * 搜索数据
     */
    @SuppressWarnings("unchecked")
    @Override
    public List<String> searchData(String prefix, String keyword, int start, int size, boolean sortType) {
        String keyStr = prefix + "*" + keyword + "*";
        return (List<String>) CAFFEINE.get(keyStr, k -> {
            Collection<String> keys = RedisUtils.keys(keyStr);
            List<String> list = new ArrayList<>(keys);
            return SaFoxUtil.searchList(list, start, size, sortType);
        });
    }
}
