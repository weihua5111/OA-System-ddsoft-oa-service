package org.flowengine.reservation.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.reservation.infrastructure.persistence.FeRsvFlowTemplatePO;

/**
 * 流程模板 Mapper。
 * 纯 CRUD，无非平凡 SQL。
 */
@Mapper
public interface FeRsvFlowTemplateMapper extends BaseMapper<FeRsvFlowTemplatePO> {
}