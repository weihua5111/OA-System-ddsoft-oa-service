package org.flowengine.partner.application.service;

import org.flowengine.partner.application.cmd.PartnerScorecardCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardPublishCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardReviewCmd;
import org.flowengine.partner.application.cmd.PartnerScorecardScoringCmd;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerScorecard;

/**
 * 绩效记分卡应用服务（契约 05 卷 §5.3 专项族 performance，穷尽 5 端点）。
 * 20261116-chenweihua：list / create / scoring / review / publish。
 *
 * <p>scoring/review/publish 返回成功文案（控制器 R.okMsg 原样弹用户）：
 * 复核打回也是成功响应（HTTP 200 + code 200），文案「复核未通过，已打回评分环节」；
 * 发布文案带后端判定的绩效等级。派生字段（total/grade/trend/dimTrends/weightIssue/scored）
 * 由 page 填充，等级阈值与 demo 同套（ScorecardCalc）。
 */
public interface FePartnerScorecardService {

    /** 分页列表（契约无筛选参数；派生字段随出参返回） */
    PageResult<FePartnerScorecard> page(int pageNum, int pageSize);

    /** 新建记分卡（强制 scoring + 默认权重 + 五维零分），回新 id */
    Long create(PartnerScorecardCmd cmd);

    /** 提交评分（scoring → reviewing），回成功文案 */
    String scoring(PartnerScorecardScoringCmd cmd);

    /** 复核（通过停 reviewing 带 reviewedAt；打回回 scoring），回成功文案 */
    String review(PartnerScorecardReviewCmd cmd);

    /** 发布（reviewing 且已复核 → published），回成功文案（带绩效等级） */
    String publish(PartnerScorecardPublishCmd cmd);
}
