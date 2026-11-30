package org.flowengine.dynamic.infrastructure.dynamic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicTablePO;

import java.util.List;

/**
 * 动态表 Mapper接口
 */
@Mapper
public interface FeDynamicTableMapper extends BaseMapper<FeDynamicTablePO> {

    /**
     * 根据表标识查询
     */
    FeDynamicTablePO selectBySignName(@Param("signName") String signName);

    /**
     * 查询所有表
     */
    List<FeDynamicTablePO> selectAll();

    /**
     * 插入表
     */
    int insertTable(FeDynamicTablePO po);

    /**
     * 更新表
     */
    int updateTable(FeDynamicTablePO po);
}
