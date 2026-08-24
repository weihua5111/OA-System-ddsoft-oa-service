package org.flowengine.dynamic.infrastructure.dynamic.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.flowengine.dynamic.infrastructure.dynamic.persistence.FeDynamicTablePO;

import java.util.List;

/**
 * 20260328-陈伟华-动态表 Mapper接口
 */
@Mapper
public interface FeDynamicTableMapper extends BaseMapper<FeDynamicTablePO> {

    /**
     * 20260328-陈伟华-根据表标识查询
     */
    FeDynamicTablePO selectBySignName(@Param("signName") String signName);

    /**
     * 20260328-陈伟华-查询所有表
     */
    List<FeDynamicTablePO> selectAll();

    /**
     * 20260328-陈伟华-插入表
     */
    int insertTable(FeDynamicTablePO po);

    /**
     * 20260328-陈伟华-更新表
     */
    int updateTable(FeDynamicTablePO po);
}
