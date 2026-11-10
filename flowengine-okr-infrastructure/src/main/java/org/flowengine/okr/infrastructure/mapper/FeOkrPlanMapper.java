package org.flowengine.okr.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.okr.infrastructure.persistence.FeOkrPlanPO;

/**
 * OKR 计划 Mapper。
 * 开发时间：2026-11-10 作者：chenweihua
 * 纯 CRUD，无非平凡 SQL，故不写注解 SQL（规范 §5.7：零 XML、零裸 SQL）。
 */
@Mapper
public interface FeOkrPlanMapper extends BaseMapper<FeOkrPlanPO> {
}
