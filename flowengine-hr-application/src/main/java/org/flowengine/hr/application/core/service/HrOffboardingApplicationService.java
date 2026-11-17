package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrOffboardingCmd;
import org.flowengine.hr.application.core.query.HrOffboardingQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrOffboarding;

import java.util.List;

/**
 * 离职单应用服务接口（资源 offboarding）。
 * 20261117-chenweihua：handover JSON 整块透传；生效联动（停用账号/结算）属 T6，不在本服务。
 */
public interface HrOffboardingApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrOffboarding> page(int pageNum, int pageSize, HrOffboardingQuery query);

    /** 详情，不存在抛「离职单不存在或已删除」 */
    HrOffboarding detail(Long id);

    /** 新增（单据状态置 draft），返回主键 */
    Long create(HrOffboardingCmd cmd);

    /** 修改（不碰 userId/审批字段；乐观锁：revision 必带） */
    void update(HrOffboardingCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}