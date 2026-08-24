package org.flowengine.form.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.form.domain.model.aggregate.FormMarketFavorite;

import java.util.List;

/**
 * 20260730-陈伟华-表单市场收藏 Mapper
 *
 * @author 陈伟华
 * @date 2026-04-16
 */
@Mapper
public interface FormMarketFavoriteMapper extends BaseMapper<FormMarketFavorite> {

    /**
     * 根据市场ID和用户ID查询收藏记录
     */
    FormMarketFavorite selectByMarketIdAndUserId(Long marketId, Long userId);

    /**
     * 检查是否已收藏
     */
    boolean existsByMarketIdAndUserId(Long marketId, Long userId);

    /**
     * 根据用户ID查询收藏列表（按收藏时间倒序）
     */
    List<FormMarketFavorite> selectByUserId(Long userId);
}