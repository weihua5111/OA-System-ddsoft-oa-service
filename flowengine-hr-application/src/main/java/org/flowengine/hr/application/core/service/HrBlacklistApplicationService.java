package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrBlacklistCmd;
import org.flowengine.hr.application.core.query.HrBlacklistQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrBlacklist;

import java.util.List;

/**
 * 人事黑名单应用服务接口（资源 blacklist）。
 * 20261117-chenweihua：name/reason 必填；与伙伴域黑名单无关，独立表 hr_blacklist。
 */
public interface HrBlacklistApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrBlacklist> page(int pageNum, int pageSize, HrBlacklistQuery query);

    /** 详情，不存在抛「黑名单记录不存在或已删除」 */
    HrBlacklist detail(Long id);

    /** 新增，返回主键 */
    Long create(HrBlacklistCmd cmd);

    /** 修改（乐观锁：revision 必带） */
    void update(HrBlacklistCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}