package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrFamilyCmd;
import org.flowengine.hr.application.core.query.HrFamilyQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrFamily;

import java.util.List;

/**
 * 家庭成员应用服务接口（资源 family，员工档案页签）。
 * 20261117-chenweihua：userId 归属字段不可迁移。
 */
public interface HrFamilyApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrFamily> page(int pageNum, int pageSize, HrFamilyQuery query);

    /** 详情，不存在抛「家庭成员不存在或已删除」 */
    HrFamily detail(Long id);

    /** 新增，返回主键 */
    Long create(HrFamilyCmd cmd);

    /** 修改（不碰 userId；乐观锁：revision 必带） */
    void update(HrFamilyCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}