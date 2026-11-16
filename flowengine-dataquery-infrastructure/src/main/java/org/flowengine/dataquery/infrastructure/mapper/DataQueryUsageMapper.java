package org.flowengine.dataquery.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryUsagePO;

/**
 * 次数计数 Mapper。
 *
 * <p>20261116-chenweihua：次数扣减必须是**一条**带条件的 UPDATE ——
 * 先查「还剩几次」再改「已用几次」的两步写法在并发下会超扣（两个请求同时读到 0/1 都放行）。
 * 这里把限制条件写进 WHERE，走数据库行锁，返回 0 行即表示已被别人用完。
 */
@Mapper
public interface DataQueryUsageMapper extends BaseMapper<DataQueryUsagePO> {

    @Update("""
            UPDATE fe_data_query_usage
               SET used_count = used_count + 1,
                   update_time = now()
             WHERE query_id = #{queryId}
               AND subject_type = #{subjectType}
               AND subject_key = #{subjectKey}
               AND used_count < #{limit}
            """)
    int increaseWithinLimit(@Param("queryId") Long queryId,
                            @Param("subjectType") String subjectType,
                            @Param("subjectKey") String subjectKey,
                            @Param("limit") int limit);
}
