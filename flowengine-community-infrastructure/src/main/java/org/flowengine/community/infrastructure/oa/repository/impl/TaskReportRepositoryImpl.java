package org.flowengine.community.infrastructure.oa.repository.impl;

import cn.hutool.core.bean.BeanUtil;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.community.domain.repository.oa.TaskReportRepository;
import org.flowengine.community.infrastructure.oa.mapper.OaTaskReportMapper;
import org.flowengine.community.infrastructure.oa.persistence.OaTaskReportPO;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 任务汇报仓储实现
 */
@Repository
@RequiredArgsConstructor
public class TaskReportRepositoryImpl implements TaskReportRepository {

    private final OaTaskReportMapper reportMapper;

    @Override
    public IPage<Map<String, Object>> selectPageByTask(Page<?> page, String taskId) {
        IPage<OaTaskReportPO> result = reportMapper.selectTaskReportPage(
                new Page<>(page.getCurrent(), page.getSize()), taskId);
        return result.convert(BeanUtil::beanToMap);
    }

    @Override
    public List<Map<String, Object>> selectListByTask(String taskId) {
        return reportMapper.selectTaskReportList(taskId).stream()
                .map(BeanUtil::beanToMap).toList();
    }

    @Override
    public Optional<Map<String, Object>> findById(String id) {
        OaTaskReportPO po = reportMapper.selectReportDetail(id);
        return po == null ? Optional.empty() : Optional.of(BeanUtil.beanToMap(po));
    }

    @Override
    public IPage<Map<String, Object>> selectPageByUser(Page<?> page, String userId,
            LocalDateTime beginDate, LocalDateTime endDate) {
        IPage<OaTaskReportPO> result = reportMapper.selectUserReportPage(
                new Page<>(page.getCurrent(), page.getSize()), userId, beginDate, endDate);
        return result.convert(BeanUtil::beanToMap);
    }

    @Override
    public void insert(Map<String, Object> data) {
        OaTaskReportPO po = BeanUtil.mapToBean(data, OaTaskReportPO.class, false);
        po.setCreateTime(LocalDateTime.now());
        po.setDelFlag("0");
        reportMapper.insert(po);
    }

    @Override
    public void updateById(Map<String, Object> data) {
        OaTaskReportPO po = BeanUtil.mapToBean(data, OaTaskReportPO.class, false);
        po.setUpdateTime(LocalDateTime.now());
        reportMapper.updateById(po);
    }

    @Override
    public void deleteById(String id) {
        OaTaskReportPO po = new OaTaskReportPO();
        po.setId(Long.parseLong(id));
        po.setDelFlag("1");
        po.setUpdateTime(LocalDateTime.now());
        reportMapper.updateById(po);
    }

    @Override
    public void incrementLike(String id) {
        OaTaskReportPO po = reportMapper.selectById(id);
        if (po != null) {
            OaTaskReportPO item = new OaTaskReportPO();
            item.setId(Long.parseLong(id));
            item.setLikeNum((po.getLikeNum() != null ? po.getLikeNum() : 0) + 1);
            reportMapper.updateById(item);
        }
    }

    @Override
    public int countByTask(String taskId) {
        return reportMapper.countReports(taskId);
    }

    @Override
    public Optional<Map<String, Object>> findLatestByTask(String taskId) {
        OaTaskReportPO po = reportMapper.selectLatestReport(taskId);
        return po == null ? Optional.empty() : Optional.of(BeanUtil.beanToMap(po));
    }
}