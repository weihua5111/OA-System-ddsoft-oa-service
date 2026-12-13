package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import lombok.RequiredArgsConstructor;
import org.flowengine.im.domain.model.row.ImHotspotCache;
import org.flowengine.im.domain.repository.ImHotspotCacheRepository;
import org.flowengine.infrastructure.im.mapper.ImHotspotCacheMapper;
import org.flowengine.infrastructure.im.po.ImHotspotCachePO;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.stream.Collectors;

/**
 * IM 热点缓存仓储端口适配器（第二十三波 im9e 批次3 收口）。
 *
 * <p>逐字委托 {@link ImHotspotCacheMapper} 的同一批方法，无附加逻辑：行结构接口
 * 由 {@link ImHotspotCachePO} 直接实现（第十四批行接口同口径，不做字段拷贝），
 * 返回对象与改造前是同一实例，读写语义与 SQL 逐字不变。
 * {@code selectByFullKey} 复刻改造前 {@code ImHotspotCacheService.loadFromDatabase}
 * 的 QueryWrapper 条件序列（cache_key/cache_type/del_flag 三个 eq，顺序与字面量一致），
 * 并调用被 Mapper 上 {@code @Select} 注解声明的同一 {@code selectOne} 入口——
 * 运行时实际执行哪套绑定由 MyBatis(-Plus) 解析决定，改造前后完全相同。</p>
 */
@Repository
@RequiredArgsConstructor
public class ImHotspotCacheRepositoryImpl implements ImHotspotCacheRepository {

    private final ImHotspotCacheMapper mapper;

    @Override
    public ImHotspotCache create() {
        return new ImHotspotCachePO();
    }

    @Override
    public ImHotspotCache selectByFullKey(String cacheType, String fullKey) {
        var wrapper = new QueryWrapper<ImHotspotCachePO>();
        wrapper.eq("cache_key", fullKey)
               .eq("cache_type", cacheType)
               .eq("del_flag", 0);
        return mapper.selectOne(wrapper);
    }

    @Override
    public int deleteByFullKey(String fullKey) {
        return mapper.delete(fullKey);
    }

    @Override
    public int incrementHitCount(String fullKey) {
        return mapper.incrementHitCount(fullKey);
    }

    @Override
    public int refreshHotspotTTL(String fullKey) {
        return mapper.refreshHotspotTTL(fullKey);
    }

    @Override
    public int insert(ImHotspotCache cache) {
        return mapper.insert((ImHotspotCachePO) cache);
    }

    @Override
    public List<ImHotspotCache> selectHotspotsByType(String cacheType, int limit) {
        return mapper.selectHotspotsByType(cacheType, limit).stream()
                .map(cache -> (ImHotspotCache) cache)
                .collect(Collectors.toList());
    }

    @Override
    public List<ImHotspotCache> selectExpiringSoon(int minutes) {
        return mapper.selectExpiringSoon(minutes).stream()
                .map(cache -> (ImHotspotCache) cache)
                .collect(Collectors.toList());
    }
}
