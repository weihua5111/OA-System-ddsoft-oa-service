package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndQualityMatrixPO;

/**
 * 20261115-chenweihua
 * 质量矩阵 Mapper（ind_quality_matrix）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndQualityMatrixMapper extends BaseMapper<IndQualityMatrixPO> {
}
