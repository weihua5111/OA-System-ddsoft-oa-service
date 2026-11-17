package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrHeadcountLogCmd;
import org.flowengine.hr.application.core.query.HrHeadcountLogQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrHeadcountLog;

/**
 * 编制调整流水应用服务接口（hr_headcount_log 只增不改不删，仅 create+page）。
 * 20261117-chenweihua：operator 服务端取登录人展示名；调整时间映射 create_time 列。
 */
public interface HrHeadcountLogApplicationService {

    /** 分页列表（按调整时间倒序，pageSize 上限 500） */
    PageResult<HrHeadcountLog> page(int pageNum, int pageSize, HrHeadcountLogQuery query);

    /** 追加一条调整流水，返回主键 */
    Long create(HrHeadcountLogCmd cmd);
}