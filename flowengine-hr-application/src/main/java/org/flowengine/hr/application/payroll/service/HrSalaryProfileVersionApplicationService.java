package org.flowengine.hr.application.payroll.service;

import org.flowengine.hr.application.payroll.query.HrSalaryProfileVersionQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrSalaryProfileVersion;

/**
 * 定薪版本应用服务接口（资源 salaryProfileVersion，只读）。
 * 20261117-chenweihua：版本链由 salaryProfile 定薪/调薪变更内部生成（仓储 insert 服务内部用），
 * 无独立写端点；版本链抽屉按 profileId 分页取链（effect_date 倒序 + id 倒序，最新生效在前）。
 */
public interface HrSalaryProfileVersionApplicationService {

    /** 分页列表（pageSize 上限 500；profileId/effectDate/sourceDoc 过滤） */
    PageResult<HrSalaryProfileVersion> page(int pageNum, int pageSize, HrSalaryProfileVersionQuery query);

    /** 详情，不存在抛「定薪版本不存在或已删除」 */
    HrSalaryProfileVersion detail(Long id);
}
