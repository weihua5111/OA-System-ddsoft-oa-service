package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndQualityIssuePO;

/**
 * 20261115-chenweihua
 * 质量问题 Mapper（ind_quality_issue）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndQualityIssueMapper extends BaseMapper<IndQualityIssuePO> {
}
