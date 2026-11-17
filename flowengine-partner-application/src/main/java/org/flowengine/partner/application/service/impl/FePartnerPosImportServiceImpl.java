package org.flowengine.partner.application.service.impl;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.partner.application.cmd.PartnerPosImportCmd;
import org.flowengine.partner.application.cmd.PartnerPosImportParseCmd;
import org.flowengine.partner.application.dto.PartnerPosImportResultVO;
import org.flowengine.partner.application.service.FePartnerPosImportService;
import org.flowengine.partner.application.support.PartnerAudit;
import org.flowengine.partner.application.support.PartnerDataScopeResolver;
import org.flowengine.partner.application.support.PartnerDocScopeGuard;
import org.flowengine.partner.domain.common.PageResult;
import org.flowengine.partner.domain.entity.FePartnerPosImport;
import org.flowengine.partner.domain.query.FePartnerPosImportQuery;
import org.flowengine.partner.domain.repository.FePartnerPosImportRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;

/**
 * POS 导入记录应用服务实现（契约 04 卷 §4.4 / 附录 A.54，owner 档）。
 * 20261116-chenweihua：只注入 Repository 端口；import 动作真解析 CSV（表头 sku,date,qty,amount），
 * 逐行校验（列数 / SKU 非空 / 日期 yyyy-MM-dd / 数量非负整数 / 金额非负数），
 * 错误行按物理行号返回（表头为第 1 行，每行取首个错误原因）。
 *
 * <p>仅支持 .csv（忽略大小写）：格式不支持抛异常且不改状态（demo 同源）；
 * 成功行不自动写激励交易流水（契约未要求，§4.9 注明）；content 入参为实现定义（§4.9 注明）。</p>
 */
@Slf4j
@Service("partnerPosImportService")
@RequiredArgsConstructor
public class FePartnerPosImportServiceImpl implements FePartnerPosImportService {

    private final FePartnerPosImportRepository posImportRepository;

    private static final int MAX_PAGE_SIZE = 500;
    private static final int DEFAULT_PAGE_SIZE = 10;
    private static final String FLAG_OFF = "0";
    private static final String CONFLICT_MSG = "数据已被其他会话修改，请刷新后重试";
    private static final String NOT_FOUND = "POS 导入记录不存在或已删除";
    private static final String SCOPE_LABEL = "POS 导入记录";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final String CSV_HEADER = "sku,date,qty,amount";

    @Override
    public PageResult<FePartnerPosImport> page(int pageNum, int pageSize, FePartnerPosImportQuery query) {
        int pn = normalizePageNum(pageNum);
        int ps = normalizePageSize(pageSize);
        FePartnerPosImportQuery q = query == null ? new FePartnerPosImportQuery() : query;
        PartnerDataScopeResolver.resolve(q.getScope(), q::getOwnerId, q::setOwnerId,
                q::getDeptId, q::setDeptId);
        return posImportRepository.selectPage(pn, ps, q);
    }

