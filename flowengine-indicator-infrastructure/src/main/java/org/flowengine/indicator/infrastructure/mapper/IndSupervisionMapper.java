package org.flowengine.indicator.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.indicator.infrastructure.persistence.IndSupervisionPO;

/**
 * 20261115-chenweihua
 * 督办任务 Mapper（ind_supervision）。纯 CRUD，零 XML、零裸 SQL（规范 §5.7）。
 */
@Mapper
public interface IndSupervisionMapper extends BaseMapper<IndSupervisionPO> {
}
