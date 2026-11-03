package org.flowengine.crm.application.service;

import cn.hutool.json.JSONConfig;
import cn.hutool.json.JSONUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.crm.api.vo.CrmImportColumnVO;
import org.flowengine.crm.api.vo.CrmImportCommitVO;
import org.flowengine.crm.api.vo.CrmImportErrorVO;
import org.flowengine.crm.api.vo.CrmImportModuleVO;
import org.flowengine.crm.api.vo.CrmImportPreviewVO;
import org.flowengine.crm.api.vo.CrmImportTemplateVO;
import org.flowengine.crm.application.cmd.ImportRecordCmd;
import org.flowengine.crm.application.imports.CrmImportTemplateRegistry;
import org.flowengine.crm.domain.entity.FeCrmImportRecord;
import org.flowengine.crm.domain.enums.CrmImportModuleEnum;
import org.flowengine.crm.domain.enums.RecordProcessStatusEnum;
import org.flowengine.crm.domain.imports.CrmImportColumn;
import org.flowengine.crm.domain.imports.CrmImportError;
import org.flowengine.crm.domain.imports.CrmImportRowResult;
import org.flowengine.crm.domain.imports.CrmImportSeverityEnum;
import org.flowengine.crm.domain.imports.CrmImportTemplate;
import org.flowengine.crm.domain.repository.FeCrmImportRecordRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 批量导入编排服务（BP-06）。
 *
 * <p>20261102-chenweihua：把原型的四步向导落到服务端 ——
 * <b>上传文件 → 数据预览 → 导入数据 → 导入记录</b>。
 *
 * <p><b>为什么要分「预览」和「入库」两个端点</b>：
 * 预览阶段做的是「格式与必填」校验，把结果连同解析出的行一起存进
 * {@code fe_crm_import_record.preview_payload}；入库阶段读的是**同一份** payload。
 * 如果入库时再解析一次文件，就有两次口径 ——
 * 会出现「预览说 98 条正常，点入库只写进去 95 条且不报错」。
 *
 * <p><b>计数口径</b>：
 * <ul>
 *   <li>预览给的是「正常条数 / 异常条数」—— 这一批行里有几个没问题；</li>
 *   <li>入库给的是「成功条数 / 失败条数」—— 真正写进库几个。
 *   两个数字可能不等（入库阶段还会遇到唯一键冲突），所以是两个口径而不是一个。</li>
 * </ul>
 *
 * <p><b>「正常条数」不等于「能导入的条数」</b>：唯一性冲突在预览时也算异常，
 * 所以正常条数里不含冲突行。
 */
@Slf4j
@Service("crmImportApplicationService")
@RequiredArgsConstructor
public class CrmImportApplicationService {

    /** 预览时返回的最大预览行数：整表塞进响应会撑爆浏览器 */
    private static final int MAX_PREVIEW_ROWS = 50;

    /** 单次入库的最大行数（与 Excel 解析上限一致） */
    private static final int MAX_ROWS = 3000;

    private final CrmImportTemplateRegistry templateRegistry;
    private final ImportRecordApplicationService importRecordService;

    /**
     * 取模板描述。
     *
     * @param moduleKey 模块标识
     * @return 模板描述
     */
    public CrmImportTemplateVO template(String moduleKey) {
        CrmImportTemplate template = requireTemplate(moduleKey);
        CrmImportTemplateVO vo = new CrmImportTemplateVO();
        vo.setTemplateKey(template.templateKey());
        vo.setTemplateName(template.templateName());
        CrmImportModuleEnum module = CrmImportModuleEnum.ofCode(moduleKey);
        vo.setModuleName(module == null ? template.templateName() : module.getLabel());
        vo.setHeaders(template.headers());
        List<CrmImportColumnVO> columns = new ArrayList<>();
        for (CrmImportColumn column : template.columns()) {
            CrmImportColumnVO columnVO = new CrmImportColumnVO();
            columnVO.setHeader(column.header());
            columnVO.setField(column.field());
            columnVO.setRequired(column.required());
            columns.add(columnVO);
        }
        vo.setColumns(columns);
        vo.setMapping(template.columnMapping());
        vo.setTips(template.tips());
        return vo;
    }

