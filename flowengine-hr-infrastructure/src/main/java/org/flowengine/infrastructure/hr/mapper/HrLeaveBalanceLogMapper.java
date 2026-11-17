package org.flowengine.infrastructure.hr.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.flowengine.hr.domain.attendance.entity.HrLeaveBalanceLog;

/**
 * 20261117-chenweihua
 * 假期余额账本 Mapper。纯 CRUD，无非平凡 SQL（零 XML、零裸 SQL，条件在仓储实现用 Wrapper 构建）；
 * 只写不改口径由仓储端口收窄承接（Mapper 本身仍是全量 BaseMapper）。
 */
@Mapper
public interface HrLeaveBalanceLogMapper extends BaseMapper<HrLeaveBalanceLog> {
}
