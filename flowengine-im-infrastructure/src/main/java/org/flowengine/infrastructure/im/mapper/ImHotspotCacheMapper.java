package org.flowengine.infrastructure.im.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;
import org.apache.ibatis.annotations.Delete;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import org.flowengine.infrastructure.im.po.ImHotspotCachePO;

import java.util.List;

/**
 * IM热点缓存 Mapper
 * 
 * 注意：XML 中已定义 selectHotspotsByType 和 selectExpiringSoon，其他方法使用注解
 */
@Mapper
public interface ImHotspotCacheMapper extends BaseMapper<ImHotspotCachePO> {

    @Delete("DELETE FROM im_hotspot_cache WHERE cache_key = #{cacheKey}")
    int delete(@Param("cacheKey") String cacheKey);

    @Update("UPDATE im_hotspot_cache SET hit_count = hit_count + 1 WHERE cache_key = #{cacheKey}")
    int incrementHitCount(@Param("cacheKey") String cacheKey);

    @Update("UPDATE im_hotspot_cache SET expire_time = NOW() + INTERVAL '7 days' WHERE cache_key = #{cacheKey}")
    int refreshHotspotTTL(@Param("cacheKey") String cacheKey);

    @Select("SELECT * FROM im_hotspot_cache WHERE cache_key = #{cacheKey} LIMIT 1")
    ImHotspotCachePO selectOne(QueryWrapper<ImHotspotCachePO> wrapper);

    /**
     * 获取热点缓存（按访问次数排序）（使用 XML 定义）
     */
    List<ImHotspotCachePO> selectHotspotsByType(@Param("cacheType") String cacheType, @Param("limit") int limit);

    /**
     * 获取即将过期的热点（使用 XML 定义）
     */
    List<ImHotspotCachePO> selectExpiringSoon(@Param("minutes") int minutes);

    int insert(ImHotspotCachePO entity);
}
