package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.infrastructure.persistence.MarketAppPO;

/**
 * 应用信息Mapper
 * <p>
 * 包含原子递增操作（高并发优化）
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketAppMapper extends BaseMapper<MarketAppPO> {

    /**
     * 原子递增下载数
     */
    @Update("UPDATE market_app SET download_count = COALESCE(download_count, 0) + 1 WHERE id = #{id}")
    int incrementDownloadCount(@Param("id") String id);
}
