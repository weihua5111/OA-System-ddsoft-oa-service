package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerEngagementMetricCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerEngagementMetric;
import org.flowengine.partner.domain.query.FePartnerEngagementMetricQuery;

import java.util.List;

/**
 * 伙伴参与度指标应用服务接口（契约 01 卷资源 engagementMetric，owner 档子资源）。
 * 20261116-chenweihua：无专用动作端点，走通用桥接；create 缺省按种子公式算 activeScore、
 * 按阈值算 level；update 不强制重算（忠实 demo saveEngagement）。
 * 本资源是 GET /partner/info/health 健康度行的键。
 */
public interface FePartnerEngagementMetricService {

    /** 分页列表（scope 经父伙伴归属收敛，pageSize 上限 500） */
    PageResult<FePartnerEngagementMetric> page(int pageNum, int pageSize, FePartnerEngagementMetricQuery query);

    /** 详情，不存在抛「参与度指标不存在或已删除」，越权抛 403 */
    FePartnerEngagementMetric detail(Long id);

    /** 新增（缺省计算 activeScore/level），返回主键 */
    Long create(PartnerEngagementMetricCmd cmd);

    /** 通用修改（乐观锁；不强制重算，传什么存什么） */
    void update(PartnerEngagementMetricCmd cmd);

    /** 批量逻辑删除 */
    void remove(List<Long> ids);
}