package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndAlertRoutePO;

/**
 * 20261115-chenweihua
 * 通知路由 Mapper（ind_alert_route）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndAlertRouteMapper extends BaseMapper<IndAlertRoutePO> {
}