    /**
     * 批量导入模块清单（**全部带「导入」按钮的域** + 是否已接入）。
     *
     * <p>20261102-chenweihua：前端要靠这份清单决定「导入」按钮**给不给点** ——
     * 未接入的模块如果按钮照常可点，用户点进去只得到一句「尚未接入」，
     * 那是个死入口；按钮直接禁用并写清原因，用户一眼就知道这个域现在导不了。
     *
     * <p>清单由**后端声明**（枚举列域 + 注册表列已接入），
     * 前端不再自己维护一份「哪些模块支持导入」的常量 ——
     * 两份清单迟早对不上，对不上时表现是「按钮能点，点了说没接入」。
     *
     * <p>清单里给出**中文模块名**是必须的：只有英文标识的话，
     * 提示会变成「opportunity 的批量导入尚未接入」，用户看不懂说的是哪个页面。
     *
     * @return 模块清单
     */
    public List<CrmImportModuleVO> supportedModules() {
        List<String> implemented = new ArrayList<>();
        for (CrmImportTemplate template : templateRegistry.all()) {
            implemented.add(template.templateKey());
        }
        List<CrmImportModuleVO> modules = new ArrayList<>();
        for (CrmImportModuleEnum item : CrmImportModuleEnum.values()) {
            CrmImportModuleVO vo = new CrmImportModuleVO();
            vo.setModule(item.getCode());
            vo.setModuleName(item.getLabel());
            vo.setSupported(implemented.contains(item.getCode()));
            modules.add(vo);
        }
        return modules;
    }

    /**
     * 上传文件并预览。
     *
     * @param moduleKey 模块标识
     * @param fileName  文件名
     * @param header    表头
     * @param rows      数据行（每行按表头顺序）
     * @return 预览结果
     */
    @Transactional(rollbackFor = Exception.class)
    public CrmImportPreviewVO preview(String moduleKey, String fileName, List<String> header, List<List<String>> rows) {
        CrmImportTemplate template = requireTemplate(moduleKey);
        if (rows == null || rows.isEmpty()) {
            throw new ServiceException("导入文件里没有数据行");
        }
        if (rows.size() > MAX_ROWS) {
            throw new ServiceException("最多支持导入 " + MAX_ROWS + " 条数据，当前文件有 " + rows.size() + " 条");
        }

        List<CrmImportError> errors = new ArrayList<>();
        List<List<String>> parsedRows = new ArrayList<>();
        List<Integer> normalRowNumbers = new ArrayList<>();
        for (int i = 0; i < rows.size(); i++) {
            // 行号从 1 开始：Excel 里第 1 行是表头，数据第 1 行在 Excel 里是第 2 行，
            // 这里报的是「数据行号」，与前端预览表格的行号一致，避免用户按 Excel 行号找不到
            int rowNumber = i + 1;
            List<String> values = template.parseRow(header, rows.get(i));
            List<CrmImportError> rowErrors = template.validate(rowNumber, values);
            parsedRows.add(values);
            if (rowErrors.isEmpty()) {
                normalRowNumbers.add(rowNumber);
            } else {
                errors.addAll(rowErrors);
            }
        }
        // 20261102-chenweihua（BP-06）：create 的计数字段一律置 0（既有约定：
        // 计数由导入任务回填，不采信调用方传值），所以这里创建后再回填实际计数。
        ImportRecordCmd cmd = new ImportRecordCmd();
        cmd.setModule(moduleKey);
        cmd.setFileName(fileName);
        cmd.setTemplateKey(template.templateKey());
        cmd.setStatus(RecordProcessStatusEnum.PROCESSING.getCode());
        Long importId = importRecordService.create(cmd);

        FeCrmImportRecord record = importRecordService.detail(importId);
        record.setTotalCount(rows.size());
        record.setSuccessCount(normalRowNumbers.size());
        record.setFailCount(rows.size() - normalRowNumbers.size());
        record.setPreviewPayload(toRowsJson(parsedRows));
        record.setErrorDetail(toErrorsJson(errors));
        importRecordService.update(toCmd(record));

        CrmImportPreviewVO vo = new CrmImportPreviewVO();
        vo.setImportId(importId);
        vo.setModule(moduleKey);
        CrmImportModuleEnum module = CrmImportModuleEnum.ofCode(moduleKey);
        vo.setModuleName(module == null ? template.templateName() : module.getLabel());
        vo.setFileName(fileName);
        vo.setTotalCount(rows.size());
        vo.setNormalCount(normalRowNumbers.size());
        vo.setAbnormalCount(rows.size() - normalRowNumbers.size());
        vo.setErrors(toErrorVos(errors));
        vo.setPreviewRows(parsedRows.size() > MAX_PREVIEW_ROWS
                ? parsedRows.subList(0, MAX_PREVIEW_ROWS)
                : parsedRows);
        return vo;
    }

