package org.flowengine.admin.infrastructure.business.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.admin.domain.model.business.entity.AppTabbar;

import java.util.List;

/**
 * App端TabBar配置 Mapper 接口
 *
 * @author ChenWeihua
 */
@Mapper
public interface AppTabbarMapper extends BaseMapper<AppTabbar> {

    /**
     * 查询已启用的TabBar列表
     */
    List<AppTabbar> selectEnabled();

    /**
     * 位置排序查询
     */
    List<AppTabbar> selectBySort();

    /**
     * 根据用户ID查询生效的TabBar配置
     */
    List<AppTabbar> selectByUserId(@Param("userId") Long userId);

    /**
     * 根据类型查询
     */
    List<AppTabbar> selectByType(@Param("type") String type);
}
