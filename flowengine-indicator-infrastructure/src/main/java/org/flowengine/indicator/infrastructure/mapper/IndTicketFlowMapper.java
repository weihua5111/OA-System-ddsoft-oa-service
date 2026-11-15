package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndTicketFlowPO;

/**
 * 20261115-chenweihua
 * 工单流转步骤 Mapper（ind_ticket_flow）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndTicketFlowMapper extends BaseMapper<IndTicketFlowPO> {
}
