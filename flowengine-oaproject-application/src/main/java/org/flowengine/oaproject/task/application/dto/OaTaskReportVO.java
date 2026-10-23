package org.flowengine.oaproject.task.application.dto;

import java.util.List;

/**
 * OA任务汇报VO
 *
 * <p>20261023-chenweihua：保留原有语义混乱的历史字段（orderId 实为 taskId、
 * reportDate 实为批阅文案、workContent 实为 content）以免破坏既有调用方，
 * 同时追加一组语义明确的新字段供任务详情「汇报」面板使用；
 * 新增字段全部由 PO 直接映射，不做联表，姓名走反范式的 submitterName。
 *
 * @author 陈伟华
 * @since JDK 25
 */
public record OaTaskReportVO(
    Long id,
    Long orderId,
    TaskMemberVO reportUser,
    String reportType,
    String reportDate,
    String workDate,
    String workContent,
    Integer workHour,
    List<TaskFileVO> dataFileList,
    String createDate,
    /* ==== 20261023 新增字段 ==== */
    Long taskId,
    Long submitterId,
    String submitterName,
    /** MEMBER=参与人汇报 OWNER=负责人（结项）汇报 */
    String reportCategory,
    String content,
    String workItems,
    Integer finished,
    Integer finishProgress,
    Integer actualHours,
    String problems,
    String solutions,
    String supports,
    String nextPlan,
    /** 是否已被负责人评价 */
    Boolean reviewed,
    /** 评价结论 NULL=未评价 true=认可 false=不认可 */
    Boolean reviewApproved,
    String reviewComment,
    /**
     * 20261023-chenweihua：评价人ID必须随VO下发。reviewerName 落库的是登录名
     * （LoginHelper.getUsername()，如 admin），前端统一按「昵称优先」的口径显示姓名时
     * 只能靠 userId 反查选人接口缓存，缺了它就只能退回显示 admin，与同一条汇报的
     * 汇报人（疯狂的狮子Li）产生口径分裂。
     */
    Long reviewerId,
    String reviewerName,
    String reviewTime
) {

    /**
     * 汇报人信息
     */
    public record TaskMemberVO(
        Long id,
        String name,
        String photo
    ) {
    }

    /**
     * 任务文件
     */
    public record TaskFileVO(
        Long id,
        String fileName,
        String filePath,
        String fileUrl,
        Long fileSize
    ) {
    }
}
