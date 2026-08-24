package org.flowengine.monitor.repository.impl;

import org.flowengine.monitor.infrastructure.persistence.mapper.FeOaDocSumDayMapper;
import org.flowengine.monitor.infrastructure.persistence.mapper.FeOaDocSumWeekMapper;
import org.flowengine.monitor.infrastructure.persistence.mapper.FeOaDocSumMonthMapper;
import org.flowengine.monitor.infrastructure.persistence.mapper.FeOaDocSumQuarterMapper;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumDayPO;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumWeekPO;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumMonthPO;
import org.flowengine.monitor.infrastructure.persistence.po.FeOaDocSumQuarterPO;
import org.flowengine.monitor.repository.DocSumRepository;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 文档统计仓储实现
 * <p>基础设施层实现领域层定义的 DocSumRepository 接口，
 * 内部注入 MyBatis Mapper，将 PO 转换为 Map 暴露给领域层。
 */
@Repository
@RequiredArgsConstructor
public class DocSumRepositoryImpl implements DocSumRepository {

    private final FeOaDocSumDayMapper dayMapper;
    private final FeOaDocSumWeekMapper weekMapper;
    private final FeOaDocSumMonthMapper monthMapper;
    private final FeOaDocSumQuarterMapper quarterMapper;

    // ==================== 日统计 ====================

    @Override
    public List<Map<String, Object>> selectDayList(String userName, String deptName,
            LocalDate startDate, LocalDate endDate, Integer status, Long currentUserId) {
        List<FeOaDocSumDayPO> list = dayMapper.selectList(userName, deptName,
                startDate, endDate, status, currentUserId);
        return list.stream().map(this::poToMap).toList();
    }

    @Override
    public long selectDayCount(String userName, String deptName,
            LocalDate startDate, LocalDate endDate, Integer status, Long currentUserId) {
        return dayMapper.selectCount(userName, deptName, startDate, endDate, status, currentUserId);
    }

    @Override
    public Map<String, Object> selectDayById(String id) {
        FeOaDocSumDayPO po = dayMapper.selectById(id);
        return po == null ? null : poToMap(po);
    }

    @Override
    public void insertDay(Map<String, Object> data) {
        FeOaDocSumDayPO po = mapToPo(data, FeOaDocSumDayPO.class);
        po.setId(UUID.randomUUID().toString());
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        dayMapper.insert(po);
    }

    @Override
    public void updateDayById(Map<String, Object> data) {
        FeOaDocSumDayPO po = mapToPo(data, FeOaDocSumDayPO.class);
        po.setUpdateTime(LocalDateTime.now());
        dayMapper.updateById(po);
    }

    // ==================== 周统计 ====================

    @Override
    public List<Map<String, Object>> selectWeekList(String userName, String deptName,
            Integer year, Integer week, LocalDate startDate, LocalDate endDate,
            Integer status, Long currentUserId) {
        List<FeOaDocSumWeekPO> list = weekMapper.selectList(userName, deptName,
                year, week, startDate, endDate, status, currentUserId);
        return list.stream().map(this::poToMap).toList();
    }

    @Override
    public long selectWeekCount(String userName, String deptName,
            Integer year, Integer week, LocalDate startDate, LocalDate endDate,
            Integer status, Long currentUserId) {
        return weekMapper.selectCount(userName, deptName, year, week, startDate, endDate, status, currentUserId);
    }

    @Override
    public Map<String, Object> selectWeekById(String id) {
        FeOaDocSumWeekPO po = weekMapper.selectById(id);
        return po == null ? null : poToMap(po);
    }

    @Override
    public void insertWeek(Map<String, Object> data) {
        FeOaDocSumWeekPO po = mapToPo(data, FeOaDocSumWeekPO.class);
        po.setId(UUID.randomUUID().toString());
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        weekMapper.insert(po);
    }

    @Override
    public void updateWeekById(Map<String, Object> data) {
        FeOaDocSumWeekPO po = mapToPo(data, FeOaDocSumWeekPO.class);
        po.setUpdateTime(LocalDateTime.now());
        weekMapper.updateById(po);
    }

    // ==================== 月统计 ====================

    @Override
    public List<Map<String, Object>> selectMonthList(String userName, String deptName,
            Integer year, Integer month, Integer status, Long currentUserId) {
        List<FeOaDocSumMonthPO> list = monthMapper.selectList(userName, deptName,
                year, month, status, currentUserId);
        return list.stream().map(this::poToMap).toList();
    }

    @Override
    public long selectMonthCount(String userName, String deptName,
            Integer year, Integer month, Integer status, Long currentUserId) {
        return monthMapper.selectCount(userName, deptName, year, month, status, currentUserId);
    }

    @Override
    public Map<String, Object> selectMonthById(String id) {
        FeOaDocSumMonthPO po = monthMapper.selectById(id);
        return po == null ? null : poToMap(po);
    }

    @Override
    public void insertMonth(Map<String, Object> data) {
        FeOaDocSumMonthPO po = mapToPo(data, FeOaDocSumMonthPO.class);
        po.setId(UUID.randomUUID().toString());
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        monthMapper.insert(po);
    }

    @Override
    public void updateMonthById(Map<String, Object> data) {
        FeOaDocSumMonthPO po = mapToPo(data, FeOaDocSumMonthPO.class);
        po.setUpdateTime(LocalDateTime.now());
        monthMapper.updateById(po);
    }

    // ==================== 季度统计 ====================

    @Override
    public List<Map<String, Object>> selectQuarterList(String userName, String deptName,
            Integer year, Integer quarter, Integer status, Long currentUserId) {
        List<FeOaDocSumQuarterPO> list = quarterMapper.selectList(userName, deptName,
                year, quarter, status, currentUserId);
        return list.stream().map(this::poToMap).toList();
    }

    @Override
    public long selectQuarterCount(String userName, String deptName,
            Integer year, Integer quarter, Integer status, Long currentUserId) {
        return quarterMapper.selectCount(userName, deptName, year, quarter, status, currentUserId);
    }

    @Override
    public Map<String, Object> selectQuarterById(String id) {
        FeOaDocSumQuarterPO po = quarterMapper.selectById(id);
        return po == null ? null : poToMap(po);
    }

    @Override
    public void insertQuarter(Map<String, Object> data) {
        FeOaDocSumQuarterPO po = mapToPo(data, FeOaDocSumQuarterPO.class);
        po.setId(UUID.randomUUID().toString());
        po.setCreateTime(LocalDateTime.now());
        po.setUpdateTime(LocalDateTime.now());
        quarterMapper.insert(po);
    }

    @Override
    public void updateQuarterById(Map<String, Object> data) {
        FeOaDocSumQuarterPO po = mapToPo(data, FeOaDocSumQuarterPO.class);
        po.setUpdateTime(LocalDateTime.now());
        quarterMapper.updateById(po);
    }

    // ==================== 工具方法 ====================

    @SuppressWarnings("unchecked")
    private Map<String, Object> poToMap(Object po) {
        return BeanUtil.beanToMap(po);
    }

    @SuppressWarnings("unchecked")
    private <T> T mapToPo(Map<String, Object> data, Class<T> poClass) {
        T po = BeanUtil.mapToBean(data, poClass, false);
        return po;
    }
}