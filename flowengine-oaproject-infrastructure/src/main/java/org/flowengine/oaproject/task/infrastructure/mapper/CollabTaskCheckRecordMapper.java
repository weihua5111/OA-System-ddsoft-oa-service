package org.flowengine.oaproject.task.infrastructure.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskCheckRecordPO;

/**
 * 检查事项定时检查记录 Mapper
 *
 * <p>20261023-chenweihua：无自定义 SQL，全部走 LambdaQueryWrapper，
 * 由 {@code @MapperScan("org.flowengine.**.mapper")} 自动注册。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Mapper
public interface CollabTaskCheckRecordMapper extends BaseMapper<CollabTaskCheckRecordPO> {
}
