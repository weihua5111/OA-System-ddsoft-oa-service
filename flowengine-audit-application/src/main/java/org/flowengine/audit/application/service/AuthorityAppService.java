package org.flowengine.audit.application.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.audit.application.dto.AuthorityItemCmd;
import org.flowengine.audit.application.dto.AuthorityMatrixCmd;
import org.flowengine.audit.application.dto.AuthorityMatrixDetail;
import org.flowengine.audit.application.support.AuditCodeGenerator;
import org.flowengine.audit.application.support.AuditOpLogger;
import org.flowengine.audit.domain.model.entity.AuthorityItem;
import org.flowengine.audit.domain.model.entity.AuthorityMatrix;
import org.flowengine.audit.domain.model.enums.ProcessStatus;
import org.flowengine.audit.domain.model.query.AuthorityQuery;
import org.flowengine.audit.domain.model.query.PageData;
import org.flowengine.audit.domain.repository.AuthorityRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * 授权矩阵应用服务：矩阵主档版本化维护、事项明细（金额区间/层级/岗位/会签/审批天数）、授权查询。
 */
@Service
@RequiredArgsConstructor
public class AuthorityAppService {

    private static final Set<String> STATUSES = Set.of(
            ProcessStatus.DRAFT.getCode(), ProcessStatus.ACTIVE.getCode(), ProcessStatus.ARCHIVED.getCode());

    private final AuthorityRepository authorityRepository;

    private final AuditCodeGenerator codeGenerator;

    private final AuditOpLogger opLogger;

    public PageData<AuthorityMatrix> page(AuthorityQuery query) {
        return authorityRepository.page(query == null ? new AuthorityQuery() : query);
    }

    public AuthorityMatrixDetail detail(String id) {
        AuthorityMatrix matrix = requireMatrix(id);
        List<AuthorityItem> items = authorityRepository.listItems(id);
        return new AuthorityMatrixDetail(matrix, items);
    }

    public List<AuthorityItem> listItems(String matrixId) {
        requireMatrix(matrixId);
        return authorityRepository.listItems(matrixId);
    }

    /** 按金额与组织层级查询现行矩阵中匹配的授权事项（未命中返回空列表）。 */
    public List<AuthorityItem> resolve(BigDecimal amount, String orgLevel) {
        List<AuthorityItem> all = authorityRepository.listItems(activeMatrixId());
        return all.stream()
                .filter(item -> withinAmount(item, amount))
                .filter(item -> !hasText(orgLevel) || !hasText(item.getOrgLevel()) || item.getOrgLevel().equals(orgLevel.trim()))
                .toList();
    }

    @Transactional
    public AuthorityMatrix createMatrix(AuthorityMatrixCmd cmd, String operator) {
        String name = requireName(cmd.name());
        String code = hasText(cmd.code()) ? cmd.code().trim() : codeGenerator.nextAuthority();
        if (authorityRepository.findMatrixByCode(code) != null) {
            throw new ServiceException("AUD-AM-409 授权矩阵编码已存在：" + code, 409);
        }
        LocalDateTime now = LocalDateTime.now();
        AuthorityMatrix matrix = new AuthorityMatrix();
        matrix.setId(newId());
        matrix.setCode(code);
        matrix.setName(name);
        matrix.setVersionNo(cmd.versionNo() == null ? 1 : cmd.versionNo());
        matrix.setEffectiveDate(cmd.effectiveDate());
        matrix.setApprovalLevel(cmd.approvalLevel());
        matrix.setStatus(requireStatus(cmd.status()));
        matrix.setOwnerId(cmd.ownerId());
        matrix.setOwnerName(cmd.ownerName());
        matrix.setRemark(cmd.remark());
        matrix.setCreatedBy(operator);
        matrix.setCreatedAt(now);
        matrix.setUpdatedBy(operator);
        matrix.setUpdatedAt(now);
        matrix.setVersion(1);
        authorityRepository.insertMatrix(matrix);
        opLogger.log("AUTHORITY", "MATRIX_CREATE", matrix.getId(), code, "新增授权矩阵：" + name, null, operator);
        return matrix;
    }

    @Transactional
    public void updateMatrix(String id, AuthorityMatrixCmd cmd, String operator) {
        AuthorityMatrix matrix = requireMatrix(id);
        if (ProcessStatus.ARCHIVED.getCode().equals(matrix.getStatus())) {
            throw new ServiceException("AUD-AM-409 已归档的授权矩阵不可修改", 409);
        }
        matrix.setName(requireName(cmd.name()));
        if (cmd.versionNo() != null) {
            matrix.setVersionNo(cmd.versionNo());
        }
        matrix.setEffectiveDate(cmd.effectiveDate());
        matrix.setApprovalLevel(cmd.approvalLevel());
        if (hasText(cmd.status())) {
            matrix.setStatus(requireStatus(cmd.status()));
        }
        matrix.setOwnerId(cmd.ownerId());
        matrix.setOwnerName(cmd.ownerName());
        matrix.setRemark(cmd.remark());
        matrix.setUpdatedBy(operator);
        matrix.setUpdatedAt(LocalDateTime.now());
        authorityRepository.updateMatrix(matrix);
        opLogger.log("AUTHORITY", "MATRIX_UPDATE", id, matrix.getCode(), "修改授权矩阵：" + matrix.getName(), null, operator);
    }

