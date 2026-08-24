package org.flowengine.community.application.oa.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * OA任务汇报服务接口
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskReportService {

    IPage<Map<String, Object>> findReportPage(String taskId, int pageNo, int pageSize);

    List<Map<String, Object>> findReportList(String taskId);

    Map<String, Object> findReportDetail(String id);

    IPage<Map<String, Object>> findUserReportPage(String userId, LocalDateTime beginDate,
                                                   LocalDateTime endDate, int pageNo, int pageSize);

    String createReport(Map<String, Object> data, String userId, String userName);

    void updateReport(String id, Map<String, Object> data, String userId);

    void deleteReport(String id, String userId);

    void likeReport(String id);

    int countReports(String taskId);

    Map<String, Object> findLatestReport(String taskId);
}