package org.flowengine.dynamic.infrastructure.dynamic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicAttributePO;

import java.util.List;

/**
 * 动态字段 Mapper接口
 */
@Mapper
public interface FeDynamicAttributeMapper extends BaseMapper<FeDynamicAttributePO> {

    /**
     * 根据表标识查询字段列表
     */
    List<FeDynamicAttributePO> selectByTableSign(@Param("tableSign") String tableSign);

    /**
     * 根据表标识删除字段
     */
    int deleteByTableSign(@Param("tableSign") String tableSign);

    /**
     * 插入字段
     */
    int insertAttribute(FeDynamicAttributePO po);

    /**
     * 批量插入字段
     */
    int batchInsertAttribute(@Param("list") List<FeDynamicAttributePO> list);
}
