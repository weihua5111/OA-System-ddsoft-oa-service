package org.flowengine.oaproject.task.application.dto;

import java.util.List;

/**
 * OA任务汇报VO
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
    String createDate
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
