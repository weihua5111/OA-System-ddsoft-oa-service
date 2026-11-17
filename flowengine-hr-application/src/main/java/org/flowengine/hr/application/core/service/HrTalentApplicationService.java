package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrTalentCmd;
import org.flowengine.hr.application.core.query.HrTalentQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrTalent;

import java.util.List;

/**
 * 人才应用服务接口（资源 talent）。
 * 20261117-chenweihua：source/userId 身份字段不可迁移；跟进记录在 hr_talent_follow 子表，B0 无写端点。
 */
public interface HrTalentApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrTalent> page(int pageNum, int pageSize, HrTalentQuery query);

    /** 详情，不存在抛「人才不存在或已删除」 */
    HrTalent detail(Long id);

    /** 新增，返回主键 */
    Long create(HrTalentCmd cmd);

    /** 修改（不碰 source/userId；乐观锁：revision 必带） */
    void update(HrTalentCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}