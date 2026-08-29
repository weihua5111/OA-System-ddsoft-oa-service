package org.flowengine.attendance.application.service.impl;

import cn.idev.excel.FastExcel;
import cn.idev.excel.annotation.ExcelProperty;
import lombok.Data;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.attendance.application.service.AttendanceExcelService;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * 考勤 Excel 导出服务实现
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AttendanceExcelServiceImpl implements AttendanceExcelService {

    private static final DateTimeFormatter FILE_NAME_FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    @Override
    public void exportCheckInRecords(List<?> records, HttpServletResponse response) {
        try {
            String fileName = URLEncoder.encode("考勤记录_" + LocalDateTime.now().format(FILE_NAME_FORMATTER),
                    StandardCharsets.UTF_8).replaceAll("\\+", "%20");

            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

            FastExcel.write(response.getOutputStream(), CheckInRecordExcelVO.class)
                    .sheet("考勤记录")
                    .doWrite(records);

        } catch (IOException e) {
            log.error("导出考勤记录失败", e);
            throw new ServiceException("导出失败: " + e.getMessage());
        }
    }

    @Override
    public void exportStatistics(List<?> statistics, HttpServletResponse response) {
        try {
            String fileName = URLEncoder.encode("考勤统计_" + LocalDateTime.now().format(FILE_NAME_FORMATTER),
                    StandardCharsets.UTF_8).replaceAll("\\+", "%20");

            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");

            FastExcel.write(response.getOutputStream(), AttendanceStatisticsExcelVO.class)
                    .sheet("考勤统计")
                    .doWrite(statistics);

        } catch (IOException e) {
            log.error("导出考勤统计失败", e);
            throw new ServiceException("导出失败: " + e.getMessage());
        }
    }

    /**
     * 打卡记录 Excel VO
     */
    @Data
    public static class CheckInRecordExcelVO {

        @ExcelProperty("打卡日期")
        private String checkInDate;

        @ExcelProperty("打卡时间")
        private String checkInTime;

        @ExcelProperty("打卡类型")
        private String checkInTypeName;

        @ExcelProperty("考勤状态")
        private String status;

        @ExcelProperty("班次")
        private String shiftName;

        @ExcelProperty("打卡设备")
        private String deviceName;

        @ExcelProperty("打卡地点")
        private String actualAddress;

        @ExcelProperty("IP地址")
        private String ipAddress;
    }

    /**
     * 考勤统计 Excel VO
     */
    @Data
    public static class AttendanceStatisticsExcelVO {

        @ExcelProperty("应到天数")
        private Integer shouldAttendDays;

        @ExcelProperty("实到天数")
        private Integer actualAttendDays;

        @ExcelProperty("正常天数")
        private Integer normalDays;

        @ExcelProperty("迟到天数")
        private Integer lateDays;

        @ExcelProperty("早退天数")
        private Integer earlyLeaveDays;

        @ExcelProperty("缺勤天数")
        private Integer absentDays;

        @ExcelProperty("迟到总时长(分钟)")
        private Integer totalLateMinutes;

        @ExcelProperty("早退总时长(分钟)")
        private Integer totalEarlyLeaveMinutes;
    }
}