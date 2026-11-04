package org.flowengine.admin.application.business.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.lang3.StringUtils;
import org.flowengine.admin.application.business.dto.SysContractFormBo;
import org.flowengine.admin.application.business.vo.SysContractDetailVo;
import org.flowengine.admin.application.business.vo.SysContractExportVo;
import org.flowengine.admin.application.business.vo.SysContractImportVo;
import org.flowengine.admin.application.business.vo.SysContractStatVo;
import org.flowengine.admin.application.business.vo.SysContractUploadVo;
import org.flowengine.admin.domain.model.business.entity.SysContractFile;
import org.flowengine.admin.domain.model.business.entity.SysContractInfo;
import org.flowengine.admin.domain.model.business.entity.SysContractMember;
import org.flowengine.admin.domain.model.business.entity.SysContractPlan;
import org.flowengine.admin.domain.model.business.query.SysContractQuery;
import org.flowengine.admin.domain.model.business.repository.SysContractRepository;
import org.flowengine.admin.domain.model.business.repository.SysContractSubRepository;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.security.FileSecurityValidator;
import org.flowengine.common.core.utils.FileStorageUtils;
import org.flowengine.common.result.PageResult;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 合同应用服务
 *
 * <p>20261104-chenweihua 说明（分层与性能约定）：</p>
 * <ul>
 *   <li>只依赖 {@link SysContractRepository}，不注入任何 Mapper，符合本项目 DDD 分层红线；</li>
 *   <li>详情聚合按「主表 1 次 + 三张子表各 1 次 IN 查询」实现，列表页不返回明细，
 *       避免逐行查子表造成 N+1；</li>
 *   <li>子表按「提交哪段覆盖哪段」先删后插：字段为 null 表示本次没提交该明细，保留原数据，
 *       为空列表才是清空；明细最多几十行，先删后插比 diff 出增删改三类操作少一半代码；</li>
 *   <li>事务只加在对外公开的写方法上，内部私有方法不重复声明。</li>
 * </ul>
 */
@Slf4j
@Service
public class SysContractAppService {

    /** 合同编号前缀 */
    private static final String NO_PREFIX = "HT";

    /** 编号流水位数：HT + yyyyMMdd + 4 位 */
    private static final String NO_SEQ_FORMAT = "%04d";

    /**
     * 同一天内编号重试次数。
     * maxSeqOfDate 与 insert 之间没有锁，并发下两个请求会算出同一个流水号；
     * 这里逐个跳过已占用的号，重试上限内仍冲突才报错，避免死循环。
     */
    private static final int NO_MAX_RETRY = 50;

    /** 状态字典，下标即状态值，与 SysContractInfo 的常量、前端 CONTRACT_STATUS_MAP 一致 */
    private static final String[] STATUS_NAMES = {"草稿", "履行中", "已违约", "已到期", "已完成", "已归档"};

    /** 合同类型字典，码值从 1 开始，与前端 CONTRACT_TYPE_MAP 一致 */
    private static final String[] TYPE_NAMES = {"正式合同", "临时合同", "编外合同"};

    /** 付款类型字典，码值从 1 开始，与前端 PAYMENT_TYPE_MAP 一致 */
    private static final String[] PAYMENT_NAMES = {"收款", "付款"};

    /** 导入行数上限：导入是同步接口，不设上限会让一个 10 万行的表格把请求线程和事务一起拖死 */
    private static final int IMPORT_MAX_ROWS = 5000;

    /** 导入错误信息最多回显条数，剩下的只报总数，避免异常文案长到前端展示不下 */
    private static final int IMPORT_ERROR_SHOW = 20;

    /** 日期解析格式：M/d 不补零，兼容 Excel 里手打的 2026/1/4 */
    private static final DateTimeFormatter DATE_LENIENT = DateTimeFormatter.ofPattern("yyyy-M-d");

    /** 导出行的日期格式 */
    private static final DateTimeFormatter DATE_TEXT = DateTimeFormatter.ISO_LOCAL_DATE;

    private static final DateTimeFormatter NO_DATE_FORMAT = DateTimeFormatter.BASIC_ISO_DATE;

    private final SysContractRepository contractRepository;

    /** 仅为删除合同时级联清理八张子表，主表业务不借它做任何明细读写 */
    private final SysContractSubRepository subRepository;

    public SysContractAppService(SysContractRepository contractRepository,
                                 SysContractSubRepository subRepository) {
        this.contractRepository = contractRepository;
        this.subRepository = subRepository;
    }

    // ==================== 查询 ====================

    /**
     * 分页查询合同列表（只有主表字段）。
     * currentUserId 由登录态写入而不是收前端参数，否则「我创建的/我参与的」可以被越权伪造。
     * pageNum/pageSize 是 primitive int，不能与 null 比较，这里只兜住非法值。
     */
    public PageResult<SysContractInfo> pageContracts(SysContractQuery query) {
        normalizePage(query);
        query.setCurrentUserId(LoginHelper.getUserId());
        IPage<SysContractInfo> page = contractRepository.selectContractPage(query);
        return PageResult.of(page.getRecords(), page.getTotal(), query.getPageNum(), query.getPageSize());
    }

    /**
     * 分页查询合同列表，返回带子表的详情形状（列表页 /list 用）。
     * 列表页需要参与人、抄送人、附件数、计划数，逐行调 getDetail 会放大成 1+4N 次查询；
     * 这里先分页拿当页 ID，再用 listDetails 一次 IN 补齐，固定 5 次查询（主表分页 + 4 张子表）。
     */
    public PageResult<SysContractDetailVo> pageDetails(SysContractQuery query) {
        normalizePage(query);
        query.setCurrentUserId(LoginHelper.getUserId());
        IPage<SysContractInfo> page = contractRepository.selectContractPage(query);
        if (page.getRecords().isEmpty()) {
            return PageResult.empty(query.getPageNum(), query.getPageSize());
        }
        List<Long> ids = page.getRecords().stream().map(SysContractInfo::getId).toList();
        return PageResult.of(listDetails(ids), page.getTotal(), query.getPageNum(), query.getPageSize());
    }

    /**
     * 分页参数兜底。
     * pageNum/pageSize 是 Integer（前端不传即为 null），必须先判空再比大小，
     * 否则拆箱直接 NPE；同时把 0/负数改回默认，避免把非法值交给分页插件。
     */
    private void normalizePage(SysContractQuery query) {
        if (query.getPageNum() == null || query.getPageNum() < 1) {
            query.setPageNum(1);
        }
        if (query.getPageSize() == null || query.getPageSize() < 1) {
            query.setPageSize(10);
        }
    }

