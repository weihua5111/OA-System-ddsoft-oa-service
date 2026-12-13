package org.flowengine.im.domain.model.row;

import java.time.LocalDateTime;

/**
 * IM 热点缓存行结构契约（第二十三波 im9e 批次3 收口端口化）。
 *
 * <p>应用层与基础设施层之间的行结构契约；{@code ImHotspotCachePO} 实现本接口，
 * 字段与 MyBatis 映射保持不变（与 {@code ImGroupQuickApp} 等同口径）。
 * 方法集只取 {@code ImHotspotCacheService} 实际调用到的读写入口：
 * 读侧 convertToDTO 用到的取值口 + cacheValue 回读，写侧 saveToDatabase 的七个赋值；
 * PO 上未被应用层调用的 {@code getKeyword()} / {@code getHotContent()} 便捷读口不进契约。
 * {@code getHitCount()} 保持 PO 的 {@code Long} 包装类型，调用点
 * {@code (long) po.getHitCount()} 的拆箱 NPE 语义原样保留（存量只报不修）。</p>
 */
public interface ImHotspotCache {

    String getHotspotId();

    void setHotspotId(String value);

    String getCacheKey();

    void setCacheKey(String value);

    String getCacheValue();

    void setCacheValue(String value);

    String getCacheType();

    void setCacheType(String value);

    Long getHitCount();

    void setHitCount(Long value);

    LocalDateTime getLastAccessTime();

    void setLastAccessTime(LocalDateTime value);

    LocalDateTime getExpireTime();

    void setExpireTime(LocalDateTime value);
}
