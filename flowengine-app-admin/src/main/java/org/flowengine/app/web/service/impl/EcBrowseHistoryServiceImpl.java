package org.flowengine.app.web.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.app.web.domain.bo.EcBrowseHistoryBo;
import org.flowengine.app.web.domain.entity.EcBrowseHistory;
import org.flowengine.app.web.domain.vo.EcBrowseHistoryVo;
import org.flowengine.app.web.mapper.EcBrowseHistoryMapper;
import org.flowengine.app.web.service.IEcBrowseHistoryService;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * 浏览历史服务实现
 * <p>数据隔离依据 LoginHelper.getUserId()；上限 500 条采用查询后内存裁剪，
 * 与现有 newtab 模块的内存分页口径保持一致。</p>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class EcBrowseHistoryServiceImpl extends ServiceImpl<EcBrowseHistoryMapper, EcBrowseHistory>
        implements IEcBrowseHistoryService {

    @Override
    public List<EcBrowseHistoryVo> listByCurrentUser(EcBrowseHistoryBo bo) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<EcBrowseHistory> wrapper = buildWrapper(userId, bo);
        wrapper.orderByDesc(EcBrowseHistory::getVisitTime).orderByDesc(EcBrowseHistory::getId);
        return convertToVoList(baseMapper.selectList(wrapper));
    }

    @Override
    public Page<EcBrowseHistoryVo> pageByCurrentUser(EcBrowseHistoryBo bo, int pageNum, int pageSize) {
        Long userId = LoginHelper.getUserId();
        LambdaQueryWrapper<EcBrowseHistory> wrapper = buildWrapper(userId, bo);
        wrapper.orderByDesc(EcBrowseHistory::getVisitTime).orderByDesc(EcBrowseHistory::getId);
        Page<EcBrowseHistory> entityPage = baseMapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        Page<EcBrowseHistoryVo> voPage =
                new Page<>(entityPage.getCurrent(), entityPage.getSize(), entityPage.getTotal());
        voPage.setRecords(convertToVoList(entityPage.getRecords()));
        return voPage;
    }

    private LambdaQueryWrapper<EcBrowseHistory> buildWrapper(Long userId, EcBrowseHistoryBo bo) {
        LambdaQueryWrapper<EcBrowseHistory> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(EcBrowseHistory::getUserId, userId);
        if (bo != null && StringUtils.isNotBlank(bo.getKeyword())) {
            wrapper.and(w -> w.like(EcBrowseHistory::getTitle, bo.getKeyword())
                    .or().like(EcBrowseHistory::getUrl, bo.getKeyword()));
        }
        applyDateRange(wrapper, bo);
        return wrapper;
    }

    @Override
    public boolean record(EcBrowseHistoryBo bo) {
        Long userId = LoginHelper.getUserId();
        EcBrowseHistory existing = baseMapper.selectOne(new LambdaQueryWrapper<EcBrowseHistory>()
                .eq(EcBrowseHistory::getUserId, userId)
                .eq(EcBrowseHistory::getUrl, bo.getUrl())
                .last("LIMIT 1"));
        if (existing != null) {
            // 同 URL 再访问只刷新时间，不产生重复行
            existing.setVisitTime(LocalDateTime.now());
            existing.setUpdateTime(LocalDateTime.now());
            if (StringUtils.isNotBlank(bo.getTitle())) {
                existing.setTitle(bo.getTitle());
            }
            return baseMapper.updateById(existing) > 0;
        }
        EcBrowseHistory entity = new EcBrowseHistory();
        entity.setUserId(userId);
        entity.setUrl(bo.getUrl());
        entity.setTitle(StringUtils.isBlank(bo.getTitle()) ? bo.getUrl() : bo.getTitle());
        entity.setVisitTime(LocalDateTime.now());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateTime(LocalDateTime.now());
        return baseMapper.insert(entity) > 0;
    }

    @Override
    public boolean delete(Long id) {
        if (id == null) {
            return false;
        }
        Long userId = LoginHelper.getUserId();
        return baseMapper.delete(new LambdaQueryWrapper<EcBrowseHistory>()
                .eq(EcBrowseHistory::getId, id)
                .eq(EcBrowseHistory::getUserId, userId)) > 0;
    }

    @Override
    public boolean clear() {
        Long userId = LoginHelper.getUserId();
        return baseMapper.delete(new LambdaQueryWrapper<EcBrowseHistory>()
                .eq(EcBrowseHistory::getUserId, userId)) >= 0;
    }

    @Override
    public boolean trim(int keepCount) {
        if (keepCount < 0) {
            return false;
        }
        Long userId = LoginHelper.getUserId();
        // keepCount=0 即清空语义，直接删全部，不走边界查询（否则 OFFSET 0 会保留最新一条）
        if (keepCount == 0) {
            baseMapper.delete(new LambdaQueryWrapper<EcBrowseHistory>()
                    .eq(EcBrowseHistory::getUserId, userId));
            return true;
        }
        // count 先行：未超限直接返回，避免任何数据载入
        Long total = baseMapper.selectCount(new LambdaQueryWrapper<EcBrowseHistory>()
                .eq(EcBrowseHistory::getUserId, userId));
        if (total == null || total <= keepCount) {
            return true;
        }
        // 只取边界行时间戳（LIMIT 1 + OFFSET），不在内存装全量 id：
        // 排序口径与 listByCurrentUser 一致（visitTime DESC, id DESC），OFFSET=keepCount 即第 keepCount+1 条
        EcBrowseHistory boundary = baseMapper.selectList(new LambdaQueryWrapper<EcBrowseHistory>()
                .select(EcBrowseHistory::getVisitTime, EcBrowseHistory::getId)
                .eq(EcBrowseHistory::getUserId, userId)
                .orderByDesc(EcBrowseHistory::getVisitTime)
                .orderByDesc(EcBrowseHistory::getId)
                .last("LIMIT 1 OFFSET " + keepCount))
                .stream().findFirst().orElse(null);
        if (boundary == null) {
            return true;
        }
        // 边界行 B 本身也要删（B 是排序后第 keepCount+1 行，属于"更早"侧）：
        // 删除条件 time < B.time，或 time == B.time 且 id <= B.id（id 并列时与排序口径一致）
        baseMapper.delete(new LambdaQueryWrapper<EcBrowseHistory>()
                .eq(EcBrowseHistory::getUserId, userId)
                .and(w -> w.lt(EcBrowseHistory::getVisitTime, boundary.getVisitTime())
                        .or(o -> o.eq(EcBrowseHistory::getVisitTime, boundary.getVisitTime())
                                .le(EcBrowseHistory::getId, boundary.getId()))));
        return true;
    }

    /** 可选日期区间过滤；非法日期直接忽略条件而非报错，与前端「筛选项可空」语义一致 */
    private void applyDateRange(LambdaQueryWrapper<EcBrowseHistory> wrapper, EcBrowseHistoryBo bo) {
        if (bo == null) {
            return;
        }
        if (StringUtils.isNotBlank(bo.getStartDate())) {
            try {
                wrapper.ge(EcBrowseHistory::getVisitTime, LocalDate.parse(bo.getStartDate()).atStartOfDay());
            } catch (DateTimeParseException ignored) {
                log.debug("浏览历史起始日期格式非法: {}", bo.getStartDate());
            }
        }
        if (StringUtils.isNotBlank(bo.getEndDate())) {
            try {
                wrapper.le(EcBrowseHistory::getVisitTime, LocalDate.parse(bo.getEndDate()).atTime(LocalTime.MAX));
            } catch (DateTimeParseException ignored) {
                log.debug("浏览历史结束日期格式非法: {}", bo.getEndDate());
            }
        }
    }

    private List<EcBrowseHistoryVo> convertToVoList(List<EcBrowseHistory> list) {
        List<EcBrowseHistoryVo> vos = new ArrayList<>();
        for (EcBrowseHistory e : list) {
            EcBrowseHistoryVo vo = new EcBrowseHistoryVo();
            vo.setId(e.getId());
            vo.setUserId(e.getUserId());
            vo.setTitle(e.getTitle());
            vo.setUrl(e.getUrl());
            if (e.getVisitTime() != null) {
                vo.setVisitTime(e.getVisitTime().toString());
            }
            if (e.getCreateTime() != null) {
                vo.setCreateTime(e.getCreateTime().toString());
            }
            vos.add(vo);
        }
        return vos;
    }
}
