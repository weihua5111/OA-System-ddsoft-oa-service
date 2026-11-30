package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndAlertInhibitionPO;

/**
 * 抑制配置 Mapper（ind_alert_inhibition）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndAlertInhibitionMapper extends BaseMapper<IndAlertInhibitionPO> {
}
