package org.flowengine.okr.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrReportPO;

/**
 * 20261110-chenweihua：OKR 报告表（fe_okr_report）映射器，纯 MyBatis-Plus，无 XML。
 */
@Mapper
public interface FeOkrReportMapper extends BaseMapper<FeOkrReportPO> {
}