    /** 不分页查询（下拉选择、Excel 导出），行数上限由仓储层的 limit 兜底 */
    public List<SysContractInfo> listContracts(SysContractQuery query) {
        query.setCurrentUserId(LoginHelper.getUserId());
        return contractRepository.selectContractList(query);
    }

    // ==================== 导入导出 ====================

    /**
     * 按查询条件导出合同（与列表同一套筛选口径，导出所见即所得）。
     * 只导主表字段，附件/计划/参与人不进 Excel——那是十几行的从属数据，压进一个单元格既读不了也没法再导回来。
     */
    public List<SysContractExportVo> exportContracts(SysContractQuery query) {
        return listContracts(query).stream().map(this::toExportRow).toList();
    }

    /**
     * 导入模板的数据行：只有一行空值，EasyExcel 仍会写出表头，用户照着填即可。
     * 必须用 SysContractImportVo 而不是导出 VO —— 模板要能被 importContracts 读回来，
     * 导出 VO 里的负责人姓名、自动计算期限等列导入时并不认。
     */
    public List<SysContractImportVo> exportTemplateRows() {
        return List.of(new SysContractImportVo());
    }

    /**
     * 批量导入合同。
     *
     * <p>两趟处理：先全量校验并解析，全部通过后再逐条落库。这样任何一行有问题就整批不写，
     * 不会出现「提示成功 30 条、库里只有 28 条」这种对不上账的部分成功。</p>
     *
     * @param rows          Excel 解析出的数据行
     * @param updateSupport true=编号已存在时更新该合同，false=直接判为错误
     * @return 导入结果文案，前端原样展示
     */
    @Transactional(rollbackFor = Exception.class)
    public String importContracts(List<SysContractImportVo> rows, boolean updateSupport) {
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入文件没有数据");
        }
        if (rows.size() > IMPORT_MAX_ROWS) {
            throw new ServiceException("单次最多导入 " + IMPORT_MAX_ROWS + " 条，当前 " + rows.size() + " 条");
        }

        List<String> errors = new ArrayList<>();
        Map<String, Integer> noRow = new HashMap<>();
        List<ParsedRow> parsed = new ArrayList<>(rows.size());
        int failed = 0;
        for (int i = 0; i < rows.size(); i++) {
            // 表头占第 1 行，所以数据行号从 2 起算，方便用户直接在 Excel 里定位
            int rowNo = i + 2;
            try {
                SysContractFormBo bo = toImportBo(rows.get(i));
                if (bo.getNo() != null) {
                    Integer dupRow = noRow.put(bo.getNo(), rowNo);
                    if (dupRow != null) {
                        throw new ServiceException("合同编号与第" + dupRow + "行重复");
                    }
                    // 编号已存在时是否覆盖由 updateSupport 决定，不留中间态：
                    // 默认拒绝，避免一个手滑的重复上传把线上合同静默改掉
                    SysContractInfo exists = contractRepository.findByNo(bo.getNo());
                    if (exists != null && !updateSupport) {
                        throw new ServiceException("合同编号 " + bo.getNo() + " 已存在，勾选「更新已存在的数据」才会覆盖");
                    }
                    parsed.add(new ParsedRow(bo, exists));
                } else {
                    // 不编号的行交给 saveContract 按当天流水生成，无需查库
                    parsed.add(new ParsedRow(bo, null));
                }
            } catch (ServiceException e) {
                failed++;
                if (errors.size() < IMPORT_ERROR_SHOW) {
                    errors.add("第" + rowNo + "行：" + e.getMessage());
                }
            }
        }
        if (!errors.isEmpty()) {
            // 回显有截断，补总数，否则用户以为只有列出来的这 20 行有问题
            String more = failed > errors.size() ? "；另有 " + (failed - errors.size()) + " 行存在同类问题" : "";
            throw new ServiceException(String.join("；", errors) + more);
        }

