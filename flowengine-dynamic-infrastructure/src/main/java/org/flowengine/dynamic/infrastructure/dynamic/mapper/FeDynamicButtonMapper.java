package org.flowengine.dynamic.infrastructure.dynamic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicButtonPO;

import java.util.List;

/**
 * 动态按钮 Mapper接口
 */
@Mapper
public interface FeDynamicButtonMapper extends BaseMapper<FeDynamicButtonPO> {

    /**
     * 根据表标识查询按钮列表
     */
    List<FeDynamicButtonPO> selectByTableSign(@Param("tableSign") String tableSign);

    /**
     * 插入按钮
     */
    int insertButton(FeDynamicButtonPO po);

    /**
     * 删除按钮
     */
    int deleteById(@Param("id") Long id);

    /**
     * 根据表标识删除按钮
     */
    int deleteByTableSign(@Param("tableSign") String tableSign);
}
