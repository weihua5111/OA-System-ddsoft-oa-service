package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.payroll.entity.HrPayrollDetail;
import org.flowengine.hr.domain.payroll.entity.HrPayrollRun;
import org.flowengine.hr.domain.payroll.repository.HrPayrollDetailRepository;
import org.flowengine.infrastructure.hr.mapper.HrPayrollDetailMapper;
import org.flowengine.infrastructure.hr.mapper.HrPayrollRunMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 薪酬核算明细仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除——
 * 签收/重算并发安全靠它兜底，调用方对返回 0 必须重读重试或报错，不得静默吞掉。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * taxProcess/items 为 JSON 整块 text，整块读写不作查询过滤；
 * selectByUserMonth 明细表无 month 列，借 HrPayrollRunMapper 两步查询（均带 del_flag='0'，零裸 SQL）。
 */
@RequiredArgsConstructor
@Repository
public class HrPayrollDetailRepositoryImpl implements HrPayrollDetailRepository {

    private final HrPayrollDetailMapper mapper;

    /** 工资条本人查询跨表取 month→runIds 用（同域 Mapper 直借，不引入注解 SQL/XML） */
    private final HrPayrollRunMapper runMapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrPayrollDetail selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrPayrollDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPayrollDetail::getId, id)
                .eq(HrPayrollDetail::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrPayrollDetail> selectPage(int pageNum, int pageSize, HrPayrollDetail condition) {
        LambdaQueryWrapper<HrPayrollDetail> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrPayrollDetail::getCreateTime).orderByDesc(HrPayrollDetail::getId);
        Page<HrPayrollDetail> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrPayrollDetail entity) {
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
    public int updateById(HrPayrollDetail entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrPayrollDetail> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrPayrollDetail::getId, entity.getId())
                .eq(HrPayrollDetail::getRevision, entity.getRevision())
                .eq(HrPayrollDetail::getDelFlag, NOT_DELETED)
                .set(HrPayrollDetail::getRevision, entity.getRevision() + 1)
                .set(HrPayrollDetail::getUpdateTime, LocalDateTime.now())
                .set(HrPayrollDetail::getRunId, entity.getRunId())
                .set(HrPayrollDetail::getUserId, entity.getUserId())
                .set(HrPayrollDetail::getGross, entity.getGross())
                .set(HrPayrollDetail::getSocialPersonal, entity.getSocialPersonal())
                .set(HrPayrollDetail::getHousingFundPersonal, entity.getHousingFundPersonal())
                .set(HrPayrollDetail::getTax, entity.getTax())
                .set(HrPayrollDetail::getOtherDeduction, entity.getOtherDeduction())
                .set(HrPayrollDetail::getNet, entity.getNet())
                .set(HrPayrollDetail::getTaxProcess, entity.getTaxProcess())
                .set(HrPayrollDetail::getItems, entity.getItems())
                .set(HrPayrollDetail::getReceipt, entity.getReceipt())
                .set(HrPayrollDetail::getReceiptTime, entity.getReceiptTime())
                .set(HrPayrollDetail::getRemark, entity.getRemark())
                .set(HrPayrollDetail::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrPayrollDetail> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrPayrollDetail::getId, ids)
                .eq(HrPayrollDetail::getDelFlag, NOT_DELETED)
                .set(HrPayrollDetail::getDelFlag, DELETED)
                .set(HrPayrollDetail::getUpdateBy, operator)
                .set(HrPayrollDetail::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    @Override
    public List<HrPayrollDetail> selectByRunId(Long runId) {
        if (runId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrPayrollDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPayrollDetail::getRunId, runId)
                .eq(HrPayrollDetail::getDelFlag, NOT_DELETED)
                .orderByAsc(HrPayrollDetail::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<HrPayrollDetail> selectByUserMonth(Long userId, String month) {
        if (userId == null || StringUtils.isBlank(month)) {
            return List.of();
        }
        // 第一步：按月份取未删除核算单 id（明细表无 month 列，跨表条件拆两步，零裸 SQL）
        LambdaQueryWrapper<HrPayrollRun> runWrapper = new LambdaQueryWrapper<>();
        runWrapper.select(HrPayrollRun::getId)
                .eq(HrPayrollRun::getMonth, month)
                .eq(HrPayrollRun::getDelFlag, NOT_DELETED);
        List<Long> runIds = runMapper.selectList(runWrapper).stream().map(HrPayrollRun::getId).toList();
        if (runIds.isEmpty()) {
            return List.of();
        }
        // 第二步：本人明细 IN runIds（run_id+user_id 部分唯一索引保证每单至多一条）
        LambdaQueryWrapper<HrPayrollDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPayrollDetail::getUserId, userId)
                .in(HrPayrollDetail::getRunId, runIds)
                .eq(HrPayrollDetail::getDelFlag, NOT_DELETED)
                .orderByDesc(HrPayrollDetail::getRunId)
                .orderByAsc(HrPayrollDetail::getId);
        return mapper.selectList(wrapper);
    }

    @Override
    public List<HrPayrollDetail> selectByUser(Long userId) {
        // B4-T2（20261117-chenweihua）：mine 全月份——无 month 条件直查本人明细，不桥接 run 表；
        // draft/孤儿排除由应用层 myPayslips 按 run 状态过滤（与 selectByUserMonth 消费口径一致）
        if (userId == null) {
            return List.of();
        }
        LambdaQueryWrapper<HrPayrollDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPayrollDetail::getUserId, userId)
                .eq(HrPayrollDetail::getDelFlag, NOT_DELETED)
                .orderByDesc(HrPayrollDetail::getRunId)
                .orderByAsc(HrPayrollDetail::getId);
        return mapper.selectList(wrapper);
    }

    private LambdaQueryWrapper<HrPayrollDetail> buildWrapper(HrPayrollDetail condition) {
        LambdaQueryWrapper<HrPayrollDetail> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrPayrollDetail::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getRunId() != null, HrPayrollDetail::getRunId, condition.getRunId())
                .eq(condition.getUserId() != null, HrPayrollDetail::getUserId, condition.getUserId())
                .eq(condition.getReceipt() != null, HrPayrollDetail::getReceipt, condition.getReceipt());
        return wrapper;
    }
}
