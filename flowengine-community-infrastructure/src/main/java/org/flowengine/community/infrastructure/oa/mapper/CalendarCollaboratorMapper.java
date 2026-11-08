package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.CalendarCollaboratorPO;

/**
 * 20261107-chenweihua-日程协同人 Mapper
 *
 * <p>必须声明为具体接口才能被 {@code @MapperScan("org.flowengine.**.mapper")} 注册
 * （与 {@link CalendarEventMapper} 同一约定，直接注入 BaseMapper 泛型代理会报
 * Invalid bound statement）。</p>
 */
@Mapper
public interface CalendarCollaboratorMapper extends BaseMapper<CalendarCollaboratorPO> {
}
