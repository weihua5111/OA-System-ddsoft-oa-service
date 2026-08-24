package org.flowengine.community.application.oa.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.application.oa.service.OaTaskReportService;
import org.flowengine.community.domain.repository.oa.TaskReportRepository;
import org.flowengine.community.domain.service.oa.OaCacheService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

/**
 * OA任务汇报服务实现
 * <p>
 * 显式 bean 名 "communityOaTaskReportServiceImpl" 是为了和
 * org.flowengine.oaproject.task.application.service.impl.OaTaskReportServiceImpl
 * 区分开——两个 Impl 类同名，Spring 默认按类名生成 bean 名时会冲突。
 * <p>通过 TaskReportRepository 防腐接口访问数据，移除对 Infrastructure Mapper/PO 的直接依赖。
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service("communityOaTaskReportServiceImpl")
@RequiredArgsConstructor
public class OaTaskReportServiceImpl implements OaTaskReportService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(OaTaskReportServiceImpl.class);

    private final TaskReportRepository taskReportRepository;
    private final OaCacheService cacheService;

    @Override
    public IPage<Map<String, Object>> findReportPage(String taskId, int pageNo, int pageSize) {
        return taskReportRepository.selectPageByTask(new Page<>(pageNo, pageSize), taskId);
    }

    @Override
    public List<Map<String, Object>> findReportList(String taskId) {
        return taskReportRepository.selectListByTask(taskId);
    }

    @Override
    public Map<String, Object> findReportDetail(String id) {
        return taskReportRepository.findById(id).orElse(null);
    }

    @Override
    public IPage<Map<String, Object>> findUserReportPage(String userId, LocalDateTime beginDate,
            LocalDateTime endDate, int pageNo, int pageSize) {
        return taskReportRepository.selectPageByUser(new Page<>(pageNo, pageSize), userId, beginDate, endDate);
    }

    @Override
    @Transactional
    public String createReport(Map<String, Object> data, String userId, String userName) {
        long start = System.currentTimeMillis();

        data.put("createUserId", userId);
        data.put("createUserName", userName);
        data.put("likeNum", 0);
        data.put("createBy", userId);
        data.put("createTime", LocalDateTime.now());
        data.put("delFlag", "0");

        taskReportRepository.insert(data);

        Object taskId = data.get("taskId");
        if (taskId != null) {
            cacheService.evictTaskDetailCache(taskId.toString());
        }

        log.info("[Performance] Report created, id={}, taskId={}, cost={}ms",
                data.get("id"), taskId, System.currentTimeMillis() - start);
        return data.get("id") != null ? data.get("id").toString() : "";
    }

    @Override
    @Transactional
    public void updateReport(String id, Map<String, Object> data, String userId) {
        long start = System.currentTimeMillis();

        data.put("id", Long.parseLong(id));
        data.put("updateBy", userId);
        data.put("updateTime", LocalDateTime.now());

        var existing = taskReportRepository.findById(id).orElse(null);
        taskReportRepository.updateById(data);

        if (existing != null && existing.get("taskId") != null) {
            cacheService.evictTaskDetailCache(existing.get("taskId").toString());
        }

        log.info("[Performance] Report updated, id={}, cost={}ms", id, System.currentTimeMillis() - start);
    }

    @Override
    @Transactional
    public void deleteReport(String id, String userId) {
        long start = System.currentTimeMillis();

        var existing = taskReportRepository.findById(id).orElse(null);
        taskReportRepository.deleteById(id);

        if (existing != null && existing.get("taskId") != null) {
            cacheService.evictTaskDetailCache(existing.get("taskId").toString());
        }

        log.info("[Performance] Report deleted, id={}, cost={}ms", id, System.currentTimeMillis() - start);
    }

    @Override
    @Transactional
    public void likeReport(String id) {
        taskReportRepository.incrementLike(id);
    }

    @Override
    public int countReports(String taskId) {
        return taskReportRepository.countByTask(taskId);
    }

    @Override
    public Map<String, Object> findLatestReport(String taskId) {
        return taskReportRepository.findLatestByTask(taskId).orElse(null);
    }
}
