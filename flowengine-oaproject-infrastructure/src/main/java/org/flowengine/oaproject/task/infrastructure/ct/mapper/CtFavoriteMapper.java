package org.flowengine.oaproject.task.infrastructure.ct.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.oaproject.task.infrastructure.ct.entity.CtFavoritePO;
import org.apache.ibatis.annotations.Mapper;

/**
 * ct_favorite Mapper（ct 重构 T0-02，复杂条件在 RepositoryImpl 用 LambdaQueryWrapper）
 */
@Mapper
public interface CtFavoriteMapper extends BaseMapper<CtFavoritePO> {
}