    /**
     * 入库。
     *
     * <p>20261102-chenweihua：**这一方法刻意不加 {@code @Transactional}** ——
     * 导入要的是「能进多少进多少」，每一行各自成败。
     * 加了整批事务会有两个后果：
     * <ol>
     *   <li>一行失败 ⇒ 整批回滚 ⇒ 明明「成功 8 条失败 2 条」却一条都没进去，
     *       与 successCount / failCount 的设计自相矛盾；</li>
     *   <li>行内的写库方法（如客户新建）自己也带事务，
     *       它抛异常被本方法 catch 之后，事务已被标记 rollback-only，
     *       提交时抛 {@code UnexpectedRollbackException} ——
     *       表现是「明明捕获了异常，整批却还是失败」。</li>
     * </ol>
     * 不加事务后，每行的写入走它自己的事务（行内方法自带），
     * 失败只回滚那一行；导入记录的回填本身也有事务，不受影响。
     *
     * @param importId 导入记录 id（第 2 步预览返回的）
     * @return 入库结果
     */
    public CrmImportCommitVO commit(Long importId) {
        FeCrmImportRecord record = importRecordService.detail(importId);
        CrmImportTemplate template = requireTemplate(record.getTemplateKey() == null
                ? record.getModule()
                : record.getTemplateKey());
        List<List<String>> rows = parseRowsJson(record.getPreviewPayload());
        if (rows.isEmpty()) {
            throw new ServiceException("没有可导入的数据，请重新上传文件");
        }

        List<CrmImportError> errors = new ArrayList<>();
        int success = 0;
        for (int i = 0; i < rows.size(); i++) {
            int rowNumber = i + 1;
            List<String> values = rows.get(i);
            // 20261102-chenweihua：只跳过**致命**（error 级）的行。
            // 提醒级（warning，如「同名客户将被更新」）的行照常入库 ——
            // 原型说的就是「如果继续导入将会更新这条客户的数据」。
            // 早前按「有任何提示就跳过」处理，会把明明能导的行悄悄丢掉。
            if (hasFatalError(template.validate(rowNumber, values))) {
                continue;
            }
            CrmImportRowResult result = template.persist(rowNumber, values);
            if (result.success()) {
                success++;
            } else {
                errors.add(CrmImportError.invalid(rowNumber, null, result.message()));
            }
        }

        int fail = rows.size() - success;
        FeCrmImportRecord update = importRecordService.detail(importId);
        update.setSuccessCount(success);
        update.setFailCount(fail);
        update.setStatus(fail == 0 ? RecordProcessStatusEnum.SUCCESS.getCode() : RecordProcessStatusEnum.FAILED.getCode());
        update.setErrorDetail(toErrorsJson(errors));
        importRecordService.update(toCmd(update));

        CrmImportCommitVO vo = new CrmImportCommitVO();
        vo.setImportId(importId);
        vo.setTotalCount(rows.size());
        vo.setSuccessCount(success);
        vo.setFailCount(fail);
        vo.setErrors(toErrorVos(errors));
        vo.setStatus(update.getStatus());
        return vo;
    }

    /** 导入记录 → 更新命令 */
    private ImportRecordCmd toCmd(FeCrmImportRecord record) {
        ImportRecordCmd cmd = new ImportRecordCmd();
        cmd.setId(record.getId());
        cmd.setModule(record.getModule());
        cmd.setFileName(record.getFileName());
        cmd.setTotalCount(record.getTotalCount());
        cmd.setSuccessCount(record.getSuccessCount());
        cmd.setFailCount(record.getFailCount());
        cmd.setStatus(record.getStatus());
        cmd.setErrorMsg(record.getErrorMsg());
        cmd.setTemplateKey(record.getTemplateKey());
        cmd.setPreviewPayload(record.getPreviewPayload());
        cmd.setErrorDetail(record.getErrorDetail());
        cmd.setImportTime(record.getImportTime());
        cmd.setDeptId(record.getDeptId());
        return cmd;
    }

