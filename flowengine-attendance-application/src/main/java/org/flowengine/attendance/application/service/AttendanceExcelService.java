package org.flowengine.attendance.application.service;

import jakarta.servlet.http.HttpServletResponse;

import java.util.List;

/**
 * 考勤 Excel 导出服务接口
 */
public interface AttendanceExcelService {

    /**
     * 导出考勤记录到 Excel
     */
    void exportCheckInRecords(List<?> records, HttpServletResponse response);

    /**
     * 导出考勤统计到 Excel
     */
    void exportStatistics(List<?> statistics, HttpServletResponse response);
}