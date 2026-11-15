package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndOpsIngestPO;

/**
 * 20261115-chenweihua
 * 采集接入情况 Mapper（ind_ops_ingest）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndOpsIngestMapper extends BaseMapper<IndOpsIngestPO> {
}
