package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerSampleCancelCmd;
import org.flowengine.partner.application.cmd.PartnerSampleConcludeCmd;
import org.flowengine.partner.application.cmd.PartnerSampleStartCmd;
import org.flowengine.partner.application.cmd.PartnerSampleSubmitCmd;
import org.flowengine.partner.application.dto.PartnerSampleMetricsDTO;
import org.flowengine.partner.application.dto.PartnerSampleRankDTO;
import org.flowengine.partner.application.dto.PartnerSampleStatsDTO;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerSampleCheck;
import org.flowengine.partner.domain.query.FePartnerSampleCheckQuery;

import java.util.List;

/**
 * 样品验证应用服务（契约 02 卷 §2.5 / 附录 A.57、A.100.13，真源 demo/sample.ts）。
 *
 * <p>送检→启动验收→出结论（合格/不合格）→可取消；不合格可重新送检（round+1 留痕）。
 * 验收人≠送检人（不相容职务分离）、结论必须附报告、不合格必须写原因。
 * 派生口径集中在 SampleCalc；指标卡/伙伴统计/合格率面板为契约派生端点（回填）。</p>
 *
 * @author flowengine
 */
public interface FePartnerSampleCheckService {

    /** 分页列表（owner 档 scope=mine/dept/all，pageSize 上限 500） */
    PageResult<FePartnerSampleCheck> page(int pageNum, int pageSize, FePartnerSampleCheckQuery query);

    /** 详情，不存在抛「送检记录不存在或已删除」 */
    FePartnerSampleCheck detail(Long id);

    /** 送检（含不合格重新送检 round+1），返回主键；校验失败「送检被拦截：{逐条原因}」 */
    Long submit(PartnerSampleSubmitCmd cmd);

    /** 启动验收：submitted→testing，返回提示文案（demo startTesting） */
    String start(PartnerSampleStartCmd cmd);

    /** 出具结论：testing→passed/failed，返回提示文案（demo concludeSample） */
    String conclude(PartnerSampleConcludeCmd cmd);

    /** 取消送检：submitted/testing→cancelled，返回提示文案（demo cancelSample） */
    String cancel(PartnerSampleCancelCmd cmd);

    /** 指标卡（demo sampleMetrics），scope=mine/dept/all */
    PartnerSampleMetricsDTO metrics(String scope);

    /** 伙伴样品统计（demo partnerSampleStats）：全量读该伙伴样品，供准入/档案/绩效引用 */
    PartnerSampleStatsDTO stats(Long partnerId);

    /** 合格率面板排名（demo samplePartnerRank），scope=mine/dept/all */
    List<PartnerSampleRankDTO> rank(String scope);
}