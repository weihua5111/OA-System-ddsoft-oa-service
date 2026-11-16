package org.flowengine.dataquery.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryPO;

/**
 * 查询系统配置 Mapper（纯 CRUD，零 XML）。
 */
@Mapper
public interface DataQueryMapper extends BaseMapper<DataQueryPO> {
}
