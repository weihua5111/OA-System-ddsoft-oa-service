package org.flowengine.infrastructure.asset.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.infrastructure.asset.persistence.DcimAlertEventPO;

@Mapper
public interface DcimAlertEventMapper extends BaseMapper<DcimAlertEventPO> {
}
