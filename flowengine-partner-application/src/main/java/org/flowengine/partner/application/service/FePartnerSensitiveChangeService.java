package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerSensitiveChangeCmd;
import org.flowengine.partner.application.cmd.PartnerSensitiveReviewCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSensitiveChange;
import org.flowengine.partner.domain.query.FePartnerSensitiveChangeQuery;

import java.util.List;

/**
 * 伙伴敏感字段变更应用服务接口（契约 01 卷资源 sensitiveChange，owner 档子资源）。
 * 20261116-chenweihua：双人复核 + 冷静期 + 通知旧联系人（防 BEC 诈骗）。
 *
 * <p><b>期满流转 = 读时惰性判定</b>：list / detail / approve / reject 入口先 settle
 * （cooling 且 effectAt&lt;=now → effective + 写主档 + 流水），不依赖定时任务。
 */
public interface FePartnerSensitiveChangeService {

    /** 分页列表（scope 收敛；入口先 settle 期满记录） */
    PageResult<FePartnerSensitiveChange> page(int pageNum, int pageSize, FePartnerSensitiveChangeQuery query);

    /** 详情（入口先 settle），不存在抛「变更申请不存在或已删除」，越权抛 403 */
    FePartnerSensitiveChange detail(Long id);

    /** 提交变更申请（强制初始化状态/审批字段），返回主键 */
    Long create(PartnerSensitiveChangeCmd cmd);

    /** 通用修改（仅 pending 可改 oldValue/newValue/reason/coolingHours，永不触碰状态/审批字段） */
    void update(PartnerSensitiveChangeCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);

    /**
     * 审批通过（POST /partner/sensitiveChange/approve）：pending → cooling，
     * effectAt=审批时刻+coolingHours，不立即写主档。
     *
     * @return 成功文案「已通过并进入 {coolingHours} 小时冷静期，届时生效」
     */
    String approve(PartnerSensitiveReviewCmd cmd);

    /**
     * 审批驳回（POST /partner/sensitiveChange/reject）：pending → rejected，
     * notifyOldContact=true，原因落 remark。
     *
     * @return 成功文案「已驳回：{reason}」
     */
    String reject(PartnerSensitiveReviewCmd cmd);
}