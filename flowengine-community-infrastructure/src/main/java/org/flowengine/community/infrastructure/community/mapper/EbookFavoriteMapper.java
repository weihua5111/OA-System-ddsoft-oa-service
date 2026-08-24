package org.flowengine.community.infrastructure.community.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.community.infrastructure.community.persistence.EbookFavoritePO;

import java.util.List;
import java.util.Map;

/**
 * 电子书收藏Mapper
 */
@Mapper
public interface EbookFavoriteMapper extends BaseMapper<EbookFavoritePO> {

    /**
     * 获取用户收藏列表
     */
    List<Map<String, Object>> selectFavoritesByUserId(@Param("userId") String userId);

    /**
     * 检查收藏是否已存在
     */
    int checkExists(@Param("ebookId") Long ebookId, @Param("userId") String userId);
}
