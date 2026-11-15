package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndOpsLogPO;

/**
 * 20261115-chenweihua
 * 操作日志 Mapper（ind_ops_log）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndOpsLogMapper extends BaseMapper<IndOpsLogPO> {
}
