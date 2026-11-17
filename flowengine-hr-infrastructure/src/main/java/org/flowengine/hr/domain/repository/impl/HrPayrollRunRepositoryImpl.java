package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.repository.HrPayrollRunRepository;
import org.flowengine.infrastructure.hr.mapper.HrPayrollRunMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 薪酬核算单仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 状态机推进并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * scopeDeptIds/voucher 为 JSON 整块 text，整块读写不作查询过滤；
 * FR-PAY-06 同期间同范围唯一有效核算单由应用层幂等校验（selectByMonth 供其重查）。
 */
@RequiredArgsConstructor
@Repository
public class HrPayrollRunRepositoryImpl implements HrPayrollRunRepository {

    private final HrPayrollRunMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrPayrollRun selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrPayrollRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPayrollRun::getId, id)
                .eq(HrPayrollRun::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrPayrollRun> selectPage(int pageNum, int pageSize, HrPayrollRun condition) {
        LambdaQueryWrapper<HrPayrollRun> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrPayrollRun::getCreateTime).orderByDesc(HrPayrollRun::getId);
        Page<HrPayrollRun> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrPayrollRun entity) {
        if (entity.getDelFlag() == null) {
            entity.setDelFlag(NOT_DELETED);
        }
        if (entity.getRevision() == null) {
            entity.setRevision(0);
        }
        if (entity.getCreateTime() == null) {
            entity.setCreateTime(LocalDateTime.now());
        }
        mapper.insert(entity);
        return entity.getId();
    }

    @Override
    public int updateById(HrPayrollRun entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrPayrollRun> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrPayrollRun::getId, entity.getId())
                .eq(HrPayrollRun::getRevision, entity.getRevision())
                .eq(HrPayrollRun::getDelFlag, NOT_DELETED)
                .set(HrPayrollRun::getRevision, entity.getRevision() + 1)
                .set(HrPayrollRun::getUpdateTime, LocalDateTime.now())
                .set(HrPayrollRun::getMonth, entity.getMonth())
                .set(HrPayrollRun::getScopeDeptIds, entity.getScopeDeptIds())
                .set(HrPayrollRun::getStatus, entity.getStatus())
                .set(HrPayrollRun::getProcessInstanceId, entity.getProcessInstanceId())
                .set(HrPayrollRun::getPaidTime, entity.getPaidTime())
                .set(HrPayrollRun::getVoucher, entity.getVoucher())
                .set(HrPayrollRun::getRemark, entity.getRemark())
                .set(HrPayrollRun::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrPayrollRun> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrPayrollRun::getId, ids)
                .eq(HrPayrollRun::getDelFlag, NOT_DELETED)
                .set(HrPayrollRun::getDelFlag, DELETED)
                .set(HrPayrollRun::getUpdateBy, operator)
                .set(HrPayrollRun::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrPayrollRun> selectByMonth(String month) {
        if (StringUtils.isBlank(month)) {
            return List.of();
        }
        LambdaQueryWrapper<HrPayrollRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPayrollRun::getMonth, month)
                .eq(HrPayrollRun::getDelFlag, NOT_DELETED)
                .orderByDesc(HrPayrollRun::getCreateTime)
                .orderByDesc(HrPayrollRun::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrPayrollRun> buildWrapper(HrPayrollRun condition) {
        LambdaQueryWrapper<HrPayrollRun> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPayrollRun::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(StringUtils.isNotBlank(condition.getMonth()), HrPayrollRun::getMonth, condition.getMonth())
                .eq(StringUtils.isNotBlank(condition.getStatus()), HrPayrollRun::getStatus, condition.getStatus())
                .eq(StringUtils.isNotBlank(condition.getProcessInstanceId()), HrPayrollRun::getProcessInstanceId, condition.getProcessInstanceId());
        return wrapper;
    }
}