    /** 取模板，未接入的模块给出明确提示 */
    private CrmImportTemplate requireTemplate(String moduleKey) {
        if (StringUtils.isBlank(moduleKey)) {
            throw new ServiceException("导入模块不能为空");
        }
        CrmImportTemplate template = templateRegistry.find(moduleKey);
        if (template == null) {
            CrmImportModuleEnum module = CrmImportModuleEnum.ofCode(moduleKey);
            String name = module == null ? moduleKey : module.getLabel();
            throw new ServiceException("「" + name + "」的批量导入尚未接入，请先使用新增功能录入数据");
        }
        return template;
    }

    /** 行数据 → JSON 数组文本 */
    private String toRowsJson(List<List<String>> rows) {
        List<Map<String, Object>> list = new ArrayList<>(rows.size());
        for (List<String> row : rows) {
            Map<String, Object> item = new LinkedHashMap<>();
            for (int i = 0; i < row.size(); i++) {
                item.put(String.valueOf(i), row.get(i));
            }
            list.add(item);
        }
        // 20261102-chenweihua：**必须保留 null 值** ——
        // 默认配置会把值为 null 的键整个丢掉，于是「第 3 列空、第 5 列有值」的行
        // 存下来只剩 {"0":..,"4":..}，读回时列位置对不上。
        // 行用「下标 → 值」的 map 存而不是数组，就是为了让空单元格**占住自己的列号**。
        return JSONUtil.toJsonStr(list, JSONConfig.create().setIgnoreNullValue(false));
    }

    /** JSON 数组文本 → 行数据 */
    private List<List<String>> parseRowsJson(String json) {
        List<List<String>> rows = new ArrayList<>();
        if (StringUtils.isBlank(json)) {
            return rows;
        }
        try {
            List<?> list = JSONUtil.parseArray(json);
            for (Object item : list) {
                if (!(item instanceof Map<?, ?> map)) {
                    continue;
                }
                // 20261102-chenweihua：行长度按**最大列下标 + 1** 算，不能用 map.size() ——
                // map.size() 是「有几个格子」，前面有空单元格时会把后面的列整段截掉。
                // 表现是：预览里每一列都对，入库后「详细地址 / 备注信息」却是空的 ——
                // 静默丢字段，比直接报错难查得多。
                int size = 0;
                for (Object key : map.keySet()) {
                    size = Math.max(size, toColumnIndex(key) + 1);
                }
                List<String> row = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    Object value = map.get(String.valueOf(i));
                    row.add(value == null ? null : String.valueOf(value));
                }
                rows.add(row);
            }
        } catch (Exception e) {
            log.warn("导入预览数据解析失败：{}", e.getMessage());
            return rows;
        }
        return rows;
    }

    /** JSON 对象的键 → 列下标；不是数字的键按 -1 忽略 */
    private int toColumnIndex(Object key) {
        try {
            return Integer.parseInt(String.valueOf(key));
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /** 错误列表 → JSON 文本 */
    private String toErrorsJson(List<CrmImportError> errors) {
        List<Map<String, Object>> list = new ArrayList<>(errors.size());
        for (CrmImportError error : errors) {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("row", error.row());
            item.put("field", error.field());
            item.put("message", error.message());
            item.put("severity", error.severity() == null ? null : error.severity().getCode());
            list.add(item);
        }
        return JSONUtil.toJsonStr(list);
    }

    /** 错误列表 → VO */
    private List<CrmImportErrorVO> toErrorVos(List<CrmImportError> errors) {
        List<CrmImportErrorVO> list = new ArrayList<>(errors.size());
        for (CrmImportError error : errors) {
            CrmImportErrorVO vo = new CrmImportErrorVO();
            vo.setRow(error.row());
            vo.setField(error.field());
            vo.setMessage(error.message());
            vo.setSeverity(error.severity() == null ? null : error.severity().getCode());
            list.add(vo);
        }
        return list;
    }

    /**
     * 这一行有没有致命错误。
     *
     * <p>20261102-chenweihua：只有 error 级才致命；
     * warning 级（如同名会被更新）这行照导。
     */
    private boolean hasFatalError(List<CrmImportError> errors) {
        if (errors == null || errors.isEmpty()) {
            return false;
        }
        for (CrmImportError error : errors) {
            if (error.severity() == CrmImportSeverityEnum.ERROR) {
                return true;
            }
        }
        return false;
    }
}
