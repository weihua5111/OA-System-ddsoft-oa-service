package org.flowengine.market.admin.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;
import org.flowengine.market.admin.domain.entity.MarketTender;

/**
 * 招标 Mapper
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface MarketTenderMapper extends BaseMapper<MarketTender> {

    /**
     * 递增阅读数
     */
    @Update("UPDATE market_tender SET views = views + 1 WHERE id = #{id}")
    void incrementViews(@Param("id") String id);

    /**
     * 递增报名数
     */
    @Update("UPDATE market_tender SET apply_count = apply_count + 1 WHERE id = #{id}")
    void incrementApplyCount(@Param("id") String id);
}
