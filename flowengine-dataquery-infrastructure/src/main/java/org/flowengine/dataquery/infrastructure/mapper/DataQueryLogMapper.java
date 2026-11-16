package org.flowengine.dataquery.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.dataquery.infrastructure.persistence.DataQueryLogPO;

/**
 * 查询日志 Mapper（纯 CRUD，零 XML）。
 */
@Mapper
public interface DataQueryLogMapper extends BaseMapper<DataQueryLogPO> {
}