        // 校验阶段只按编号查了库，真正的写入复用新增/更新两个公开方法：
        // 这里的自调用不再经过事务代理，所有语句都跑在本方法的事务里，天然整批回滚
        int inserted = 0;
        int updated = 0;
        for (ParsedRow row : parsed) {
            SysContractInfo exists = row.exists();
            if (exists == null) {
                saveContract(row.bo());
                inserted++;
            } else {
                row.bo().setId(exists.getId());
                updateContract(row.bo());
                updated++;
            }
        }
        return "导入成功：新增 " + inserted + " 条，更新 " + updated + " 条";
    }

    /** 导入行解析结果：待落库表单 + 按编号查到的既有合同（无则 null，表示新增） */
    private record ParsedRow(SysContractFormBo bo, SysContractInfo exists) {
    }

    /**
     * Excel 行 → 表单对象。列内错误一律抛 ServiceException，由调用方补行号后汇总。
     * 明细字段（参与人/附件/计划/子合同）一律不赋值，保持 null，saveChildren 据此不动原有子表。
     */
    private SysContractFormBo toImportBo(SysContractImportVo row) {
        SysContractFormBo bo = new SysContractFormBo();
        bo.setName(requireText(row.getName(), "合同名称"));
        bo.setNo(blankToNull(row.getNo()));
        bo.setType(importDict(row.getType(), TYPE_NAMES, 1, "合同类型", "正式合同/临时合同/编外合同"));
        bo.setPaymentType(importDict(row.getPaymentType(), PAYMENT_NAMES, 1, "付款类型", "收款/付款"));
        bo.setStatus(importDict(row.getStatus(), STATUS_NAMES, 0, "合同状态", "草稿/履行中/已违约/已到期/已完成/已归档"));
        bo.setContractMoney(importAmount(row.getContractMoney(), "合同金额"));
        bo.setPartyA(blankToNull(row.getPartyA()));
        bo.setPartyB(blankToNull(row.getPartyB()));
        bo.setRemark(blankToNull(row.getRemark()));
        bo.setStartTime(importDate(row.getStartTime(), "开始日期"));
        bo.setEndTime(importDate(row.getEndTime(), "结束日期"));
        bo.setSignTime(importDate(row.getSignTime(), "签署日期"));
        bo.setPrincipal(importUserId(row.getPrincipal(), "负责人用户ID"));
        if (bo.getStartTime() != null && bo.getEndTime() != null && bo.getEndTime().isBefore(bo.getStartTime())) {
            throw new ServiceException("结束日期不能早于开始日期");
        }
        return bo;
    }

    /** 必填列校验 */
    private static String requireText(String value, String column) {
        String text = blankToNull(value);
        if (text == null) {
            throw new ServiceException(column + "不能为空");
        }
        return text;
    }

    /** 去首尾空格，空串归一成 null，便于「未填写」在后续逻辑里统一判空 */
    private static String blankToNull(String value) {
        if (value == null) {
            return null;
        }
        String text = value.trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * 字典列解析：中文名或码值都接受。
     * 库里存码值，而模板给业务方填的是中文名，两种都能认才不用来回解释表头。
     */
    private static String importDict(String text, String[] names, int codeOffset,
                                     String column, String allowed) {
        String value = blankToNull(text);
        if (value == null) {
            return null;
        }
        for (int i = 0; i < names.length; i++) {
            if (names[i].equals(value) || String.valueOf(i + codeOffset).equals(value)) {
                return String.valueOf(i + codeOffset);
            }
        }
        throw new ServiceException(column + "只能填 " + allowed);
    }

    /**
     * 日期列解析，兼容 2026-11-04、2026/11/4、2026年11月4日 以及带时间的 2026-11-04 00:00:00。
     * Excel 里同一列既可能是文本也可能是日期单元格，日期单元格读出来还带格式化后缀，
     * 这里归一成 yyyy-M-d 再解析，比给每种写法配一个 formatter 少一半代码。
     */
    private static LocalDate importDate(String text, String column) {
        String value = blankToNull(text);
        if (value == null) {
            return null;
        }
        String normalized = value.split("[ T]")[0]
                .replace("年", "-").replace("月", "-").replace("日", "")
                .replace('/', '-').replace('.', '-');
        try {
            return LocalDate.parse(normalized, DATE_LENIENT);
        } catch (java.time.format.DateTimeParseException e) {
            throw new ServiceException(column + "格式应为 yyyy-MM-dd，实际为「" + value + "」");
        }
    }

    /** 金额列解析：剔掉货币符号与千分位，只留数字、小数点与正负号 */
    private static BigDecimal importAmount(String text, String column) {
        String value = blankToNull(text);
        if (value == null) {
            return null;
        }
        StringBuilder digits = new StringBuilder(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (Character.isDigit(c) || c == '.' || c == '-' || c == '+') {
                digits.append(c);
            }
        }
        if (digits.isEmpty()) {
            throw new ServiceException(column + "不是数字，实际为「" + value + "」");
        }
        try {
            return new BigDecimal(digits.toString());
        } catch (NumberFormatException e) {
            throw new ServiceException(column + "不是合法金额，实际为「" + value + "」");
        }
    }

    /** 负责人列解析：只认纯数字用户ID，姓名无法可靠反查 */
    private static Long importUserId(String text, String column) {
        String value = blankToNull(text);
        if (value == null) {
            return null;
        }
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException e) {
            throw new ServiceException(column + "请填数字用户ID，实际为「" + value + "」");
        }
    }

    /** 主表行 → 导出行 */
    private SysContractExportVo toExportRow(SysContractInfo info) {
        SysContractExportVo row = new SysContractExportVo();
        row.setNo(info.getNo());
        row.setName(info.getName());
        row.setType(dictText(info.getType(), TYPE_NAMES, 1));
        row.setPaymentType(dictText(info.getPaymentType(), PAYMENT_NAMES, 1));
        row.setStatus(dictText(info.getStatus(), STATUS_NAMES, 0));
        row.setContractMoney(info.getContractMoney());
        row.setGathering(info.getGathering());
        row.setPayment(info.getPayment());
        row.setPrincipalName(info.getPrincipalName());
        row.setPartyA(info.getPartyA());
        row.setPartyB(info.getPartyB());
        row.setStartTime(dateText(info.getStartTime()));
        row.setEndTime(dateText(info.getEndTime()));
        row.setSignTime(dateText(info.getSignTime()));
        row.setAutoTime(info.getAutoTime());
        row.setRemark(info.getRemark());
        return row;
    }

    /** 码值 → 中文名；码值为空或越界时原样返回，导出不该因为一条脏数据整批失败 */
    private static String dictText(String code, String[] names, int codeOffset) {
        if (code == null) {
            return null;
        }
        for (int i = 0; i < names.length; i++) {
            if (String.valueOf(i + codeOffset).equals(code)) {
                return names[i];
            }
        }
        return code;
    }

    /** LocalDateTime → yyyy-MM-dd，导出用 */
    private static String dateText(LocalDateTime value) {
        return value == null ? null : value.format(DATE_TEXT);
    }

    // ==================== 合同详情 ====================

    /** 合同详情：主表 + 参与人/抄送人 + 附件 + 收付款计划 + 子合同 */
    public SysContractDetailVo getDetail(Long id) {
        SysContractInfo info = contractRepository.findById(id);
        if (info == null) {
            throw new ServiceException("合同不存在或已删除");
        }
        List<Long> single = List.of(id);
        return toDetailVo(info,
            contractRepository.findMembers(single),
            contractRepository.findFiles(single),
            contractRepository.findPlans(single),
            contractRepository.findChildren(single));
    }

    /**
     * 批量取详情（导出时用）。
     * 一次 IN 查全部子表再按合同ID分组，杜绝逐份合同查 4 次的 N+1。
     */
    public List<SysContractDetailVo> listDetails(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        List<SysContractInfo> infos = contractRepository.findByIds(ids);
        Map<Long, List<SysContractMember>> memberMap = groupBy(contractRepository.findMembers(ids), SysContractMember::getContractId);
        Map<Long, List<SysContractFile>> fileMap = groupBy(contractRepository.findFiles(ids), SysContractFile::getContractId);
        Map<Long, List<SysContractPlan>> planMap = groupBy(contractRepository.findPlans(ids), SysContractPlan::getContractId);
        Map<Long, List<SysContractInfo>> childMap = groupBy(contractRepository.findChildren(ids), SysContractInfo::getParentId);
        List<SysContractDetailVo> result = new ArrayList<>(infos.size());
        for (SysContractInfo info : infos) {
            result.add(toDetailVo(info,
                memberMap.getOrDefault(info.getId(), List.of()),
                fileMap.getOrDefault(info.getId(), List.of()),
                planMap.getOrDefault(info.getId(), List.of()),
                childMap.getOrDefault(info.getId(), List.of())));
        }
        return result;
    }

    // ==================== 写入 ====================

    /** 新增合同，返回主键 */
    @Transactional(rollbackFor = Exception.class)
    public Long saveContract(SysContractFormBo bo) {
        validate(bo);
        SysContractInfo entity = toEntity(bo);
        entity.setNo(resolveNo(entity.getNo(), null));
        contractRepository.insert(entity);
        saveChildren(entity.getId(), bo);
        return entity.getId();
    }

    /** 修改合同（明细整体覆盖） */
    @Transactional(rollbackFor = Exception.class)
    public void updateContract(SysContractFormBo bo) {
        if (bo.getId() == null) {
            throw new ServiceException("合同ID不能为空");
        }
        SysContractInfo exists = contractRepository.findById(bo.getId());
        if (exists == null) {
            throw new ServiceException("合同不存在或已删除");
        }
        validate(bo);
        SysContractInfo entity = toEntity(bo);
        // 前端编辑态会带上原编号；若被清空则沿用原编号，不允许借更新之机改掉已有编号
        entity.setNo(StringUtils.isBlank(entity.getNo()) ? exists.getNo() : resolveNo(entity.getNo(), bo.getId()));
        contractRepository.updateById(entity);
        saveChildren(bo.getId(), bo);
    }

    /** 逻辑删除合同，并级联清理三张子表 */
    @Transactional(rollbackFor = Exception.class)
    public void removeByIds(Collection<Long> ids) {
        List<Long> validIds = ids == null ? List.of() : ids.stream().filter(Objects::nonNull).distinct().toList();
        if (validIds.isEmpty()) {
            throw new ServiceException("请选择要删除的合同");
        }
        // 先删子表再删主表：任一环节异常时同一事务内整体回滚
        contractRepository.deleteMembersByContractIds(validIds);
        contractRepository.deleteFilesByContractIds(validIds);
        contractRepository.deletePlansByContractIds(validIds);
        // 20261104-chenweihua 六组子资源（发票/任务及评论/工单及差异/变更/结算/收付流水）一并级联：
        // 漏掉这一步，合同删完这些行按 contract_id 再也查不到，却永久占着表，
        // 而前端也没有任何入口能再删它们（列表接口都以合同为入口）。
        subRepository.deleteAllByContractIds(validIds);
        contractRepository.deleteContractByIds(validIds);
    }

    /** 生成合同编号：HT + yyyyMMdd + 当天 4 位流水 */
    public String generateContractNo() {
        String datePart = LocalDate.now().format(NO_DATE_FORMAT);
        int seq = contractRepository.maxSeqOfDate(datePart);
        for (int i = 0; i < NO_MAX_RETRY; i++) {
            String no = NO_PREFIX + datePart + String.format(NO_SEQ_FORMAT, seq + 1 + i);
            if (!contractRepository.existsNo(no, null)) {
                return no;
            }
        }
        throw new ServiceException("当天合同编号紧张，请稍后重试或手工指定编号");
    }

    // ==================== 收付款计划 ====================

    public List<SysContractPlan> listPlans(Long contractId) {
        return contractRepository.findPlans(List.of(contractId));
    }

    /**
     * 覆盖式保存某份合同的全部计划。
     * 计划页是「整表编辑后保存」，逐行 diff 需要比对前端可能篡改的 id，收益低、风险高。
     */
    @Transactional(rollbackFor = Exception.class)
    public void savePlans(Long contractId, List<SysContractFormBo.PlanItem> items) {
        SysContractInfo info = contractRepository.findById(contractId);
        if (info == null) {
            throw new ServiceException("合同不存在或已删除");
        }
        contractRepository.deletePlansByContractIds(List.of(contractId));
        List<SysContractPlan> plans = buildPlans(contractId, items);
        if (!plans.isEmpty()) {
            contractRepository.insertPlans(plans);
        }
    }

    public void removePlan(Long planId) {
        if (planId == null) {
            throw new ServiceException("计划ID不能为空");
        }
        contractRepository.deletePlanById(planId);
    }

    /**
     * 单条收付款计划 upsert（付款计划页逐行编辑用）。
     *
     * <p>不能复用 {@link #savePlans} 的整表覆盖：该页一次只提交当前编辑的一行，
     * 走覆盖逻辑会把同合同的其余批次全删掉。</p>
     *
     * <p>入参带 id 视为改该行，不带 id 视为追加；追加且没填批次时按现有最大批次 +1，
     * 这样前端「新增一期」不必自己算批次号。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void savePlan(Long contractId, SysContractFormBo.PlanItem item) {
        if (contractId == null) {
            throw new ServiceException("合同ID不能为空");
        }
        if (item == null) {
            throw new ServiceException("请填写付款计划内容");
        }
        if (contractRepository.findById(contractId) == null) {
            throw new ServiceException("合同不存在或已删除");
        }
        SysContractPlan plan = toPlan(contractId, item);
        if (item.getId() == null) {
            if (plan.getBatchNo() == null) {
                plan.setBatchNo(nextBatchNo(contractId));
            }
            contractRepository.insertPlans(List.of(plan));
            return;
        }
        SysContractPlan exists = contractRepository.findPlanById(item.getId());
        if (exists == null || !contractId.equals(exists.getContractId())) {
            throw new ServiceException("付款计划不存在或不属于该合同");
        }
        plan.setId(item.getId());
        // 走仓储的逐列 set：可选列（付款条件、验收标准等）被清空时也必须落库，
        // updateById 会跳过 null 字段，改完再刷新还是旧值
        contractRepository.updatePlanById(plan);
    }

    /** 当前最大批次 +1，空表时从 1 起 */
    private int nextBatchNo(Long contractId) {
        return contractRepository.findPlans(List.of(contractId)).stream()
            .map(SysContractPlan::getBatchNo)
            .filter(Objects::nonNull)
            .mapToInt(Integer::intValue)
            .max()
            .orElse(0) + 1;
    }

    // ==================== 附件 ====================

    /**
     * 上传合同附件到 {basePath}/contract/{yyyy-MM}/，返回前端可直接展示的 URL。
     *
     * <p>只落盘、不写 sys_contract_info_file：新建页可以在还没合同ID时先选文件，
     * 附件记录等保存合同时随表单一起入库，避免产生没有归属的孤儿行。</p>
     *
     * @param file      上传文件
     * @param contractId 合同ID，新建阶段可为空，仅用于日志定位
     */
    public SysContractUploadVo uploadFile(MultipartFile file, Long contractId) {
        if (file == null || file.isEmpty()) {
            throw new ServiceException("请选择要上传的文件");
        }
        // 后缀白名单 + 文件头魔数校验。该方法不抛异常而是返回结果，必须判 isValid()，
        // 否则校验等于没做
        FileSecurityValidator.ValidationResult checked = FileSecurityValidator.validate(file);
        if (!checked.isValid()) {
            throw new ServiceException("文件不合法：" + checked.getMessage());
        }
        // 只取文件名部分：浏览器可能把整路径（C:\a\b\c.pdf）或 ../ 传上来
        String originalName = StringUtils.isBlank(file.getOriginalFilename())
            ? "attachment" : Path.of(file.getOriginalFilename()).getFileName().toString();
        String suffix = FileSecurityValidator.extractSuffix(originalName);
        // 存盘文件名只用 UUID：合同附件名常带中文、空格与「（终版）v2」，
        // 拼进 URL 要么被编码得没法读，要么和静态资源映射的匹配规则对不上
        String storedName = UUID.randomUUID().toString().replace("-", "")
            + (suffix.isEmpty() ? "" : "." + suffix);
        String dir = FileStorageUtils.ensureDirectory(FileStorageUtils.MODULE_CONTRACT);
        try {
            Files.write(Path.of(dir + storedName), file.getBytes());
        } catch (IOException e) {
            log.error("上传合同附件失败, contractId={}, name={}", contractId, originalName, e);
            throw new ServiceException("附件上传失败");
        }
        // 静态资源映射把 {basePath} 挂在根路径下，所以访问地址就是 / + 相对路径
        String url = "/" + FileStorageUtils.buildRelativePath(FileStorageUtils.MODULE_CONTRACT, storedName);
        return new SysContractUploadVo(originalName, url, url);
    }

    /**
     * 删除附件记录。
     * 只删数据库行、不删磁盘文件：附件记录被逻辑删除后文件仍可能被历史合同引用，
     * 物理清理应该交给专门的定时任务，而不是夹在一个同步删除接口里。
     *
     * <p>前端在「本次新建还没保存」的附件上点删除时传的是临时ID，库里查不到——
     * 这属于正常路径，静默返回即可，不必为此让前端区分两种ID。</p>
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteFile(Long fileId) {
        if (fileId == null) {
            throw new ServiceException("附件ID不能为空");
        }
        contractRepository.deleteFileById(fileId);
    }

    // ==================== 统计 ====================

    /** 合同首页六张卡片 */
    public SysContractStatVo.DashboardVo dashboard() {
        SysContractRepository.Dashboard d = contractRepository.dashboardCounts(LoginHelper.getUserId());
        SysContractStatVo.DashboardVo vo = new SysContractStatVo.DashboardVo();
        if (d != null) {
            vo.setMyCreate(d.myCreate());
            vo.setCaosong(d.caosong());
            vo.setCanyu(d.canyu());
            vo.setExpiringSoon(d.expiringSoon());
            vo.setAtRisk(d.atRisk());
            vo.setArchived(d.archived());
        }
        return vo;
    }

    /**
     * 合同总量 + 收付金额。
     * 计数走状态分组聚合，金额走当前季度口径，风险/即将到期与首页卡片同一 SQL 口径，
     * 避免同一页面两处数字对不上。
     */
    public SysContractStatVo.SummaryVo statistics() {
        return statistics(currentQuarter());
    }

    /** 指定季度的收付金额与总量（quarter 传 null 取当前季度） */
    public SysContractStatVo.SummaryVo statistics(Integer quarter) {
        int q = quarter == null || quarter < 1 || quarter > 4 ? currentQuarter() : quarter;
        SysContractStatVo.SummaryVo vo = new SysContractStatVo.SummaryVo();
        for (SysContractRepository.StatusAmount sa : contractRepository.statusAmounts()) {
            int idx = statusIndex(sa.status());
            vo.setTotal(vo.getTotal() + sa.contractCount());
            if (idx == Integer.parseInt(SysContractInfo.STATUS_RUNNING)) {
                vo.setInProgress(sa.contractCount());
            } else if (idx == Integer.parseInt(SysContractInfo.STATUS_BREACHED)) {
                vo.setBreached(sa.contractCount());
            } else if (idx == Integer.parseInt(SysContractInfo.STATUS_EXPIRED)) {
                vo.setExpired(sa.contractCount());
            }
        }
        SysContractRepository.PriceAmount price = contractRepository.priceAmounts(q);
        if (price != null) {
            vo.setDaishou(price.daishou());
            vo.setYishou(price.yishou());
            vo.setYingfu(price.yingfu());
            vo.setYifu(price.yifu());
        }
        SysContractRepository.Dashboard d = contractRepository.dashboardCounts(LoginHelper.getUserId());
        if (d != null) {
            vo.setExpiringSoon(d.expiringSoon());
            vo.setAtRisk(d.atRisk());
        }
        return vo;
    }

    /** 年度合同量柱状图：库里没有的月份补 0，前端不用再做长度对齐 */
    public SysContractStatVo.YearCountVo yearCount(Integer year) {
        int y = year == null || year < 1970 ? LocalDate.now().getYear() : year;
        List<Long> month = new ArrayList<>(12);
        for (int i = 0; i < 12; i++) {
            month.add(0L);
        }
        for (SysContractRepository.MonthCount mc : contractRepository.monthCounts(y)) {
            if (mc.month() >= 1 && mc.month() <= 12) {
                month.set(mc.month() - 1, mc.contractCount());
            }
        }
        SysContractStatVo.YearCountVo vo = new SysContractStatVo.YearCountVo();
        vo.setYear(String.valueOf(y));
        vo.setMonth(month);
        return vo;
    }

    /** 列表页状态卡片：6 档全出（无数据档补 0），前端颜色按下标取，不需再维护映射 */
    public List<SysContractStatVo.StatusItemVo> statusStatistics() {
        List<SysContractRepository.StatusAmount> rows = contractRepository.statusAmounts();
        Map<Integer, SysContractRepository.StatusAmount> byStatus = new LinkedHashMap<>();
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (SysContractRepository.StatusAmount sa : rows) {
            int idx = statusIndex(sa.status());
            if (idx >= 0) {
                byStatus.put(idx, sa);
            }
            if (sa.amount() != null) {
                totalAmount = totalAmount.add(sa.amount());
            }
        }
        List<SysContractStatVo.StatusItemVo> list = new ArrayList<>(STATUS_NAMES.length);
        for (int i = 0; i < STATUS_NAMES.length; i++) {
            SysContractStatVo.StatusItemVo item = new SysContractStatVo.StatusItemVo();
            item.setId(i);
            item.setName(STATUS_NAMES[i]);
            SysContractRepository.StatusAmount sa = byStatus.get(i);
            long count = sa == null ? 0L : sa.contractCount();
            BigDecimal amount = sa == null || sa.amount() == null ? BigDecimal.ZERO : sa.amount();
            item.setCount(count);
            item.setNum(amount);
            item.setPercent(percent(amount, totalAmount));
            list.add(item);
        }
        return list;
    }

    /**
     * 合同健康度 6 项指标（百分数）。
     * 履约率=已结清批次/总批次，回款率=已结清金额/计划金额，逾期占比=到期未结清批次/总批次，
     * 采购健康度=（履行中+已完成）采购合同/采购合同总数。
     * 分母为 0 时返回 0，不让页面出现 NaN。
     */
    public List<SysContractStatVo.HealthItemVo> health(Integer year) {
        int y = year == null || year < 1970 ? LocalDate.now().getYear() : year;
        Map<String, SysContractRepository.PlanStat> planMap = new LinkedHashMap<>();
        for (SysContractRepository.PlanStat ps : contractRepository.planStats(y)) {
            planMap.put(ps.paymentType(), ps);
        }
        SysContractRepository.PlanStat receipt = planMap.get("1");
        SysContractRepository.PlanStat payment = planMap.get("2");
        SysContractRepository.ContractStat purchase = contractRepository.purchaseStats(y);

        List<SysContractStatVo.HealthItemVo> list = new ArrayList<>(6);
        list.add(health("1", "收款合同履约率", receipt == null ? BigDecimal.ZERO : percentB(receipt.paid(), receipt.total())));
        list.add(health("2", "收款合同回款率", receipt == null ? BigDecimal.ZERO : percent(receipt.paidAmount(), receipt.amount())));
        list.add(health("3", "收款合同逾期占比", receipt == null ? BigDecimal.ZERO : percentB(receipt.overdue(), receipt.total())));
        list.add(health("4", "付款合同履约率", payment == null ? BigDecimal.ZERO : percentB(payment.paid(), payment.total())));
        list.add(health("5", "采购合同健康度",
            purchase == null ? BigDecimal.ZERO : percentB(purchase.normal(), purchase.total())));
        list.add(health("6", "付款合同逾期占比", payment == null ? BigDecimal.ZERO : percentB(payment.overdue(), payment.total())));
        return list;
    }

    // ==================== 内部实现 ====================

    private SysContractStatVo.HealthItemVo health(String id, String name, BigDecimal num) {
        SysContractStatVo.HealthItemVo vo = new SysContractStatVo.HealthItemVo();
        vo.setId(id);
        vo.setName(name);
        vo.setNum(num);
        return vo;
    }

    /** 入参校验：只校验会导致脏数据或后续口径错位的项，其余字段按库表可空处理 */
    private void validate(SysContractFormBo bo) {
        if (StringUtils.isBlank(bo.getName())) {
            throw new ServiceException("合同标题不能为空");
        }
        LocalDate start = bo.getStartTime();
        LocalDate end = bo.getEndTime();
        if (start != null && end != null && end.isBefore(start)) {
            throw new ServiceException("合同结束日期不能早于开始日期");
        }
        if (negative(bo.getContractMoney()) || negative(bo.getGathering()) || negative(bo.getPayment())) {
            throw new ServiceException("合同金额、已收金额、已付金额不能为负数");
        }
        // 计划金额是健康度、收付统计的分子分母来源，负数会让履约率算出超过 100% 或负值，
        // 所以在入口就拒掉，而不是入库后再在统计里兜底
        if (bo.getPaymentPlanList() != null) {
            for (SysContractFormBo.PlanItem item : bo.getPaymentPlanList()) {
                if (item != null && negative(item.getAmount())) {
                    throw new ServiceException("收付款计划金额不能为负数");
                }
            }
        }
    }

    private boolean negative(BigDecimal value) {
        return value != null && value.signum() < 0;
    }

    /**
     * 编号解析：为空则生成，非空则查重。
     * 这里没有用「数据库唯一索引 + 捕获异常」的写法，因为合同编号允许用户手工填写，
     * 报「编号已存在」比报「系统异常」对用户有意义。
     */
    private String resolveNo(String no, Long excludeId) {
        if (StringUtils.isBlank(no)) {
            return generateContractNo();
        }
        String trimmed = no.trim();
        if (contractRepository.existsNo(trimmed, excludeId)) {
            throw new ServiceException("合同编号已存在：" + trimmed);
        }
        return trimmed;
    }

    /**
     * 表单 → 实体。
     * 逐字段显式赋值而不用 BeanUtil：入参日期是 LocalDate、库里是 timestamp，
     * 反射拷贝会在运行时才报转换失败；同时审计列（delFlag/createBy/createTime）
     * 必须保持为 null 交给填充器，显式赋值也更容易确认没有漏字段。
     */
    private SysContractInfo toEntity(SysContractFormBo bo) {
        SysContractInfo e = new SysContractInfo();
        e.setId(bo.getId());
        e.setName(bo.getName().trim());
        e.setNo(StringUtils.trimToNull(bo.getNo()));
        e.setType(bo.getType());
        e.setPaymentType(bo.getPaymentType());
        e.setGist(bo.getGist());
        e.setStatus(StringUtils.isBlank(bo.getStatus()) ? SysContractInfo.STATUS_DRAFT : bo.getStatus());
        e.setStartTime(toStart(bo.getStartTime()));
        e.setEndTime(toEnd(bo.getEndTime()));
        e.setSignTime(toStart(bo.getSignTime()));
        e.setAutoTime(resolveAutoTime(bo));
        e.setContractMoney(bo.getContractMoney());
        e.setGathering(bo.getGathering());
        e.setPayment(bo.getPayment());
        e.setPurchase(bo.getPurchase());
        e.setPrincipal(bo.getPrincipal());
        e.setPrincipalName(bo.getPrincipalName());
        e.setPrincipalImage(bo.getPrincipalImage());
        e.setPrincipalOffice(bo.getPrincipalOffice());
        e.setPrincipalPost(bo.getPrincipalPost());
        e.setBelongProject(bo.getBelongProject());
        e.setParentId(bo.getParentId());
        e.setPartyA(bo.getPartyA());
        e.setPartyB(bo.getPartyB());
        e.setPartyC(bo.getPartyC());
        e.setPartyD(bo.getPartyD());
        e.setContent(bo.getContent());
        e.setImportant(bo.getImportant());
        e.setRelated(bo.getRelated());
        e.setRemark(bo.getRemark());
        e.setReminder(bo.getReminder());
        e.setBeforeDay(bo.getBeforeDay());
        e.setBeforeCautionMember(bo.getBeforeCautionMember());
        e.setBeforeNum(bo.getBeforeNum());
        e.setOut(bo.getOut());
        e.setOutCautionMember(bo.getOutCautionMember());
        e.setOutNum(bo.getOutNum());
        e.setQuality(bo.getQuality());
        e.setQualityCount(bo.getQualityCount());
        e.setQualityUnit(bo.getQualityUnit());
        e.setQualityStartDate(bo.getQualityStartDate());
        e.setQualityNum(bo.getQualityNum());
        e.setQualityMember(bo.getQualityMember());
        e.setReceipt(bo.getReceipt());
        e.setVerification(bo.getVerification());
        return e;
    }

    /**
     * 保存子表明细，四段各自独立；子合同关联要单独改 parent_id，所以除覆盖式重插外还维护父子关系。
     *
     * <p>20261104-chenweihua 修掉「只插不删」：详情页每次保存都把整份明细提交回来，
     * 原实现只 insert，参与人/附件/付款计划每编辑一次就翻一倍。</p>
     *
     * <p>语义约定：字段为 null 表示本次没提交这一段（Excel 导入只填主表即属于这种），
     * 保留库里原有数据；字段为空列表才是显式清空。因此 delete 只在确认要覆盖该段时才发，
     * 不能提前统一清空，否则没提交的段会被连带清掉。</p>
     */
    private void saveChildren(Long contractId, SysContractFormBo bo) {
        // 参与人：类型以「字段来自哪个列表」为准，不信任入参里的 type，
        // 否则前端漏传 type 就会把抄送人存成参与人且无任何报错
        if (bo.getContractMember() != null || bo.getCCpersonnel() != null) {
            List<SysContractMember> members = new ArrayList<>();
            appendMembers(members, contractId, bo.getContractMember(), SysContractMember.MEMBER_TYPE_PARTICIPANT);
            appendMembers(members, contractId, bo.getCCpersonnel(), SysContractMember.MEMBER_TYPE_CC);
            contractRepository.deleteMembersByContractIds(List.of(contractId));
            contractRepository.insertMembers(members);
        }

        // 附件：没有 url 的行是「选了文件但没上传成功」，直接忽略
        if (bo.getFileList() != null) {
            List<SysContractFile> files = new ArrayList<>();
            for (SysContractFormBo.FileItem item : bo.getFileList()) {
                if (item == null || StringUtils.isBlank(item.getUrl())) {
                    continue;
                }
                SysContractFile f = new SysContractFile();
                f.setContractId(contractId);
                f.setFileName(StringUtils.defaultIfBlank(item.getFileName(), "未命名文件"));
                f.setFileUrl(item.getUrl());
                f.setFileSize(item.getFileSize());
                f.setFileType(item.getFileType());
                files.add(f);
            }
            contractRepository.deleteFilesByContractIds(List.of(contractId));
            contractRepository.insertFiles(files);
        }

        if (bo.getPaymentPlanList() != null) {
            contractRepository.deletePlansByContractIds(List.of(contractId));
            contractRepository.insertPlans(buildPlans(contractId, bo.getPaymentPlanList()));
        }

        if (bo.getSubclassList() != null) {
            syncSubContracts(contractId, bo.getSubclassList());
        }
    }

    private void appendMembers(List<SysContractMember> target, Long contractId,
                               List<SysContractFormBo.MemberItem> items, String memberType) {
        if (items == null) {
            return;
        }
        for (SysContractFormBo.MemberItem item : items) {
            if (item == null || item.getUserId() == null) {
                continue;
            }
            SysContractMember m = new SysContractMember();
            m.setContractId(contractId);
            m.setUserId(item.getUserId());
            m.setMemberType(memberType);
            m.setUserName(item.getUserName());
            m.setUserImage(item.getUserImage());
            target.add(m);
        }
    }

    private List<SysContractPlan> buildPlans(Long contractId, List<SysContractFormBo.PlanItem> items) {
        List<SysContractPlan> plans = new ArrayList<>();
        if (items == null) {
            return plans;
        }
        for (SysContractFormBo.PlanItem item : items) {
            if (item == null) {
                continue;
            }
            plans.add(toPlan(contractId, item));
        }
        return plans;
    }

    /**
     * 表单计划项 → 计划实体。
     *
     * <p>20261104-chenweihua 不赋值 id：整表覆盖时插入的行必须走序列取新主键，
     * 带上前端传来的旧 id 会直接主键冲突；单条更新自己在 savePlan 里 setId。</p>
     */
    private static SysContractPlan toPlan(Long contractId, SysContractFormBo.PlanItem item) {
        SysContractPlan p = new SysContractPlan();
        p.setContractId(contractId);
        p.setBatchNo(item.getBatchNo());
        p.setSequenceNo(item.getSequenceNo());
        p.setRatio(item.getRatio());
        p.setAmount(item.getAmount());
        p.setCondition(item.getCondition());
        p.setPaymentMethod(item.getPaymentMethod());
        p.setAcceptanceStandard(item.getAcceptanceStandard());
        p.setSettlementMethod(item.getSettlementMethod());
        p.setAccountPeriod(item.getAccountPeriod());
        p.setTaskTime(item.getTaskTime());
        p.setReminder(item.getReminder());
        p.setRemarks(item.getRemarks());
        p.setStatus(StringUtils.isBlank(item.getStatus()) ? SysContractPlan.STATUS_UNPAID : item.getStatus());
        return p;
    }

    /**
     * 子合同关联：一次 SQL 解除不再关联的，一次 SQL 挂上新增的。
     * parent_id 需要能被置空，而 MP 的 updateById 会忽略 null 字段，
     * 所以这里走仓储的批量改父ID，不逐条查再逐条更新。
     */
    private void syncSubContracts(Long contractId, List<SysContractFormBo.SubItem> subs) {
        List<Long> wanted = subs == null ? List.of() : subs.stream()
            .filter(Objects::nonNull)
            .map(SysContractFormBo.SubItem::getContractId)
            .filter(Objects::nonNull)
            .filter(subId -> !subId.equals(contractId))
            .distinct()
            .toList();
        List<Long> current = contractRepository.findChildren(List.of(contractId)).stream()
            .map(SysContractInfo::getId)
            .filter(Objects::nonNull)
            .toList();

        List<Long> detach = current.stream().filter(id -> !wanted.contains(id)).toList();
        if (!detach.isEmpty()) {
            contractRepository.updateParentIds(detach, null);
        }
        List<Long> attach = wanted.stream().filter(id -> !current.contains(id)).toList();
        if (!attach.isEmpty()) {
            contractRepository.updateParentIds(attach, contractId);
        }
    }

    private SysContractDetailVo toDetailVo(SysContractInfo info, List<SysContractMember> members,
                                           List<SysContractFile> files, List<SysContractPlan> plans,
                                           List<SysContractInfo> children) {
        SysContractDetailVo vo = new SysContractDetailVo();
        vo.setId(info.getId());
        vo.setNo(info.getNo());
        vo.setName(info.getName());
        vo.setType(info.getType());
        vo.setPaymentType(info.getPaymentType());
        vo.setGist(info.getGist());
        vo.setStatus(info.getStatus());
        vo.setStartTime(dateOf(info.getStartTime()));
        vo.setEndTime(dateOf(info.getEndTime()));
        vo.setSignTime(dateOf(info.getSignTime()));
        vo.setAutoTime(info.getAutoTime());
        vo.setContractMoney(info.getContractMoney());
        vo.setGathering(info.getGathering());
        vo.setPayment(info.getPayment());
        vo.setPurchase(info.getPurchase());
        vo.setPrincipal(info.getPrincipal());
        vo.setPrincipalName(info.getPrincipalName());
        vo.setPrincipalImage(info.getPrincipalImage());
        vo.setPrincipalOffice(info.getPrincipalOffice());
        vo.setPrincipalPost(info.getPrincipalPost());
        vo.setBelongProject(info.getBelongProject());
        vo.setParentId(info.getParentId());
        vo.setPartyA(info.getPartyA());
        vo.setPartyB(info.getPartyB());
        vo.setPartyC(info.getPartyC());
        vo.setPartyD(info.getPartyD());
        vo.setContent(info.getContent());
        vo.setImportant(info.getImportant());
        vo.setRelated(info.getRelated());
        vo.setRemark(info.getRemark());
        vo.setReminder(info.getReminder());
        vo.setBeforeDay(info.getBeforeDay());
        vo.setBeforeCautionMember(info.getBeforeCautionMember());
        vo.setBeforeNum(info.getBeforeNum());
        vo.setOut(info.getOut());
        vo.setOutCautionMember(info.getOutCautionMember());
        vo.setOutNum(info.getOutNum());
        vo.setQuality(info.getQuality());
        vo.setQualityCount(info.getQualityCount());
        vo.setQualityUnit(info.getQualityUnit());
        vo.setQualityStartDate(info.getQualityStartDate());
        vo.setQualityNum(info.getQualityNum());
        vo.setQualityMember(info.getQualityMember());
        vo.setReceipt(info.getReceipt());
        vo.setVerification(info.getVerification());
        vo.setCreateTime(info.getCreateTime());
        vo.setCreateBy(info.getCreateBy());

        List<SysContractDetailVo.MemberVo> participants = new ArrayList<>();
        List<SysContractDetailVo.MemberVo> carbonCopies = new ArrayList<>();
        for (SysContractMember m : members) {
            SysContractDetailVo.MemberVo mv = new SysContractDetailVo.MemberVo();
            mv.setId(m.getId());
            mv.setUserId(m.getUserId());
            mv.setUserName(m.getUserName());
            mv.setUserImage(m.getUserImage());
            mv.setType(m.getMemberType());
            if (SysContractMember.MEMBER_TYPE_CC.equals(m.getMemberType())) {
                carbonCopies.add(mv);
            } else if (SysContractMember.MEMBER_TYPE_PARTICIPANT.equals(m.getMemberType())) {
                participants.add(mv);
            }
        }
        vo.setContractMember(participants);
        vo.setCcpersonnel(carbonCopies);

        // 负责人存在主表的冗余列上，这里还原成前端表单需要的列表形状
        List<SysContractDetailVo.MemberVo> principals = new ArrayList<>(1);
        if (info.getPrincipal() != null) {
            SysContractDetailVo.MemberVo p = new SysContractDetailVo.MemberVo();
            p.setUserId(info.getPrincipal());
            p.setUserName(info.getPrincipalName());
            p.setUserImage(info.getPrincipalImage());
            p.setType(SysContractMember.MEMBER_TYPE_PRINCIPAL);
            principals.add(p);
        }
        vo.setPrincipalList(principals);

        vo.setFileList(files.stream().map(f -> {
            SysContractDetailVo.FileVo fv = new SysContractDetailVo.FileVo();
            fv.setId(f.getId());
            fv.setFileName(f.getFileName());
            fv.setUrl(f.getFileUrl());
            fv.setFileSize(f.getFileSize());
            fv.setFileType(f.getFileType());
            return fv;
        }).collect(Collectors.toList()));

        vo.setPaymentPlanList(plans.stream().map(p -> {
            SysContractDetailVo.PlanVo pv = new SysContractDetailVo.PlanVo();
            pv.setId(p.getId());
            pv.setBatchNo(p.getBatchNo());
            pv.setSequenceNo(p.getSequenceNo());
            pv.setRatio(p.getRatio());
            pv.setAmount(p.getAmount());
            pv.setCondition(p.getCondition());
            pv.setPaymentMethod(p.getPaymentMethod());
            pv.setAcceptanceStandard(p.getAcceptanceStandard());
            pv.setSettlementMethod(p.getSettlementMethod());
            pv.setAccountPeriod(p.getAccountPeriod());
            pv.setTaskTime(p.getTaskTime());
            pv.setReminder(p.getReminder());
            pv.setRemarks(p.getRemarks());
            pv.setStatus(p.getStatus());
            return pv;
        }).collect(Collectors.toList()));

        vo.setSubclassList(children.stream().map(c -> {
            SysContractDetailVo.SubVo sv = new SysContractDetailVo.SubVo();
            sv.setContractId(c.getId());
            sv.setContractName(c.getName());
            return sv;
        }).collect(Collectors.toList()));
        return vo;
    }

    private <T> Map<Long, List<T>> groupBy(List<T> rows, Function<T, Long> keyFn) {
        return rows.stream().filter(r -> keyFn.apply(r) != null)
            .collect(Collectors.groupingBy(keyFn));
    }

    private LocalDateTime toStart(LocalDate date) {
        return date == null ? null : date.atStartOfDay();
    }

    /**
     * 结束时间补到当天 23:59:59。
     * 若同样取 00:00，「2026-11-04 ~ 2026-11-04」的合同会在到期计算里少掉一整天，
     * 表现为选完日期当天就被判为已到期。
     */
    private LocalDateTime toEnd(LocalDate date) {
        return date == null ? null : date.atTime(23, 59, 59);
    }

    private LocalDate dateOf(LocalDateTime time) {
        return time == null ? null : time.toLocalDate();
    }

    private String resolveAutoTime(SysContractFormBo bo) {
        if (StringUtils.isNotBlank(bo.getAutoTime())) {
            return bo.getAutoTime();
        }
        if (bo.getStartTime() == null || bo.getEndTime() == null) {
            return null;
        }
        return ChronoUnit.DAYS.between(bo.getStartTime(), bo.getEndTime()) + "天";
    }

    private int statusIndex(String status) {
        try {
            int idx = Integer.parseInt(status);
            return idx >= 0 && idx < STATUS_NAMES.length ? idx : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    private int currentQuarter() {
        return (LocalDate.now().getMonthValue() - 1) / 3 + 1;
    }

    /** 百分数，保留 1 位小数 */
    private BigDecimal percent(BigDecimal numerator, BigDecimal denominator) {
        if (numerator == null || denominator == null || denominator.signum() == 0) {
            return BigDecimal.ZERO;
        }
        return numerator.multiply(BigDecimal.valueOf(100)).divide(denominator, 1, RoundingMode.HALF_UP);
    }

    private BigDecimal percentB(long numerator, long denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(numerator).multiply(BigDecimal.valueOf(100))
            .divide(BigDecimal.valueOf(denominator), 1, RoundingMode.HALF_UP);
    }
}
