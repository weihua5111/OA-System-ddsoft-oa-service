package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerTrainingCmd;
import org.flowengine.partner.application.service.FePartnerTrainingService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerTraining;
import org.flowengine.partner.domain.query.FePartnerTrainingQuery;
import org.flowengine.partner.domain.repository.FePartnerTrainingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 培训记录快照应用服务实现（契约 05 卷 §5.1 桥接 training / 附录 A.30，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；partner/course 为名称文本（非 id 引用）。
 * 必填口径按 DDL NN 列（partner/course）；score 缺省 0、certified 缺省 false、date 可空；
 * 修改部分更新 + version 乐观锁。
 */
@Slf4j
@Service("partnerTrainingService")
@RequiredArgsConstructor
public class FePartnerTrainingServiceImpl implements FePartnerTrainingService {

    private final FePartnerTrainingRepository trainingRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "培训记录不存在或已删除";
    private static final String SCOPE_LABEL = "培训记录";

    @Override
    public PageResult<FePartnerTraining> page(int pageNum, int pageSize, FePartnerTrainingQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerTrainingQuery q = query == null ? new FePartnerTrainingQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return trainingRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerTraining detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerTrainingCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("培训记录信息不能为空");
        }
        requireText(cmd.getPartner(), "伙伴名称为必填项");
        requireText(cmd.getCourse(), "课程名称为必填项");

        FePartnerTraining entity = new FePartnerTraining();
        entity.setPartner(cmd.getPartner().trim());
        entity.setCourse(cmd.getCourse().trim());
        entity.setScore(cmd.getScore() == null ? BigDecimal.ZERO : cmd.getScore());
        entity.setCertified(cmd.getCertified() != null && cmd.getCertified());
        entity.setDate(cmd.getDate());
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return trainingRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerTrainingCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("培训记录 id 不能为空");
        }
        FePartnerTraining entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartner() != null) {
            requireText(cmd.getPartner(), "伙伴名称为必填项");
            entity.setPartner(cmd.getPartner().trim());
        }
        if (cmd.getCourse() != null) {
            requireText(cmd.getCourse(), "课程名称为必填项");
            entity.setCourse(cmd.getCourse().trim());
        }
        if (cmd.getScore() != null) {
            entity.setScore(cmd.getScore());
        }
        if (cmd.getCertified() != null) {
            entity.setCertified(cmd.getCertified());
        }
        if (cmd.getDate() != null) {
            entity.setDate(cmd.getDate());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (trainingRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的培训记录");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        trainingRepository.deleteByIds(ids);
    }

    // ==================== 私有辅助 ====================

    private FePartnerTraining requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("培训记录 id 不能为空");
        }
        FePartnerTraining entity = trainingRepository.selectById(id);
        if (entity == null) {
            throw new ServiceException(NOT_FOUND);
        }
        PartnerDocScopeGuard.assertScope(entity.getId(), entity.getOwnerId(), entity.getDeptId(), SCOPE_LABEL);
        return entity;
    }

    private void requireText(String value, String message) {
        if (StringUtils.isBlank(value)) {
            throw new ServiceException(message);
        }
    }

    private void assertVersion(Integer current, Integer incoming) {
        if (incoming == null || !incoming.equals(current)) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    private int normalizePageNum(int pageNum) {
        return pageNum < 1 ? 1 : pageNum;
    }

    private int normalizePageSize(int pageSize) {
        int size = pageSize < 1 ? DEFAULT_PAGE_SIZE : pageSize;
        return Math.min(size, MAX_PAGE_SIZE);
    }

    private void fillOwnerFromLogin(FePartnerTraining e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerTraining e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerTraining e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}