package org.flowengine.community.infrastructure.oa.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.community.infrastructure.oa.persistence.CalendarEventPO;

/**
 * 20261106-chenweihua-个人日历事件 Mapper
 *
 * 【为什么】原仓储直接注入 {@code BaseMapper<CalendarEventPO>}，Spring 只能拿到没有
 * 映射语句的通用代理，运行期报 Invalid bound statement (not found)。按本模块既有约定
 * 声明具体 Mapper 接口才能被 {@code @MapperScan("org.flowengine.**.mapper")} 正常注册。
 */
@Mapper
public interface CalendarEventMapper extends BaseMapper<CalendarEventPO> {
}
