package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.workflow.application.workflow.dto.ProcessMonitorQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessMonitorVO;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.MonitorStatVO;
import org.flowengine.workflow.domain.repository.MonitorStatRepository;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 流程监控统计服务
 * 职责：流程监控统计查询和数据分析
 * 开发时间：2026-09-05
 * 作者：chenweihua
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
@CQRSQueryService(reason = "包含跨表统计查询，用于流程监控统计，不适合简单的Repository端口抽象")
public class ProcessMonitorStatService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ProcessMonitorStatService.class);

    private final MonitorStatRepository monitorStatRepository;
    private final FlowMetrics flowMetrics;
    private final TraceContext traceContext;

    /**
     * 分页查询监控统计
     */
    public List<MonitorStatVO> queryPage(ProcessMonitorQueryDTO query) {
        long startTime = System.currentTimeMillis();
        traceContext.newSpan("monitor:stat:query_page");

        try {
            log.info("查询监控统计: procDefKey={}, statDate={}", query.getProcDefKey(), query.getStatDate());

            var pageResult = monitorStatRepository.queryPage(
                    query.getProcDefKey(), query.getStatDate(), query.getStartDate(),
                    query.getEndDate(), query.getPageNum(), query.getPageSize());
            return WorkflowPOConverter.INSTANCE.toMonitorStatVOListFromDomain(pageResult.getRows());
        } finally {
            long duration = System.currentTimeMillis() - startTime;
            flowMetrics.recordQueryDuration("monitor_stat_query_page", duration);
            log.debug("查询监控统计完成: duration={}ms", duration);
        }
    }

    /**
     * 分页查询监控统计（返回总数）
     */
    public Map<String, Object> queryPageResult(ProcessMonitorQueryDTO query) {
        var pageResult = monitorStatRepository.queryPage(
                query.getProcDefKey(), query.getStatDate(), query.getStartDate(),
                query.getEndDate(), query.getPageNum(), query.getPageSize());
        List<MonitorStatVO> list = WorkflowPOConverter.INSTANCE.toMonitorStatVOListFromDomain(pageResult.getRows());

        Map<String, Object> result = new HashMap<>();
        result.put("data", list);
        result.put("list", list);
        result.put("totalCount", pageResult.getTotal());
        result.put("total", pageResult.getTotal());
        result.put("pageNo", query.getPageNum());
        result.put("pageNum", query.getPageNum());
        result.put("pageSize", query.getPageSize());
        return result;
    }

    /**
     * 根据统计日期查询
     */
    public List<MonitorStatVO> getByDate(String statDate) {
        log.info("根据日期查询统计: statDate={}", statDate);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOListFromDomain(
                monitorStatRepository.findByStatDate(statDate));
    }

    /**
     * 根据流程定义Key查询
     */
    public List<MonitorStatVO> getByProcDefKey(String procDefKey) {
        log.info("根据流程Key查询统计: procDefKey={}", procDefKey);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOListFromDomain(
                monitorStatRepository.findByProcDefKey(procDefKey));
    }

    /**
     * 根据日期范围查询
     */
    public List<MonitorStatVO> getByDateRange(String startDate, String endDate) {
        log.info("根据日期范围查询统计: startDate={}, endDate={}", startDate, endDate);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOListFromDomain(
                monitorStatRepository.findByDateRange(startDate, endDate));
    }
}