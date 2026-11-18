package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrTalentCmd;
import org.flowengine.hr.application.core.cmd.HrTalentFollowCmd;
import org.flowengine.hr.application.core.query.HrTalentQuery;
import org.flowengine.hr.application.core.vo.HrTalentVo;
import org.flowengine.hr.domain.common.PageResult;

import java.util.List;

/**
 * 人才应用服务接口（资源 talent）。
 * 20261117-chenweihua：source/userId 身份字段不可迁移；跟进记录在 hr_talent_follow 子表。
 * 20261117-chenweihua B4-T4：list/detail 出参聚合 follows（HrTalentVo）；冻结 DTO 无 revision，编辑回退先读值。
 * 20261117-chenweihua B4-T4 Important-1：跟进追加走专用 addFollow（通用 update 无 follows 字段会静默丢数据）。
 */
public interface HrTalentApplicationService {

    /** 分页列表（pageSize 上限 500），follows 按 talentId 集合批量装配防 N+1 */
    PageResult<HrTalentVo> page(int pageNum, int pageSize, HrTalentQuery query);

    /** 详情（含 follows 跟进时间线），不存在抛「人才不存在或已删除」 */
    HrTalentVo detail(Long id);

    /** 新增，返回主键 */
    Long create(HrTalentCmd cmd);

    /** 修改（不碰 source/userId；乐观锁：revision 缺省回退先读值，WHERE revision 冲突仍抛） */
    void update(HrTalentCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);

    /** 跟进追加（talent 不存在拒；text 必填；time/by 服务端赋值审计防伪造），INSERT hr_talent_follow */
    void addFollow(Long id, HrTalentFollowCmd cmd);
}