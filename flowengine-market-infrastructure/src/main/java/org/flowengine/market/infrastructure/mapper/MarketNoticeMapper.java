package org.flowengine.market.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.market.infrastructure.persistence.MarketNoticePO;

/**
 * 公告信息Mapper
 * <p>
 * 高性能优化：支持按类型分页查询
 * </p>
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketNoticeMapper extends BaseMapper<MarketNoticePO> {

    /**
     * 分页查询：SELECT * FROM market_notice WHERE type = #{type} ORDER BY create_time DESC
     *
     * @param type  公告类型
     * @param page  分页对象
     * @return 分页结果
     */
    IPage<MarketNoticePO> selectPageByType(@Param("type") String type, Page<MarketNoticePO> page);
}
