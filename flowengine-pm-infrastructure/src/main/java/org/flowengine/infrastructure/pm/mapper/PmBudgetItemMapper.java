package org.flowengine.infrastructure.pm.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.flowengine.pm.domain.model.entity.PmBudgetItem;
import org.apache.ibatis.annotations.Mapper;

/** pm_budget_item Mapper（ */
@Mapper
public interface PmBudgetItemMapper extends BaseMapper<PmBudgetItem> {
}
