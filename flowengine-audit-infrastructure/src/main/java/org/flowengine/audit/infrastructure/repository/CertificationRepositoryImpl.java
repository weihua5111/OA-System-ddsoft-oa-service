package org.flowengine.audit.infrastructure.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.flowengine.audit.domain.model.entity.CertControl;
import org.flowengine.audit.domain.model.entity.Certification;
import org.flowengine.audit.domain.repository.CertificationRepository;
import org.flowengine.audit.infrastructure.dataobject.AuditCertControlDO;
import org.flowengine.audit.infrastructure.dataobject.AuditCertificationDO;
import org.flowengine.audit.infrastructure.mapper.AuditCertControlMapper;
import org.flowengine.audit.infrastructure.mapper.AuditCertificationMapper;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Repository;

import java.util.List;

/** 认证 + 认证-控制映射仓储实现。 */
@Repository("auditCertificationRepositoryImpl")
@RequiredArgsConstructor
public class CertificationRepositoryImpl implements CertificationRepository {

    private final AuditCertificationMapper certificationMapper;

    private final AuditCertControlMapper certControlMapper;

    @Override
    public List<Certification> listAll() {
        List<AuditCertificationDO> rows = certificationMapper.selectList(Wrappers.<AuditCertificationDO>lambdaQuery()
                .eq(AuditCertificationDO::getIsDeleted, 0)
                .orderByAsc(AuditCertificationDO::getCertCode));
        return rows.stream().map(CertificationRepositoryImpl::toEntity).toList();
    }

    @Override
    public Certification findById(String id) {
        AuditCertificationDO row = certificationMapper.selectOne(Wrappers.<AuditCertificationDO>lambdaQuery()
                .eq(AuditCertificationDO::getId, id).eq(AuditCertificationDO::getIsDeleted, 0));
        return row == null ? null : toEntity(row);
    }

    @Override
    public List<CertControl> listControls(String certId) {
        List<AuditCertControlDO> rows = certControlMapper.selectList(Wrappers.<AuditCertControlDO>lambdaQuery()
                .eq(AuditCertControlDO::getIsDeleted, 0)
                .eq(AuditCertControlDO::getCertId, certId)
                .orderByAsc(AuditCertControlDO::getSort));
        return rows.stream().map(CertificationRepositoryImpl::toControlEntity).toList();
    }

    private static Certification toEntity(AuditCertificationDO row) {
        Certification entity = new Certification();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }

    private static CertControl toControlEntity(AuditCertControlDO row) {
        CertControl entity = new CertControl();
        BeanUtils.copyProperties(row, entity);
        return entity;
    }
}
