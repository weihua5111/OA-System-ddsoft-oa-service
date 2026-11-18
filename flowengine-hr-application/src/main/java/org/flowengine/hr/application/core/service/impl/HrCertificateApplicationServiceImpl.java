package org.flowengine.hr.application.core.service.impl;

import lombok.RequiredArgsConstructor;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.hr.application.core.cmd.HrCertificateCmd;
import org.flowengine.hr.application.core.query.HrCertificateQuery;
import org.flowengine.hr.application.core.service.HrCertificateApplicationService;
import org.flowengine.hr.application.core.support.HrAudit;
import org.flowengine.hr.application.core.support.HrDates;
import org.flowengine.hr.application.core.support.HrPages;
import org.flowengine.hr.domain.common.PageResult;
import org.flowengine.hr.domain.core.entity.HrCertificate;
import org.flowengine.hr.domain.core.repository.HrCertificateRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 证照应用服务实现。
 * 20261117-chenweihua：expireDate 是到期提醒依据，空串清空（长期有效）；userId 归属不可迁移。
 * 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，编辑 revision 回退先读值；乐观锁并发语义保留（WHERE revision，冲突仍抛）。
 */
@Service("hrCertificateApplicationService")
@RequiredArgsConstructor
public class HrCertificateApplicationServiceImpl implements HrCertificateApplicationService {

    private final HrCertificateRepository certificateRepository;

    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "证照不存在或已删除";

    @Override
    public PageResult<HrCertificate> page(int pageNum, int pageSize, HrCertificateQuery query) {
        int num = HrPages.num(pageNum);
        int size = HrPages.size(pageSize);
        HrCertificate condition = new HrCertificate();
        if (query != null) {
            condition.setUserId(query.getUserId());
            condition.setType(query.getType());
            condition.setCertNo(query.getCertNo());
        }
        return certificateRepository.selectPage(num, size, condition);
    }

    @Override
    public HrCertificate detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(HrCertificateCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("证照信息不能为空");
        }
        if (cmd.getUserId() == null) {
            throw new ServiceException("请选择员工");
        }
        if (StringUtils.isBlank(cmd.getType())) {
            throw new ServiceException("请填写证照类型");
        }
        LocalDate issueDate = HrDates.parse(cmd.getIssueDate(), "发证");
        LocalDate expireDate = HrDates.parse(cmd.getExpireDate(), "到期");
        validateDateOrder(issueDate, expireDate);
        LocalDateTime now = LocalDateTime.now();
        String operator = HrAudit.userIdStr();
        HrCertificate entity = new HrCertificate();
        entity.setUserId(cmd.getUserId());
        entity.setType(cmd.getType().trim());
        entity.setCertNo(cmd.getCertNo());
        entity.setIssuer(cmd.getIssuer());
        entity.setIssueDate(issueDate);
        entity.setExpireDate(expireDate);
        entity.setAttachments(cmd.getAttachments());
        entity.setRemark(cmd.getRemark());
        entity.setDelFlag(FLAG_OFF);
        entity.setRevision(0);
        entity.setCreateBy(operator);
        entity.setCreateTime(now);
        entity.setUpdateBy(operator);
        entity.setUpdateTime(now);
        return certificateRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(HrCertificateCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("证照 id 不能为空");
        }
        HrCertificate exist = requireExists(cmd.getId());
        if (StringUtils.isBlank(cmd.getType())) {
            throw new ServiceException("请填写证照类型");
        }
        // 先读后改：不碰 userId；expireDate 空串清空（长期有效）
        exist.setType(cmd.getType().trim());
        if (cmd.getCertNo() != null) {
            exist.setCertNo(cmd.getCertNo());
        }
        if (cmd.getIssuer() != null) {
            exist.setIssuer(cmd.getIssuer());
        }
        if (cmd.getIssueDate() != null) {
            exist.setIssueDate(HrDates.parse(cmd.getIssueDate(), "发证"));
        }
        if (cmd.getExpireDate() != null) {
            exist.setExpireDate(HrDates.parse(cmd.getExpireDate(), "到期"));
        }
        if (cmd.getAttachments() != null) {
            exist.setAttachments(cmd.getAttachments());
        }
        if (cmd.getRemark() != null) {
            exist.setRemark(cmd.getRemark());
        }
        validateDateOrder(exist.getIssueDate(), exist.getExpireDate());
        // 20261117-chenweihua B4-T4：冻结 DTO 无 revision 字段，null 回退先读值；WHERE revision 乐观锁并发语义保留（冲突仍抛）
        exist.setRevision(cmd.getRevision() != null ? cmd.getRevision() : exist.getRevision());
        exist.setUpdateBy(HrAudit.userIdStr());
        exist.setUpdateTime(LocalDateTime.now());
        if (certificateRepository.updateById(exist) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的证照");
        }
        certificateRepository.deleteByIds(ids, HrAudit.userIdStr());
    }

    private HrCertificate requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("证照 id 不能为空");
        }
        HrCertificate exist = certificateRepository.selectById(id);
        if (exist == null) {
            throw new ServiceException(NOT_FOUND);
        }
        return exist;
    }

    private void validateDateOrder(LocalDate issueDate, LocalDate expireDate) {
        if (issueDate != null && expireDate != null && issueDate.isAfter(expireDate)) {
            throw new ServiceException("发证日期不能晚于到期日期");
        }
    }
}