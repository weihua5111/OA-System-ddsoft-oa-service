package org.flowengine.crm.infrastructure.attendance.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.crm.infrastructure.attendance.persistence.AttendanceCheckinProfilePO;

/**
 * 打卡记录只读 Mapper（对应宿主 {@code attendance_checkin_record} 表）。
 *
 * <p>20261031-chenweihua（BP-05 收尾）：综合数据统计的「考勤数」要读打卡条数，
 * 用 {@code BaseMapper} + 条件构造器实现，遵守 CRM 域「零裸 SQL」的约束。
 */
@Mapper
public interface AttendanceCheckinProfileMapper extends BaseMapper<AttendanceCheckinProfilePO> {
}
