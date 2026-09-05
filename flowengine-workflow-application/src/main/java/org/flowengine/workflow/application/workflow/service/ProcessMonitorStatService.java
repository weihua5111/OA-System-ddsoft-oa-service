package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.application.common.metrics.FlowMetrics;
import org.flowengine.workflow.application.workflow.annotation.CQRSQueryService;
import org.flowengine.common.monitor.trace.TraceContext;
import org.flowengine.workflow.application.workflow.dto.ProcessMonitorQueryDTO;
import org.flowengine.workflow.application.workflow.dto.ProcessMonitorVO;
import org.flowengine.workflow.application.workflow.converter.WorkflowPOConverter;
import org.flowengine.workflow.application.workflow.vo.MonitorStatVO;
import org.flowengine.workflow.infrastructure.workflow.mapper.MonitorStatMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.MonitorStatPO;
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

    private final MonitorStatMapper monitorStatMapper;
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

            var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MonitorStatPO>();

            if (query.getProcDefKey() != null && !query.getProcDefKey().isBlank()) {
                wrapper.eq(MonitorStatPO::getProcDefKey, query.getProcDefKey());
            }
            if (query.getStatDate() != null && !query.getStatDate().isBlank()) {
                wrapper.eq(MonitorStatPO::getStatDate, query.getStatDate());
            }
            if (query.getStartDate() != null && !query.getStartDate().isBlank()) {
                wrapper.ge(MonitorStatPO::getStatDate, query.getStartDate());
            }
            if (query.getEndDate() != null && !query.getEndDate().isBlank()) {
                wrapper.le(MonitorStatPO::getStatDate, query.getEndDate());
            }

            wrapper.orderByDesc(MonitorStatPO::getStatDate);

            int offset = (query.getPageNum() - 1) * query.getPageSize();
            List<MonitorStatPO> poList = monitorStatMapper.selectPage(
                    new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(offset / query.getPageSize() + 1, query.getPageSize()),
                    wrapper
            ).getRecords();
            return WorkflowPOConverter.INSTANCE.toMonitorStatVOList(poList);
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
        var wrapper = new com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper<MonitorStatPO>();

        if (query.getProcDefKey() != null && !query.getProcDefKey().isBlank()) {
            wrapper.eq(MonitorStatPO::getProcDefKey, query.getProcDefKey());
        }
        if (query.getStatDate() != null && !query.getStatDate().isBlank()) {
            wrapper.eq(MonitorStatPO::getStatDate, query.getStatDate());
        }
        if (query.getStartDate() != null && !query.getStartDate().isBlank()) {
            wrapper.ge(MonitorStatPO::getStatDate, query.getStartDate());
        }
        if (query.getEndDate() != null && !query.getEndDate().isBlank()) {
            wrapper.le(MonitorStatPO::getStatDate, query.getEndDate());
        }
        wrapper.orderByDesc(MonitorStatPO::getStatDate);

        com.baomidou.mybatisplus.extension.plugins.pagination.Page<MonitorStatPO> page = 
            monitorStatMapper.selectPage(new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(query.getPageNum(), query.getPageSize()), wrapper);
        List<MonitorStatVO> list = WorkflowPOConverter.INSTANCE.toMonitorStatVOList(page.getRecords());

        Map<String, Object> result = new HashMap<>();
        result.put("data", list);
        result.put("list", list);
        result.put("totalCount", page.getTotal());
        result.put("total", page.getTotal());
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
        List<MonitorStatPO> poList = monitorStatMapper.selectByStatDate(statDate);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOList(poList);
    }

    /**
     * 根据流程定义Key查询
     */
    public List<MonitorStatVO> getByProcDefKey(String procDefKey) {
        log.info("根据流程Key查询统计: procDefKey={}", procDefKey);
        List<MonitorStatPO> poList = monitorStatMapper.selectByProcDefKey(procDefKey);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOList(poList);
    }

    /**
     * 根据日期范围查询
     */
    public List<MonitorStatVO> getByDateRange(String startDate, String endDate) {
        log.info("根据日期范围查询统计: startDate={}, endDate={}", startDate, endDate);
        List<MonitorStatPO> poList = monitorStatMapper.selectByDateRange(startDate, endDate);
        return WorkflowPOConverter.INSTANCE.toMonitorStatVOList(poList);
    }
}