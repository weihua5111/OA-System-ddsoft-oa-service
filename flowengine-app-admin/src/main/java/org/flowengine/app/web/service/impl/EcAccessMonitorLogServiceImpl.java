package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcAccessMonitorLogBo;
import org.flowengine.app.web.domain.entity.EcAccessMonitorLog;
import org.flowengine.app.web.domain.vo.EcAccessMonitorLogVo;
import org.flowengine.app.web.mapper.EcAccessMonitorLogMapper;
import org.flowengine.app.web.service.IEcAccessMonitorLogService;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.json.utils.JsonUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.type.TypeReference;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 访问监控日志服务实现
 * <p>keywords 前端为字符串数组、库内为 JSON 字符串，转换集中在本类的出入库两个方法。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EcAccessMonitorLogServiceImpl extends ServiceImpl<EcAccessMonitorLogMapper, EcAccessMonitorLog>
        implements IEcAccessMonitorLogService {

    @Override
    public List<EcAccessMonitorLogVo> listByCurrentUser(EcAccessMonitorLogBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<EcAccessMonitorLog> wrapper = buildWrapper(userId, bo);
        wrapper.orderByDesc(EcAccessMonitorLog::getVisitTime).orderByDesc(EcAccessMonitorLog::getId);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public Page<EcAccessMonitorLogVo> pageByCurrentUser(EcAccessMonitorLogBo bo, int pageNum, int pageSize) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<EcAccessMonitorLog> wrapper = buildWrapper(userId, bo);
        wrapper.orderByDesc(EcAccessMonitorLog::getVisitTime).orderByDesc(EcAccessMonitorLog::getId);
        // 数据库层分页：PaginationInnerInterceptor 会改写 LIMIT/OFFSET 并自动 count，
        // 监控日志无限增长，绝不能再 selectList 全表进内存
        Page<EcAccessMonitorLog> entityPage =
                baseMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<EcAccessMonitorLogVo> voPage =
                new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(convertToVoList(entityPage.getRecords()));
        return voPage;
    }

    /** 查询条件集中构建，list/page 复用，避免两处过滤口径漂移 */
    private LambdaQueryWrapper<EcAccessMonitorLog> buildWrapper(Long userId, EcAccessMonitorLogBo bo) {
        LambdaQueryWrapper<EcAccessMonitorLog> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EcAccessMonitorLog::getUserId, userId);
        if (bo != null) {
            if (StringUtils.isNotBlank(bo.getSource())) {
                wrapper.eq(EcAccessMonitorLog::getSource, bo.getSource());
            }
            if (StringUtils.isNotBlank(bo.getThreatType())) {
                wrapper.eq(EcAccessMonitorLog::getThreatType, bo.getThreatType());
            }
            if (StringUtils.isNotBlank(bo.getUrlFilter())) {
                wrapper.like(EcAccessMonitorLog::getUrl, bo.getUrlFilter());
            }
            applyDateRange(wrapper, bo);
        }
        return wrapper;
    }

    @Override
    public boolean record(EcAccessMonitorLogBo bo) {
        Long userId = LoginHelper.getUserId();
        EcAccessMonitorLog entity = toEntity(bo, userId);
        return baseMapper.insert(entity) > 0;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public boolean batchRecord(List<EcAccessMonitorLogBo> records) {
        if (records == null || records.isEmpty()) {
            return false;
        }
        Long userId = LoginHelper.getUserId();
        List<EcAccessMonitorLog> entities = new ArrayList<>(records.size());
        for (EcAccessMonitorLogBo bo : records) {
            entities.add(toEntity(bo, userId));
        }
        // saveBatch 走 JDBC 批处理（默认 1000 条一批 flush），替代逐条 insert 的 N 次网络往返
        return saveBatch(entities);
    }

    @Override
    public boolean clear() {
        Long userId = LoginHelper.getUserId();
        return baseMapper.delete(new LambdaQueryWrapper<EcAccessMonitorLog>()
                .eq(EcAccessMonitorLog::getUserId, userId)) >= 0;
    }

    private EcAccessMonitorLog toEntity(EcAccessMonitorLogBo bo, Long userId) {
        EcAccessMonitorLog entity = new EcAccessMonitorLog();
        entity.setUserId(userId);
        entity.setConfigId(bo.getConfigId());
        // 04 手册 §3.2：source 默认 renderer
        entity.setSource(StringUtils.isBlank(bo.getSource()) ? "renderer" : bo.getSource());
        entity.setUrl(bo.getUrl());
        entity.setWebsiteName(bo.getWebsiteName());
        entity.setVisitor(bo.getVisitor());
        entity.setVisitTime(parseVisitTime(bo.getVisitTime()));
        // 数组转 JSON 字符串入库
        if (bo.getKeywords() != null && !bo.getKeywords().isEmpty()) {
            entity.setKeywords(JsonUtils.toJsonString(bo.getKeywords()));
        }
        entity.setThreatType(bo.getThreatType());
        entity.setReason(bo.getReason());
        entity.setUserAction(bo.getUserAction());
        // MetaObjectHandler 填充在本运行时不生效，显式补审计时间
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        return entity;
    }

    /** 前端可传 ISO 时间字符串；非法或缺省时落到服务端当前时间，避免上报因格式差异整条失败 */
    private LocalDateTime parseVisitTime(String visitTime) {
        if (StringUtils.isBlank(visitTime)) {
            return LocalDateTime.now();
        }
        try {
            return LocalDateTime.parse(visitTime);
        } catch (DateTimeParseException e) {
            log.debug("监控日志 visitTime 格式非法: {}", visitTime);
            return LocalDateTime.now();
        }
    }

    private void applyDateRange(LambdaQueryWrapper<EcAccessMonitorLog> wrapper, EcAccessMonitorLogBo bo) {
        if (StringUtils.isNotBlank(bo.getStartDate())) {
            try {
                wrapper.ge(EcAccessMonitorLog::getVisitTime, LocalDate.parse(bo.getStartDate()).atStartOfDay());
            } catch (DateTimeParseException ignored) {
                log.debug("监控日志起始日期格式非法: {}", bo.getStartDate());
            }
        }
        if (StringUtils.isNotBlank(bo.getEndDate())) {
            try {
                wrapper.le(EcAccessMonitorLog::getVisitTime, LocalDate.parse(bo.getEndDate()).atTime(LocalTime.MAX));
            } catch (DateTimeParseException ignored) {
                log.debug("监控日志结束日期格式非法: {}", bo.getEndDate());
            }
        }
    }

    private List<EcAccessMonitorLogVo> convertToVoList(List<EcAccessMonitorLog> list) {
        List<EcAccessMonitorLogVo> vos = new ArrayList<>();
        for (EcAccessMonitorLog e : list) {
            vos.add(convertToVo(e));
        }
        return vos;
    }

    private EcAccessMonitorLogVo convertToVo(EcAccessMonitorLog e) {
        EcAccessMonitorLogVo vo = new EcAccessMonitorLogVo();
        vo.setId(e.getId());
        vo.setUserId(e.getUserId());
        vo.setConfigId(e.getConfigId());
        vo.setSource(e.getSource());
        vo.setUrl(e.getUrl());
        vo.setWebsiteName(e.getWebsiteName());
        vo.setVisitor(e.getVisitor());
        if (e.getVisitTime() != null) {
            vo.setVisitTime(e.getVisitTime().toString());
        }
        // JSON 字符串还原为数组；解析失败降级为空而不影响整页数据
        if (StringUtils.isNotBlank(e.getKeywords())) {
            try {
                vo.setKeywords(JsonUtils.parseObject(e.getKeywords(), new TypeReference<List<String>>() {}));
            } catch (Exception ex) {
                log.debug("监控日志 keywords 反序列化失败: {}", e.getKeywords());
            }
        }
        vo.setThreatType(e.getThreatType());
        vo.setReason(e.getReason());
        vo.setUserAction(e.getUserAction());
        if (e.getCreateTime() != null) {
            vo.setCreateTime(e.getCreateTime().toString());
        }
        return vo;
    }
}
