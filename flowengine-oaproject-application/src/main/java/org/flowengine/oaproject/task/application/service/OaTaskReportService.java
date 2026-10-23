package org.flowengine.oaproject.task.application.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import org.flowengine.oaproject.task.application.dto.OaTaskClosingReportDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportCreateDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportReviewDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportStatVO;
import org.flowengine.oaproject.task.application.dto.OaTaskReportVO;
import org.flowengine.oaproject.task.application.dto.OaTaskTeamSummaryVO;

import java.util.List;

public interface OaTaskReportService {

    List<OaTaskReportVO> getReportList(Long taskId);

    List<OaTaskReportVO> getReportListByOrderId(String orderId);

    List<OaTaskReportVO> getReportListByUserId(Long userId);

    IPage<OaTaskReportVO> getReportPage(Long taskId, int pageNo, int pageSize);

    OaTaskReportVO getReportDetail(Long id);

    Long createReport(OaTaskReportCreateDTO dto, Long userId, String userName);

    void updateReport(Long id, OaTaskReportCreateDTO dto, Long userId);

    void deleteReport(Long id, Long userId);

    void likeReport(Long id);

    List<OaTaskReportVO> getMyReports(Long userId);

    /**
     * 上级批阅汇报（B-P1-05）：写批阅意见并标记已批阅。
     *
     * <p>20261023-chenweihua：同时落 reviewApproved（是否认可），结项门槛依赖该字段。
     */
    void reviewReport(Long id, OaTaskReportReviewDTO dto, Long reviewerId, String reviewerName);

    /**
     * 批阅整改一键转为任务检查项（B-P1-05 闭环）。
     *
     * <p>20261023-chenweihua：新增 subTaskId —— 检查事项必须挂在直接子任务上，
     * 校验与落库统一交给 OaTaskCheckItemService，避免两处重复实现约束。
     *
     * @return 生成的检查项ID
     */
    Long convertToChecklist(Long reportId, String content, Long subTaskId, Long userId);

    /**
     * 团队周报汇总（B-P1-05）：按汇报人+归属周期分组聚合。
     *
     * @param workDatePrefix 归属周期前缀（如 "2026-08"，空则全部），取前 limit 条
     */
    List<OaTaskTeamSummaryVO> teamSummary(String workDatePrefix, int limit);

    /**
     * 20261023-chenweihua：负责人结项汇报（汇报内容 + 逐条评价参与人汇报 + 标记整体完成 合一步）。
     *
     * <p>提交前会校验所有 MEMBER 汇报均已被评价（review_approved 非空），
     * 有未评价的则抛业务异常，前端据此提示先完成评价；
     * finished=1 时把任务置为已完成并写状态日志。
     *
     * @return 结项汇报自身的记录 id
     */
    Long submitClosingReport(OaTaskClosingReportDTO dto, Long userId, String userName);

    /**
     * 20261023-chenweihua：参与人汇报统计（是否有汇报、汇报次数、是否完成、是否超时、待评价条数）。
     *
     * <p>成员集合取自任务的负责人 + 参与人，保证「一个人都没汇报」时前端也能列出全员。
     */
    List<OaTaskReportStatVO> getMemberReportStats(Long taskId);
}