    @Override
    public FePartnerPosImport detail(Long id) {
        return requireExists(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long create(PartnerPosImportCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("POS 导入记录信息不能为空");
        }
        if (cmd.getPartnerId() == null) {
            throw new ServiceException("请选择伙伴");
        }
        requireText(cmd.getPeriod(), "期间为必填项");
        requireText(cmd.getFileName(), "文件名为必填项");

        FePartnerPosImport entity = new FePartnerPosImport();
        entity.setPartnerId(cmd.getPartnerId());
        entity.setPeriod(cmd.getPeriod().trim());
        entity.setFileName(cmd.getFileName().trim());
        entity.setTotalRows(0);
        entity.setSuccessRows(0);
        entity.setErrorRows(0);
        entity.setStatus("pending");
        entity.setImportTime("");
        entity.setParseNote("");
        entity.setRemark(cmd.getRemark());
        entity.setVersion(1);
        fillOwnerFromLogin(entity);
        stampCreate(entity);
        return posImportRepository.insert(entity);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(PartnerPosImportCmd cmd) {
        if (cmd == null || cmd.getId() == null) {
            throw new ServiceException("POS 导入记录 id 不能为空");
        }
        FePartnerPosImport entity = requireExists(cmd.getId());
        assertVersion(entity.getVersion(), cmd.getVersion());
        if (cmd.getPartnerId() != null) {
            entity.setPartnerId(cmd.getPartnerId());
        }
        if (cmd.getPeriod() != null) {
            requireText(cmd.getPeriod(), "期间为必填项");
            entity.setPeriod(cmd.getPeriod().trim());
        }
        if (cmd.getFileName() != null) {
            requireText(cmd.getFileName(), "文件名为必填项");
            entity.setFileName(cmd.getFileName().trim());
        }
        if (cmd.getRemark() != null) {
            entity.setRemark(cmd.getRemark());
        }
        stampUpdate(entity);
        if (posImportRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void remove(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new ServiceException("请选择要删除的 POS 导入记录");
        }
        for (Long id : ids) {
            requireExists(id);
        }
        posImportRepository.deleteByIds(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PartnerPosImportResultVO importCsv(Long id, PartnerPosImportParseCmd cmd) {
        FePartnerPosImport entity = requireExists(id);
        // 格式不支持：抛异常且不改状态（不能被「解析成功」覆盖）
        String fileName = entity.getFileName() == null ? "" : entity.getFileName();
        if (!fileName.toLowerCase().endsWith(".csv")) {
            throw new ServiceException("文件格式不支持（仅支持 CSV），需转 CSV 后重新导入");
        }
        if (cmd == null || StringUtils.isBlank(cmd.getContent())) {
            throw new ServiceException("POS 文件内容不能为空");
        }

        String[] lines = cmd.getContent().split("\r\n|\r|\n");
        if (lines.length == 0 || StringUtils.isBlank(lines[0])) {
            throw new ServiceException("POS 文件内容不能为空");
        }
        if (!CSV_HEADER.equalsIgnoreCase(lines[0].trim())) {
            throw new ServiceException("POS 文件表头不正确，应为 sku,date,qty,amount");
        }

        int total = 0;
        List<PartnerPosImportResultVO.RowError> errors = new ArrayList<>();
        for (int i = 1; i < lines.length; i++) {
            String line = lines[i];
            if (StringUtils.isBlank(line)) {
                continue;
            }
            total++;
            int physicalRow = i + 1;
            String reason = validateRow(line);
            if (reason != null) {
                PartnerPosImportResultVO.RowError error = new PartnerPosImportResultVO.RowError();
                error.setRow(physicalRow);
                error.setReason(reason);
                errors.add(error);
            }
        }
        int success = total - errors.size();

        entity.setTotalRows(total);
        entity.setSuccessRows(success);
        entity.setErrorRows(errors.size());
        entity.setStatus("parsed");
        entity.setImportTime(LocalDate.now().format(DATE));
        entity.setParseNote(errors.isEmpty()
                ? "按标准模板完成列映射与校验"
                : "解析完成，" + errors.size() + " 行未通过校验");
        stampUpdate(entity);
        if (posImportRepository.update(entity) == 0) {
            throw new ServiceException(CONFLICT_MSG);
        }

        PartnerPosImportResultVO vo = new PartnerPosImportResultVO();
        vo.setTotal(total);
        vo.setSuccess(success);
        vo.setErrors(errors);
        return vo;
    }

    // ==================== 私有辅助 ====================

    /** 逐行校验：返回首个错误原因，null 表示通过 */
    private String validateRow(String line) {
        String[] cols = line.split(",", -1);
        if (cols.length != 4) {
            return "列数不正确，应为 4 列（sku,date,qty,amount）";
        }
        if (StringUtils.isBlank(cols[0])) {
            return "SKU 不能为空";
        }
        try {
            LocalDate.parse(cols[1].trim(), DATE);
        } catch (DateTimeParseException e) {
            return "日期格式不正确，应为 yyyy-MM-dd";
        }
        try {
            int qty = Integer.parseInt(cols[2].trim());
            if (qty < 0) {
                return "数量必须为非负整数";
            }
        } catch (NumberFormatException e) {
            return "数量必须为非负整数";
        }
        try {
            BigDecimal amount = new BigDecimal(cols[3].trim());
            if (amount.signum() < 0) {
                return "金额必须为非负数";
            }
        } catch (NumberFormatException e) {
            return "金额必须为非负数";
        }
        return null;
    }

    private FePartnerPosImport requireExists(Long id) {
        if (id == null) {
            throw new ServiceException("POS 导入记录 id 不能为空");
        }
        FePartnerPosImport entity = posImportRepository.selectById(id);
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

    private void fillOwnerFromLogin(FePartnerPosImport e) {
        e.setOwnerId(PartnerAudit.userId());
        e.setOwnerName(PartnerAudit.nickName());
        e.setDeptId(PartnerAudit.deptId());
        e.setDeptName(PartnerAudit.deptName());
    }

    private void stampCreate(FePartnerPosImport e) {
        e.setDelFlag(FLAG_OFF);
        e.setCreateBy(PartnerAudit.username());
        e.setCreateTime(LocalDateTime.now());
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }

    private void stampUpdate(FePartnerPosImport e) {
        e.setUpdateBy(PartnerAudit.username());
        e.setUpdateTime(LocalDateTime.now());
    }
}