package org.flowengine.im.domain.repository;

import org.flowengine.im.domain.model.row.ImHotspotCache;

import java.util.List;

/**
 * IM 热点缓存仓储端口（第二十三波 im9e 批次3 收口重写）。
 *
 * <p>原版本是第十四批生成的死骨架端口：全仓无消费方、无适配器，方法集与
 * {@code ImHotspotCacheService} 实际调用入口不符。本批按「方法集取应用层实际
 * 调用到的最小子集」口径重写为行结构契约（{@link ImHotspotCache}），适配器
 * {@code ImHotspotCacheRepositoryImpl} 逐字委托同一 {@code ImHotspotCacheMapper}
 * （注解/XML SQL、del_flag 过滤、异常语义零改动）。</p>
 *
 * <p>服务内的内存态（accessCounters 计数窗口）与 @Scheduled 节流属应用层职责，
 * 不上端口；本端口只承接数据库读写。</p>
 */
public interface ImHotspotCacheRepository {

    /**
     * 工厂方法（第十四批 {@code create()} 同口径）：返回可被 MyBatis-Plus 映射的
     * PO 实例但只透出 {@link ImHotspotCache} 行接口，应用层不再引用 infra PO 类型。
     */
    ImHotspotCache create();

    /**
     * 按全键读取热点行：适配器以原 {@code loadFromDatabase} 完全相同的条件序列
     * （eq cache_key=fullKey、eq cache_type、eq del_flag=0）构造 QueryWrapper 后
     * 调用 {@code mapper.selectOne}；未命中返回 null（与原调用口径一致）。
     */
    ImHotspotCache selectByFullKey(String cacheType, String fullKey);

    /** 逐字委托 {@code mapper.delete}（注解物理删 SQL，按 cache_key）。 */
    int deleteByFullKey(String fullKey);

    /** 逐字委托 {@code mapper.incrementHitCount}。 */
    int incrementHitCount(String fullKey);

    /** 逐字委托 {@code mapper.refreshHotspotTTL}（expire_time 顺延 7 天）。 */
    int refreshHotspotTTL(String fullKey);

    /** 逐字委托 {@code mapper.insert}，主键回填等 MyBatis-Plus 行为原样保留。 */
    int insert(ImHotspotCache cache);

    /** 逐字委托 {@code mapper.selectHotspotsByType}（XML，按访问次数排序）。 */
    List<ImHotspotCache> selectHotspotsByType(String cacheType, int limit);

    /** 逐字委托 {@code mapper.selectExpiringSoon}（XML，minutes 为即将过期窗口）。 */
    List<ImHotspotCache> selectExpiringSoon(int minutes);
}
