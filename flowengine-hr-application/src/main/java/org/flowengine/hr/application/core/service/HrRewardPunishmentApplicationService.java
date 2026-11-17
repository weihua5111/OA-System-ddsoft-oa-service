package org.flowengine.hr.application.core.service;

import org.flowengine.hr.application.core.cmd.HrRewardPunishmentCmd;
import org.flowengine.hr.application.core.query.HrRewardPunishmentQuery;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrRewardPunishment;

import java.util.List;

/**
 * 奖惩单应用服务接口（资源 rewardPunishment）。
 * 20261117-chenweihua：kind 必须 reward/punishment；单据审批字段服务端维护。
 */
public interface HrRewardPunishmentApplicationService {

    /** 分页列表（pageSize 上限 500） */
    PageResult<HrRewardPunishment> page(int pageNum, int pageSize, HrRewardPunishmentQuery query);

    /** 详情，不存在抛「奖惩记录不存在或已删除」 */
    HrRewardPunishment detail(Long id);

    /** 新增（单据状态置 draft），返回主键 */
    Long create(HrRewardPunishmentCmd cmd);

    /** 修改（不碰 userId/审批字段；乐观锁：revision 必带） */
    void update(HrRewardPunishmentCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}