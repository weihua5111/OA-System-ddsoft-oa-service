package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrOnboardingCmd;
import org.flowengine.hr.application.core.query.HrOnboardingQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOnboarding;

import java.util.List;

/**
 * 入职单应用服务接口（资源 onboarding）。
 * 20261117-chenweihua：单据审批字段服务端维护；生效联动（建账号/回填工号）属 T6，不在本服务。
 */
public interface HrOnboardingApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrOnboarding> page(int pageNum, int pageSize, HrOnboardingQuery query);

    /** 详情，不存在抛「入职单不存在或已删除」 */
    HrOnboarding detail(Long id);

    /** 新增（单据状态置 draft），返回主键 */
    Long create(HrOnboardingCmd cmd);

    /** 修改（不碰 candidateId/审批字段；乐观锁：revision 必带） */
    void update(HrOnboardingCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}