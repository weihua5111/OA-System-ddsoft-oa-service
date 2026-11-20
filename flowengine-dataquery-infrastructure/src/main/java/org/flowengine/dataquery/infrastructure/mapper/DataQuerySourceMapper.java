package org.flowengine.dataquery.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.dataquery.infrastructure.persistence.DataQuerySourcePO;

/**
 * 原表格文件 Mapper（纯 CRUD，零 XML）。
 */
@Mapper
public interface DataQuerySourceMapper extends BaseMapper<DataQuerySourcePO> {
}
