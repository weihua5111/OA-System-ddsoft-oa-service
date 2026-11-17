package org.flowengine.infrastructure.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.hr.domain.talent.entity.HrPerfPlan;

/**
 * 20261117-chenweihua
 * 绩效方案 Mapper。纯 CRUD，无非平凡 SQL（零 XML、零裸 SQL，条件在仓储实现用 Wrapper 构建）。
 */
@Mapper
public interface HrPerfPlanMapper extends BaseMapper<HrPerfPlan> {
}
