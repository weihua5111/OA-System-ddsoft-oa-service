package org.flowengine.oaproject.task.application.service.impl;

import com.baomidou.mybatisplus.core.exceptions.MybatisPlusException;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import org.flowengine.oaproject.task.application.dto.OaTaskRecurrenceDTO;
import org.flowengine.oaproject.task.application.dto.OaTaskRecurrenceVO;
import org.flowengine.oaproject.task.application.service.OaTaskRecurrenceService;
import org.flowengine.oaproject.task.common.constant.OaTaskConstants;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskRecurrencePO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskRecurrenceMapper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 周期任务服务实现（B-P2-06）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Service
public class OaTaskRecurrenceServiceImpl implements OaTaskRecurrenceService {

    private final CollabTaskRecurrenceMapper recurrenceMapper;

    public OaTaskRecurrenceServiceImpl(CollabTaskRecurrenceMapper recurrenceMapper) {
        this.recurrenceMapper = recurrenceMapper;
    }

    @Override
    public List<OaTaskRecurrenceVO> listByTask(Long taskId) {
        return recurrenceMapper.selectList(Wrappers.<CollabTaskRecurrencePO>lambdaQuery()
                        .eq(CollabTaskRecurrencePO::getTaskId, taskId)
                        .orderByAsc(CollabTaskRecurrencePO::getId))
                .stream().map(OaTaskRecurrenceServiceImpl::toVO).collect(Collectors.toList());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(OaTaskRecurrenceDTO dto, Long userId) {
        CollabTaskRecurrencePO po = new CollabTaskRecurrencePO();
        applyDto(po, dto);
        po.setCreateBy(userId);
        po.setCreateTime(java.time.LocalDateTime.now());
        recurrenceMapper.insert(po);
        return po.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, OaTaskRecurrenceDTO dto, Long userId) {
        CollabTaskRecurrencePO po = getExisting(id);
        applyDto(po, dto);
        recurrenceMapper.updateById(po);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        CollabTaskRecurrencePO po = getExisting(id);
        recurrenceMapper.deleteById(po.getId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggle(Long id, Integer enabled) {
        CollabTaskRecurrencePO po = getExisting(id);
        po.setEnabled(Objects.equals(enabled, 1) ? 1 : 0);
        recurrenceMapper.updateById(po);
    }

    private void applyDto(CollabTaskRecurrencePO po, OaTaskRecurrenceDTO dto) {
        if (dto.taskId() != null) {
            po.setTaskId(dto.taskId());
        }
        if (dto.freq() != null) {
            po.setFreq(dto.freq());
        }
        po.setIntervalNum(dto.intervalNum() == null ? 1 : dto.intervalNum());
        po.setDayOfWeek(dto.dayOfWeek());
        po.setDayOfMonth(dto.dayOfMonth());
        po.setStartDate(dto.startDate());
        po.setEndDate(dto.endDate());
        po.setEnabled(dto.enabled() == null ? 1 : dto.enabled());
    }

    private CollabTaskRecurrencePO getExisting(Long id) {
        CollabTaskRecurrencePO po = recurrenceMapper.selectById(id);
        if (po == null) {
            throw new MybatisPlusException("周期任务不存在: id=" + id);
        }
        return po;
    }

    private static OaTaskRecurrenceVO toVO(CollabTaskRecurrencePO po) {
        return new OaTaskRecurrenceVO(po.getId(), po.getTaskId(), po.getFreq(),
                po.getIntervalNum(), po.getDayOfWeek(), po.getDayOfMonth(),
                po.getStartDate(), po.getEndDate(), po.getEnabled(), po.getCreateTime());
    }
}