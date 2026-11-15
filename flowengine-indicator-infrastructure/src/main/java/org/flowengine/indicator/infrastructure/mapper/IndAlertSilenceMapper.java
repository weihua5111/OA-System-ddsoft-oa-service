package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndAlertSilencePO;

/**
 * 20261115-chenweihua
 * 静默窗口 Mapper（ind_alert_silence）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndAlertSilenceMapper extends BaseMapper<IndAlertSilencePO> {
}
