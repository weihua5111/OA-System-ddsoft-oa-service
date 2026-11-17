package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrCertificate;
import org.flowengine.hr.domain.core.repository.HrCertificateRepository;
import org.flowengine.infrastructure.hr.mapper.HrCertificateMapper;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工证照仓储实现。
 * 20261117-chenweihua：显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 */
@RequiredArgsConstructor
@Repository
public class HrCertificateRepositoryImpl implements HrCertificateRepository {

    private final HrCertificateMapper mapper;

    private static final String NOT_DELETED = "0";
    private static final String DELETED = "1";

    @Override
    public HrCertificate selectById(Long id) {
        if (id == null) {
            return null;
        }
        LambdaQueryWrapper<HrCertificate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrCertificate::getId, id)
                .eq(HrCertificate::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return mapper.selectOne(wrapper);
    }

    @Override
    public PageResult<HrCertificate> selectPage(int pageNum, int pageSize, HrCertificate condition) {
        LambdaQueryWrapper<HrCertificate> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrCertificate::getCreateTime).orderByDesc(HrCertificate::getId);
        Page<HrCertificate> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords(), page.getTotal(), pageNum, pageSize);
    }

    @Override
    public Long insert(HrCertificate entity) {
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
    public int updateById(HrCertificate entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrCertificate> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrCertificate::getId, entity.getId())
                .eq(HrCertificate::getRevision, entity.getRevision())
                .eq(HrCertificate::getDelFlag, NOT_DELETED)
                .set(HrCertificate::getRevision, entity.getRevision() + 1)
                .set(HrCertificate::getUpdateTime, LocalDateTime.now())
                .set(HrCertificate::getUserId, entity.getUserId())
                .set(HrCertificate::getType, entity.getType())
                .set(HrCertificate::getCertNo, entity.getCertNo())
                .set(HrCertificate::getIssuer, entity.getIssuer())
                .set(HrCertificate::getIssueDate, entity.getIssueDate())
                .set(HrCertificate::getExpireDate, entity.getExpireDate())
                .set(HrCertificate::getAttachments, entity.getAttachments())
                .set(HrCertificate::getRemark, entity.getRemark())
                .set(HrCertificate::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrCertificate> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrCertificate::getId, ids)
                .eq(HrCertificate::getDelFlag, NOT_DELETED)
                .set(HrCertificate::getDelFlag, DELETED)
                .set(HrCertificate::getUpdateBy, operator)
                .set(HrCertificate::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrCertificate> buildWrapper(HrCertificate condition) {
        LambdaQueryWrapper<HrCertificate> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrCertificate::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrCertificate::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getType()), HrCertificate::getType, condition.getType())
                .eq(StringUtils.isNotBlank(condition.getCertNo()), HrCertificate::getCertNo, condition.getCertNo());
        return wrapper;
    }
}
