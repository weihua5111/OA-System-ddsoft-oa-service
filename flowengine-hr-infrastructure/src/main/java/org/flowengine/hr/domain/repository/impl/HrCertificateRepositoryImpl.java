package org.flowengine.hr.domain.repository.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.domain.model.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrCertificate;
import org.flowengine.hr.domain.core.repository.HrCertificateRepository;
import org.flowengine.infrastructure.hr.mapper.HrCertificateMapper;
import org.flowengine.infrastructure.hr.persistence.HrCertificatePO;
import org.flowengine.infrastructure.hr.persistence.converter.HrCertificateConverter;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 员工证照仓储实现。
 * 显式 del_flag 条件与显式逻辑删除（不加 @TableLogic）；
 * 乐观锁显式 WHERE revision=? 且 SET revision+1（不加 @Version），返回 0 即版本冲突或已删除。
 * updateById 是整行更新（业务列全量 SET，null 覆盖），调用方必须先读后改。
 * M4 H2：Mapper 挂 HrCertificatePO，经 HrCertificateConverter 出入；端口签名与 SQL 口径不变。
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
        LambdaQueryWrapper<HrCertificatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrCertificatePO::getId, id)
                .eq(HrCertificatePO::getDelFlag, NOT_DELETED)
                .last("LIMIT 1");
        return HrCertificateConverter.toDomain(mapper.selectOne(wrapper));
    }

    @Override
    public PageResult<HrCertificate> selectPage(int pageNum, int pageSize, HrCertificate condition) {
        LambdaQueryWrapper<HrCertificatePO> wrapper = buildWrapper(condition);
        wrapper.orderByDesc(HrCertificatePO::getCreateTime).orderByDesc(HrCertificatePO::getId);
        Page<HrCertificatePO> page = mapper.selectPage(new Page<>(pageNum, pageSize), wrapper);
        return PageResult.of(page.getRecords().stream().map(HrCertificateConverter::toDomain).toList(), page.getTotal(), pageNum, pageSize);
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
        HrCertificatePO po = HrCertificateConverter.toPO(entity);
        mapper.insert(po);
        entity.setId(po.getId());
        return entity.getId();
    }

    @Override
    public int updateById(HrCertificate entity) {
        if (entity == null || entity.getId() == null || entity.getRevision() == null) {
            return 0;
        }
        LambdaUpdateWrapper<HrCertificatePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.eq(HrCertificatePO::getId, entity.getId())
                .eq(HrCertificatePO::getRevision, entity.getRevision())
                .eq(HrCertificatePO::getDelFlag, NOT_DELETED)
                .set(HrCertificatePO::getRevision, entity.getRevision() + 1)
                .set(HrCertificatePO::getUpdateTime, LocalDateTime.now())
                .set(HrCertificatePO::getUserId, entity.getUserId())
                .set(HrCertificatePO::getType, entity.getType())
                .set(HrCertificatePO::getCertNo, entity.getCertNo())
                .set(HrCertificatePO::getIssuer, entity.getIssuer())
                .set(HrCertificatePO::getIssueDate, entity.getIssueDate())
                .set(HrCertificatePO::getExpireDate, entity.getExpireDate())
                .set(HrCertificatePO::getAttachments, entity.getAttachments())
                .set(HrCertificatePO::getRemark, entity.getRemark())
                .set(HrCertificatePO::getUpdateBy, entity.getUpdateBy());
        return mapper.update(null, wrapper);
    }

    @Override
    public int deleteByIds(List<Long> ids, String operator) {
        if (ids == null || ids.isEmpty()) {
            return 0;
        }
        LambdaUpdateWrapper<HrCertificatePO> wrapper = new LambdaUpdateWrapper<>();
        wrapper.in(HrCertificatePO::getId, ids)
                .eq(HrCertificatePO::getDelFlag, NOT_DELETED)
                .set(HrCertificatePO::getDelFlag, DELETED)
                .set(HrCertificatePO::getUpdateBy, operator)
                .set(HrCertificatePO::getUpdateTime, LocalDateTime.now());
        return mapper.update(null, wrapper);
    }

    private LambdaQueryWrapper<HrCertificatePO> buildWrapper(HrCertificate condition) {
        LambdaQueryWrapper<HrCertificatePO> wrapper = new LambdaQueryWrapper<>();
        wrapper.eq(HrCertificatePO::getDelFlag, NOT_DELETED);
        if (condition == null) {
            return wrapper;
        }
        wrapper
                .eq(condition.getUserId() != null, HrCertificatePO::getUserId, condition.getUserId())
                .eq(StringUtils.isNotBlank(condition.getType()), HrCertificatePO::getType, condition.getType())
                .eq(StringUtils.isNotBlank(condition.getCertNo()), HrCertificatePO::getCertNo, condition.getCertNo());
        return wrapper;
    }
}