    @Transactional
    public void deleteMatrix(String id, String operator) {
        AuthorityMatrix matrix = requireMatrix(id);
        authorityRepository.softDeleteMatrix(id);
        opLogger.log("AUTHORITY", "MATRIX_DELETE", id, matrix.getCode(), "删除授权矩阵：" + matrix.getName(), null, operator);
    }

    @Transactional
    public AuthorityItem saveItem(String matrixId, AuthorityItemCmd cmd, String operator) {
        requireMatrix(matrixId);
        if (!hasText(cmd.itemName())) {
            throw new ServiceException("AUD-AM-400 授权事项名称不能为空", 400);
        }
        Integer countersign = cmd.countersign() == null ? 0 : cmd.countersign();
        if (countersign != 0 && countersign != 1) {
            throw new ServiceException("AUD-AM-400 会签标识只能为 0 或 1", 400);
        }
        AuthorityItem item = hasText(cmd.id()) ? authorityRepository.findItemById(cmd.id().trim()) : null;
        boolean creating = item == null;
        if (creating) {
            item = new AuthorityItem();
            item.setMatrixId(matrixId);
            item.setApprovalDays(cmd.approvalDays() == null ? 1 : cmd.approvalDays());
        }
        item.setItemName(cmd.itemName().trim());
        item.setAmountMin(cmd.amountMin() == null ? BigDecimal.ZERO : cmd.amountMin());
        item.setAmountMax(cmd.amountMax());
        item.setOrgLevel(cmd.orgLevel());
        item.setApprovalPost(cmd.approvalPost());
        item.setCountersign(countersign);
        item.setCountersignPost(countersignPost(countersign, cmd.countersignPost()));
        if (cmd.approvalDays() != null) {
            item.setApprovalDays(cmd.approvalDays());
        }
        item.setSort(cmd.sort() == null ? (int) authorityRepository.countItems(matrixId) + 1 : cmd.sort());
        item.setRemark(cmd.remark());
        item.setUpdatedBy(operator);
        authorityRepository.saveItem(item);
        opLogger.log("AUTHORITY", creating ? "ITEM_CREATE" : "ITEM_UPDATE", item.getId(), null,
                (creating ? "新增" : "修改") + "授权事项：" + item.getItemName(), null, operator);
        return item;
    }

    @Transactional
    public void removeItem(String itemId, String operator) {
        AuthorityItem item = authorityRepository.findItemById(itemId);
        if (item == null) {
            throw new ServiceException("AUD-AM-404 授权事项不存在", 404);
        }
        authorityRepository.softDeleteItem(itemId);
        opLogger.log("AUTHORITY", "ITEM_DELETE", itemId, null, "移除授权事项：" + item.getItemName(), null, operator);
    }

    private String activeMatrixId() {
        PageData<AuthorityMatrix> page = authorityRepository.page(new AuthorityQuery());
        return page.getRows().stream()
                .filter(m -> ProcessStatus.ACTIVE.getCode().equals(m.getStatus()))
                .map(AuthorityMatrix::getId)
                .findFirst()
                .orElse(page.getRows().isEmpty() ? null : page.getRows().get(0).getId());
    }

    private static boolean withinAmount(AuthorityItem item, BigDecimal amount) {
        if (amount == null) {
            return true;
        }
        if (item.getAmountMin() != null && amount.compareTo(item.getAmountMin()) < 0) {
            return false;
        }
        return item.getAmountMax() == null || amount.compareTo(item.getAmountMax()) <= 0;
    }

    private static String countersignPost(int countersign, String post) {
        if (countersign == 1) {
            if (!hasText(post)) {
                throw new ServiceException("AUD-AM-400 会签岗位不能为空", 400);
            }
            return post.trim();
        }
        return null;
    }

    private AuthorityMatrix requireMatrix(String id) {
        AuthorityMatrix matrix = authorityRepository.findMatrixById(id);
        if (matrix == null) {
            throw new ServiceException("AUD-AM-404 授权矩阵不存在", 404);
        }
        return matrix;
    }

    private static String requireName(String name) {
        if (!hasText(name)) {
            throw new ServiceException("AUD-AM-400 矩阵名称不能为空", 400);
        }
        return name.trim();
    }

    private static String requireStatus(String status) {
        if (!hasText(status)) {
            return ProcessStatus.DRAFT.getCode();
        }
        String value = status.trim();
        if (!STATUSES.contains(value)) {
            throw new ServiceException("AUD-AM-400 矩阵状态仅支持 DRAFT/ACTIVE/ARCHIVED", 400);
        }
        return value;
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static boolean hasText(String value) {
        return value != null && !value.trim().isEmpty();
    }
}
