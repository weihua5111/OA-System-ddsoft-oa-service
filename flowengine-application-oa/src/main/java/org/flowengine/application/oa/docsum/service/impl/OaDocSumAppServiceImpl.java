package org.flowengine.application.oa.docsum.service.impl;

import cn.hutool.core.bean.BeanUtil;
import org.flowengine.application.oa.docsum.dto.*;
import org.flowengine.application.oa.docsum.service.OaDocSumAppService;
import org.flowengine.monitor.repository.DocSumRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.WeekFields;
import java.util.*;

/**
 * 工作纪实应用服务实现
 * <p>通过 DocSumRepository 防腐接口访问数据，完全解耦 Infrastructure 层 PO。
 *
 * @author 陈伟华
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class OaDocSumAppServiceImpl implements OaDocSumAppService {

    private static final Logger log = LoggerFactory.getLogger(OaDocSumAppServiceImpl.class);

    private final DocSumRepository docSumRepository;

    public OaDocSumAppServiceImpl(DocSumRepository docSumRepository) {
        this.docSumRepository = docSumRepository;
    }

    // ==================== 日工作纪实 ====================

    @Override
    public DocSumDayListResp listDayDocs(DocSumDayQueryDTO query) {
        log.info("查询日工作纪实列表: pageNo={}, pageSize={}, userId={}",
                query.getPageNo(), query.getPageSize(), query.getCurrentUserId());

        DocSumDayListResp resp = new DocSumDayListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());

        List<Map<String, Object>> mapList = docSumRepository.selectDayList(
                query.getUserName(),
                query.getDeptName(),
                query.getStartDate(),
                query.getEndDate(),
                query.getStatus(),
                query.getCurrentUserId()
        );

        long total = docSumRepository.selectDayCount(
                query.getUserName(),
                query.getDeptName(),
                query.getStartDate(),
                query.getEndDate(),
                query.getStatus(),
                query.getCurrentUserId()
        );

        resp.setTotal(total);
        resp.setList(convertMapListToDayVOList(mapList));

        return resp;
    }

    @Override
    public DocSumDayVO getDayDocDetail(String id) {
        log.info("获取日工作纪实详情: id={}", id);

        Map<String, Object> data = docSumRepository.selectDayById(id);
        if (data == null || data.isEmpty()) {
            log.warn("日工作纪实不存在: id={}", id);
            return null;
        }

        return convertMapToDayVO(data);
    }

    @Override
    public String createOrUpdateDayDoc(DocSumDayCreateDTO dto, Long userId, String userName, Long deptId, String deptName) {
        log.info("创建/更新日工作纪实: workDate={}, userId={}", dto.getWorkDate(), userId);

        Map<String, Object> data = BeanUtil.beanToMap(dto);
        data.put("userId", userId);
        data.put("userName", userName);
        data.put("deptId", deptId);
        data.put("deptName", deptName);

        String id;
        if (dto.getId() != null && !dto.getId().isEmpty()) {
            data.put("id", dto.getId());
            data.put("updateTime", LocalDateTime.now());
            docSumRepository.updateDayById(data);
            id = dto.getId();
            log.info("更新日工作纪实成功: id={}", id);
        } else {
            docSumRepository.insertDay(data);
            id = UUID.randomUUID().toString();
            log.info("创建日工作纪实成功: id={}", id);
        }

        return id;
    }

    @Override
    public void deleteDayDoc(String id) {
        log.info("删除日工作纪实: id={}", id);
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("delFlag", "1");
        data.put("updateTime", LocalDateTime.now());
        docSumRepository.updateDayById(data);
        log.info("删除日工作纪实成功: id={}", id);
    }

    // ==================== 周工作纪实 ====================

    @Override
    public DocSumWeekListResp listWeekDocs(DocSumWeekQueryDTO query) {
        log.info("查询周工作纪实列表: pageNo={}, pageSize={}, year={}, week={}",
                query.getPageNo(), query.getPageSize(), query.getYear(), query.getWeek());

        DocSumWeekListResp resp = new DocSumWeekListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());

        List<Map<String, Object>> mapList = docSumRepository.selectWeekList(
                query.getUserName(),
                query.getDeptName(),
                query.getYear(),
                query.getWeek(),
                query.getStartDate(),
                query.getEndDate(),
                query.getStatus(),
                query.getCurrentUserId()
        );

        long total = docSumRepository.selectWeekCount(
                query.getUserName(),
                query.getDeptName(),
                query.getYear(),
                query.getWeek(),
                query.getStartDate(),
                query.getEndDate(),
                query.getStatus(),
                query.getCurrentUserId()
        );

        resp.setTotal(total);
        resp.setList(convertMapListToWeekVOList(mapList));

        return resp;
    }

    @Override
    public DocSumWeekVO getWeekDocDetail(String id) {
        log.info("获取周工作纪实详情: id={}", id);

        Map<String, Object> data = docSumRepository.selectWeekById(id);
        if (data == null || data.isEmpty()) {
            log.warn("周工作纪实不存在: id={}", id);
            return null;
        }

        return convertMapToWeekVO(data);
    }

    @Override
    public String createOrUpdateWeekDoc(DocSumWeekCreateDTO dto, Long userId, String userName, Long deptId, String deptName) {
        log.info("创建/更新周工作纪实: year={}, week={}, userId={}", dto.getYear(), dto.getWeek(), userId);

        if (dto.getWeekStartDate() == null || dto.getWeekEndDate() == null) {
            LocalDate[] weekDates = calculateWeekDates(dto.getYear(), dto.getWeek());
            dto.setWeekStartDate(weekDates[0]);
            dto.setWeekEndDate(weekDates[1]);
        }

        Map<String, Object> data = BeanUtil.beanToMap(dto);
        data.put("userId", userId);
        data.put("userName", userName);
        data.put("deptId", deptId);
        data.put("deptName", deptName);

        String id;
        if (dto.getId() != null && !dto.getId().isEmpty()) {
            data.put("id", dto.getId());
            data.put("updateTime", LocalDateTime.now());
            docSumRepository.updateWeekById(data);
            id = dto.getId();
            log.info("更新周工作纪实成功: id={}", id);
        } else {
            docSumRepository.insertWeek(data);
            id = UUID.randomUUID().toString();
            log.info("创建周工作纪实成功: id={}", id);
        }

        return id;
    }

    @Override
    public void deleteWeekDoc(String id) {
        log.info("删除周工作纪实: id={}", id);
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("delFlag", "1");
        data.put("updateTime", LocalDateTime.now());
        docSumRepository.updateWeekById(data);
        log.info("删除周工作纪实成功: id={}", id);
    }

    // ==================== 月工作纪实 ====================

    @Override
    public DocSumMonthListResp listMonthDocs(DocSumMonthQueryDTO query) {
        log.info("查询月工作纪实列表: pageNo={}, pageSize={}, year={}, month={}",
                query.getPageNo(), query.getPageSize(), query.getYear(), query.getMonth());

        DocSumMonthListResp resp = new DocSumMonthListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());

        List<Map<String, Object>> mapList = docSumRepository.selectMonthList(
                query.getUserName(),
                query.getDeptName(),
                query.getYear(),
                query.getMonth(),
                query.getStatus(),
                query.getCurrentUserId()
        );

        long total = docSumRepository.selectMonthCount(
                query.getUserName(),
                query.getDeptName(),
                query.getYear(),
                query.getMonth(),
                query.getStatus(),
                query.getCurrentUserId()
        );

        resp.setTotal(total);
        resp.setList(convertMapListToMonthVOList(mapList));

        return resp;
    }

    @Override
    public DocSumMonthVO getMonthDocDetail(String id) {
        log.info("获取月工作纪实详情: id={}", id);

        Map<String, Object> data = docSumRepository.selectMonthById(id);
        if (data == null || data.isEmpty()) {
            log.warn("月工作纪实不存在: id={}", id);
            return null;
        }

        return convertMapToMonthVO(data);
    }

    @Override
    public String createOrUpdateMonthDoc(DocSumMonthCreateDTO dto, Long userId, String userName, Long deptId, String deptName) {
        log.info("创建/更新月工作纪实: year={}, month={}, userId={}", dto.getYear(), dto.getMonth(), userId);

        if (dto.getMonthStartDate() == null || dto.getMonthEndDate() == null) {
            LocalDate[] monthDates = calculateMonthDates(dto.getYear(), dto.getMonth());
            dto.setMonthStartDate(monthDates[0]);
            dto.setMonthEndDate(monthDates[1]);
        }

        Map<String, Object> data = BeanUtil.beanToMap(dto);
        data.put("userId", userId);
        data.put("userName", userName);
        data.put("deptId", deptId);
        data.put("deptName", deptName);

        String id;
        if (dto.getId() != null && !dto.getId().isEmpty()) {
            data.put("id", dto.getId());
            data.put("updateTime", LocalDateTime.now());
            docSumRepository.updateMonthById(data);
            id = dto.getId();
            log.info("更新月工作纪实成功: id={}", id);
        } else {
            docSumRepository.insertMonth(data);
            id = UUID.randomUUID().toString();
            log.info("创建月工作纪实成功: id={}", id);
        }

        return id;
    }

    @Override
    public void deleteMonthDoc(String id) {
        log.info("删除月工作纪实: id={}", id);
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("delFlag", "1");
        data.put("updateTime", LocalDateTime.now());
        docSumRepository.updateMonthById(data);
        log.info("删除月工作纪实成功: id={}", id);
    }

    // ==================== 季度工作纪实 ====================

    @Override
    public DocSumQuarterListResp listQuarterDocs(DocSumQuarterQueryDTO query) {
        log.info("查询季度工作纪实列表: pageNo={}, pageSize={}, year={}, quarter={}",
                query.getPageNo(), query.getPageSize(), query.getYear(), query.getQuarter());

        DocSumQuarterListResp resp = new DocSumQuarterListResp();
        resp.setPageNo(query.getPageNo());
        resp.setPageSize(query.getPageSize());

        List<Map<String, Object>> mapList = docSumRepository.selectQuarterList(
                query.getUserName(),
                query.getDeptName(),
                query.getYear(),
                query.getQuarter(),
                query.getStatus(),
                query.getCurrentUserId()
        );

        long total = docSumRepository.selectQuarterCount(
                query.getUserName(),
                query.getDeptName(),
                query.getYear(),
                query.getQuarter(),
                query.getStatus(),
                query.getCurrentUserId()
        );

        resp.setTotal(total);
        resp.setList(convertMapListToQuarterVOList(mapList));

        return resp;
    }

    @Override
    public DocSumQuarterVO getQuarterDocDetail(String id) {
        log.info("获取季度工作纪实详情: id={}", id);

        Map<String, Object> data = docSumRepository.selectQuarterById(id);
        if (data == null || data.isEmpty()) {
            log.warn("季度工作纪实不存在: id={}", id);
            return null;
        }

        return convertMapToQuarterVO(data);
    }

    @Override
    public String createOrUpdateQuarterDoc(DocSumQuarterCreateDTO dto, Long userId, String userName, Long deptId, String deptName) {
        log.info("创建/更新季度工作纪实: year={}, quarter={}, userId={}", dto.getYear(), dto.getQuarter(), userId);

        if (dto.getQuarterStartDate() == null || dto.getQuarterEndDate() == null) {
            LocalDate[] quarterDates = calculateQuarterDates(dto.getYear(), dto.getQuarter());
            dto.setQuarterStartDate(quarterDates[0]);
            dto.setQuarterEndDate(quarterDates[1]);
        }

        Map<String, Object> data = BeanUtil.beanToMap(dto);
        data.put("userId", userId);
        data.put("userName", userName);
        data.put("deptId", deptId);
        data.put("deptName", deptName);

        String id;
        if (dto.getId() != null && !dto.getId().isEmpty()) {
            data.put("id", dto.getId());
            data.put("updateTime", LocalDateTime.now());
            docSumRepository.updateQuarterById(data);
            id = dto.getId();
            log.info("更新季度工作纪实成功: id={}", id);
        } else {
            docSumRepository.insertQuarter(data);
            id = UUID.randomUUID().toString();
            log.info("创建季度工作纪实成功: id={}", id);
        }

        return id;
    }

    @Override
    public void deleteQuarterDoc(String id) {
        log.info("删除季度工作纪实: id={}", id);
        Map<String, Object> data = new HashMap<>();
        data.put("id", id);
        data.put("delFlag", "1");
        data.put("updateTime", LocalDateTime.now());
        docSumRepository.updateQuarterById(data);
        log.info("删除季度工作纪实成功: id={}", id);
    }

    // ==================== 统计接口 ====================

    @Override
    public DocSumStatisticsVO getUserStatistics(Long userId, String startDate, String endDate) {
        log.info("获取用户工作纪实统计: userId={}, startDate={}, endDate={}", userId, startDate, endDate);
        DocSumStatisticsVO vo = new DocSumStatisticsVO();
        // TODO: 调用Repository实现统计逻辑
        return vo;
    }

    @Override
    public DocSumStatisticsVO getDeptStatistics(DocSumStatisticsQueryDTO query) {
        log.info("获取部门工作纪实统计: deptId={}", query.getDeptId());
        DocSumStatisticsVO vo = new DocSumStatisticsVO();
        // TODO: 调用Repository实现统计逻辑
        return vo;
    }

    // ==================== 私有转换方法 ====================

    private List<DocSumDayVO> convertMapListToDayVOList(List<Map<String, Object>> mapList) {
        if (mapList == null || mapList.isEmpty()) {
            return new ArrayList<>();
        }
        return mapList.stream().map(this::convertMapToDayVO).toList();
    }

    private DocSumDayVO convertMapToDayVO(Map<String, Object> data) {
        DocSumDayVO vo = BeanUtil.mapToBean(data, DocSumDayVO.class, false);
        vo.setStatusName(getStatusName(vo.getStatus()));
        return vo;
    }

    private List<DocSumWeekVO> convertMapListToWeekVOList(List<Map<String, Object>> mapList) {
        if (mapList == null || mapList.isEmpty()) {
            return new ArrayList<>();
        }
        return mapList.stream().map(this::convertMapToWeekVO).toList();
    }

    private DocSumWeekVO convertMapToWeekVO(Map<String, Object> data) {
        DocSumWeekVO vo = BeanUtil.mapToBean(data, DocSumWeekVO.class, false);
        vo.setStatusName(getStatusName(vo.getStatus()));
        return vo;
    }

    private List<DocSumMonthVO> convertMapListToMonthVOList(List<Map<String, Object>> mapList) {
        if (mapList == null || mapList.isEmpty()) {
            return new ArrayList<>();
        }
        return mapList.stream().map(this::convertMapToMonthVO).toList();
    }

    private DocSumMonthVO convertMapToMonthVO(Map<String, Object> data) {
        DocSumMonthVO vo = BeanUtil.mapToBean(data, DocSumMonthVO.class, false);
        vo.setStatusName(getStatusName(vo.getStatus()));
        return vo;
    }

    private List<DocSumQuarterVO> convertMapListToQuarterVOList(List<Map<String, Object>> mapList) {
        if (mapList == null || mapList.isEmpty()) {
            return new ArrayList<>();
        }
        return mapList.stream().map(this::convertMapToQuarterVO).toList();
    }

    private DocSumQuarterVO convertMapToQuarterVO(Map<String, Object> data) {
        DocSumQuarterVO vo = BeanUtil.mapToBean(data, DocSumQuarterVO.class, false);
        vo.setStatusName(getStatusName(vo.getStatus()));
        return vo;
    }

    // ==================== 工具方法 ====================

    private String getStatusName(Integer status) {
        if (status == null) {
            return "未知";
        }
        return switch (status) {
            case 0 -> "草稿";
            case 1 -> "已提交";
            default -> "未知";
        };
    }

    private LocalDate[] calculateWeekDates(int year, int week) {
        WeekFields weekFields = WeekFields.of(Locale.getDefault());
        LocalDate jan1 = LocalDate.of(year, 1, 1);
        LocalDate firstDayOfWeek = jan1.with(weekFields.weekOfYear(), week)
                .with(weekFields.dayOfWeek(), 1);
        LocalDate lastDayOfWeek = firstDayOfWeek.plusDays(6);
        return new LocalDate[]{firstDayOfWeek, lastDayOfWeek};
    }

    private LocalDate[] calculateMonthDates(int year, int month) {
        LocalDate firstDay = LocalDate.of(year, month, 1);
        LocalDate lastDay = firstDay.withDayOfMonth(firstDay.lengthOfMonth());
        return new LocalDate[]{firstDay, lastDay};
    }

    private LocalDate[] calculateQuarterDates(int year, int quarter) {
        int startMonth = (quarter - 1) * 3 + 1;
        LocalDate firstDay = LocalDate.of(year, startMonth, 1);
        LocalDate lastDay = firstDay.plusMonths(3).minusDays(1);
        return new LocalDate[]{firstDay, lastDay};
    }
}
