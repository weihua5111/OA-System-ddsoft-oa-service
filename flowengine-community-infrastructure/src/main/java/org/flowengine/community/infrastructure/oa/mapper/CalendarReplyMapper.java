package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.CalendarReplyPO;

/**
 * 20261107-chenweihua-日程工作情况回复 Mapper
 *
 * <p>注册约定与 {@link CalendarCollaboratorMapper} 一致：必须是具体接口，
 * 直接被 {@code @MapperScan("org.flowengine.**.mapper")} 扫描到。</p>
 */
@Mapper
public interface CalendarReplyMapper extends BaseMapper<CalendarReplyPO> {
}
