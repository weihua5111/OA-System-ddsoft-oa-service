package org.flowengine.dataquery.application.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.dataquery.application.cmd.DataQuerySaveCmd;
import org.flowengine.dataquery.application.dto.ColumnVO;
import org.flowengine.dataquery.application.dto.DataQueryDetailVO;
import org.flowengine.dataquery.application.dto.DataQueryListVO;
import org.flowengine.dataquery.application.dto.PreviewVO;
import org.flowengine.dataquery.application.dto.QueryLogVO;
import org.flowengine.dataquery.application.support.DataQueryAudit;
import org.flowengine.dataquery.application.support.DeadlineParser;
import org.flowengine.dataquery.domain.common.Ids;
import org.flowengine.dataquery.domain.common.PageResult;
import org.flowengine.dataquery.domain.constant.DataQueryCodes;
import org.flowengine.dataquery.domain.entity.DataQueryConfig;
import org.flowengine.dataquery.domain.entity.DataQueryLog;
import org.flowengine.dataquery.domain.entity.DataQueryRow;
import org.flowengine.dataquery.domain.ports.DataQueryLogRepository;
import org.flowengine.dataquery.domain.ports.DataQueryRepository;
import org.flowengine.dataquery.domain.ports.DataQueryRowRepository;
import org.flowengine.dataquery.domain.ports.DataQueryUsageRepository;
import org.flowengine.dataquery.domain.ports.ExcelTableReader;
import org.flowengine.dataquery.domain.rule.DataQueryRules;
import org.flowengine.dataquery.domain.value.ColumnDef;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * 数据查询系统管理端应用服务：配置 CRUD + 表格解析入库 + 查询日志。
 *
 * <p>20261116-chenweihua：事务边界只包「配置与数据必须一起成功」的写操作；
 * 查询日志与公开查询不包事务（日志要在抛异常之后仍然留痕，包进事务会被回滚掉）。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataQueryManageService {

    private final DataQueryRepository configRepository;
    private final DataQueryRowRepository rowRepository;
    private final DataQueryLogRepository logRepository;
    private final DataQueryUsageRepository usageRepository;
    private final ExcelTableReader excelTableReader;

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789";
    private static final int CODE_LENGTH = 8;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final int SAMPLE_ROWS = 3;

    // ------------------------------------------------------------------ 查询

    public PageResult<DataQueryListVO> page(int pageNum, int pageSize, String keyword) {
        pageNum = Math.max(1, pageNum);
        pageSize = Math.min(Math.max(1, pageSize), DataQueryCodes.MAX_PAGE_SIZE);
        PageResult<DataQueryConfig> source = configRepository.selectPage(pageNum, pageSize, keyword);
        List<DataQueryListVO> rows = new ArrayList<>(source.getRows().size());
        for (DataQueryConfig config : source.getRows()) {
            rows.add(new DataQueryListVO(
                    String.valueOf(config.getId()),
                    config.getSysName(),
                    config.getLogoUrl(),
                    config.getStatus(),
                    config.getDataRowCount(),
                    config.getCreateBy(),
                    config.getCreateTime()));
        }
        return PageResult.of(rows, source.getTotal(), pageNum, pageSize);
    }

    public DataQueryDetailVO detail(String id) {
        return toDetail(requireConfig(Ids.parse(id)));
    }

    public PreviewVO preview(InputStream in, String fileName, Integer headerRow, Integer startRow) {
        if (headerRow == null) {
            throw new ServiceException("请填写表头行", DataQueryCodes.BAD_REQUEST);
        }
        if (startRow == null) {
            throw new ServiceException("请填写开始行", DataQueryCodes.BAD_REQUEST);
        }
        List<List<String>> table = excelTableReader.readAllRows(in, fileName);
        List<ColumnDef> columns = DataQueryRules.parseHeader(table, headerRow);
        if (startRow <= headerRow) {
            throw new ServiceException("开始行必须大于表头行（表头行 " + headerRow + "，开始行 " + startRow + "）",
                    DataQueryCodes.BAD_REQUEST);
        }
        int dataRows = DataQueryRules.countDataRows(table, columns, startRow);
        if (dataRows == 0) {
            throw new ServiceException("自第 " + startRow + " 行起没有读到任何数据", DataQueryCodes.BAD_REQUEST);
        }
        List<List<String>> samples = DataQueryRules.sampleRows(table, columns, startRow, SAMPLE_ROWS);
        return new PreviewVO(columns.stream().map(ColumnVO::from).toList(), dataRows, samples);
    }

    public PageResult<QueryLogVO> logs(String id, int pageNum, int pageSize) {
        Long queryId = Ids.parse(id);
        requireConfig(queryId);
        pageNum = Math.max(1, pageNum);
        pageSize = Math.min(Math.max(1, pageSize), DataQueryCodes.MAX_PAGE_SIZE);
        PageResult<DataQueryLog> source = logRepository.selectPage(queryId, pageNum, pageSize);
        List<QueryLogVO> rows = new ArrayList<>(source.getRows().size());
        for (DataQueryLog item : source.getRows()) {
            rows.add(new QueryLogVO(
                    String.valueOf(item.getId()),
                    item.getCreateTime(),
                    item.getSubjectType(),
                    item.getSubjectKey(),
                    item.getConditions(),
                    item.getResultCount() == null ? 0 : item.getResultCount(),
                    "1".equals(item.getDeducted()),
                    item.getOutcome(),
                    item.getElapsedMs(),
                    item.getIp()));
        }
        return PageResult.of(rows, source.getTotal(), pageNum, pageSize);
    }

    /** 公开查询链接（相对路径，前端拼 origin 后新窗口打开；反代前缀由前端 origin 自动带上） */
    public String openLink(String id) {
        DataQueryConfig config = requireConfig(Ids.parse(id));
        return "/dq/" + config.getAccessCode();
    }

    // ------------------------------------------------------------------ 写

    @Transactional(rollbackFor = Exception.class)
    public String create(InputStream in, String fileName, DataQuerySaveCmd cmd) {
        DataQueryConfig config = new DataQueryConfig();
        PreparedData prepared = prepare(in, fileName, cmd);
        applyFields(config, cmd, prepared);
        DataQueryRules.validateConfig(config);

        config.setAccessCode(generateAccessCode())
                .setStatus(DataQueryCodes.STATUS_ENABLED)
                .setDelFlag("0")
                .setVersion(1)
                .setDataRowCount(prepared.rows().size())
                .setFileName(fileName)
                .setCreateBy(DataQueryAudit.currentUsername())
                .setCreateTime(LocalDateTime.now());
        Long id = configRepository.insert(config);

        for (DataQueryRow row : prepared.rows()) {
            row.setQueryId(id);
        }
        rowRepository.batchInsert(prepared.rows());
        log.info("创建数据查询系统：id={}, name={}, rows={}", id, config.getSysName(), prepared.rows().size());
        return String.valueOf(id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void update(InputStream in, String fileName, DataQuerySaveCmd cmd) {
        DataQueryConfig config = requireConfig(Ids.parse(cmd.id()));
        if (cmd.version() != null && config.getVersion() != null && !Objects.equals(cmd.version(), config.getVersion())) {
            throw new ServiceException("配置已被他人修改，请刷新后重试", 412);
        }

        if (in != null) {
            // 换了新表格：旧行数据整体作废，按新表重新解析入库
            PreparedData prepared = prepare(in, fileName, cmd);
            applyFields(config, cmd, prepared);
            config.setFileName(fileName);
            config.setDataRowCount(prepared.rows().size());
            DataQueryRules.validateConfig(config);
            rowRepository.deleteByQueryId(config.getId());
            for (DataQueryRow row : prepared.rows()) {
                row.setQueryId(config.getId());
            }
            rowRepository.batchInsert(prepared.rows());
        } else {
            // 未换表格：只改配置；列选择必须与库内列快照对得上
            List<ColumnDef> known = config.getColumnNames();
            if (known == null || known.isEmpty()) {
                throw new ServiceException("原有表格列信息缺失，请重新上传表格", DataQueryCodes.BAD_REQUEST);
            }
            // 表头行/开始行直接决定库内已有行数据的列口径与行号，光改配置无法自洽：
            // 以前是静默忽略，用户会以为「保存成功但配置没变」，这里改成明确拒绝。
            if ((cmd.headerRow() != null && !Objects.equals(cmd.headerRow(), config.getHeaderRow()))
                    || (cmd.startRow() != null && !Objects.equals(cmd.startRow(), config.getStartRow()))) {
                throw new ServiceException("表头行 / 开始行与当前表格数据不符；如需调整请重新上传表格",
                        DataQueryCodes.BAD_REQUEST);
            }
            List<ColumnDef> resultColumns = DataQueryRules.resolveColumns(known, cmd.resultColumns(), "结果列");
            List<ColumnDef> queryColumns = DataQueryRules.resolveColumns(known, cmd.queryColumns(), "查询列");
            boolean queryColumnsChanged = !sameColumns(config.getQueryColumns(), queryColumns);
            config.setResultColumns(resultColumns).setQueryColumns(queryColumns).setColumnNames(known);
            applyCommonFields(config, cmd);
            DataQueryRules.validateConfig(config);
            if (queryColumnsChanged) {
                rebuildMatchKeys(config);
            }
        }

        config.setUpdateBy(DataQueryAudit.currentUsername()).setUpdateTime(LocalDateTime.now());
        int updated = configRepository.update(config);
        if (updated == 0) {
            throw new ServiceException("配置已被他人修改，请刷新后重试", 412);
        }
        log.info("更新数据查询系统：id={}, name={}, rows={}", config.getId(), config.getSysName(), config.getDataRowCount());
    }

    @Transactional(rollbackFor = Exception.class)
    public void changeStatus(String id, String status) {
        if (!DataQueryCodes.STATUS_ENABLED.equals(status) && !DataQueryCodes.STATUS_DISABLED.equals(status)) {
            throw new ServiceException("启用状态只能是 1（启用）或 0（停用）", DataQueryCodes.BAD_REQUEST);
        }
        Long queryId = Ids.parse(id);
        requireConfig(queryId);
        int updated = configRepository.updateStatus(queryId, status, DataQueryAudit.currentUsername());
        if (updated == 0) {
            throw new ServiceException("查询系统不存在或已删除", DataQueryCodes.BAD_REQUEST);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public void delete(String id) {
        Long queryId = Ids.parse(id);
        requireConfig(queryId);
        configRepository.logicDelete(queryId, DataQueryAudit.currentUsername());
        int removed = rowRepository.deleteByQueryId(queryId);
        // 计数行随系统一起清理；查询日志保留，作为历史审计记录（与「日志」入口一致）。
        int usageRemoved = usageRepository.deleteByQueryId(queryId);
        log.info("删除数据查询系统：id={}, 清理行数据={}, 清理计数行={}", queryId, removed, usageRemoved);
    }

    // ------------------------------------------------------------------ 内部

    private PreparedData prepare(InputStream in, String fileName, DataQuerySaveCmd cmd) {
        if (cmd.headerRow() == null || cmd.startRow() == null) {
            throw new ServiceException("请填写表头行与开始行", DataQueryCodes.BAD_REQUEST);
        }
        if (cmd.startRow() <= cmd.headerRow()) {
            throw new ServiceException("开始行必须大于表头行（表头行 " + cmd.headerRow() + "，开始行 " + cmd.startRow() + "）",
                    DataQueryCodes.BAD_REQUEST);
        }
        List<List<String>> table = excelTableReader.readAllRows(in, fileName);
        List<ColumnDef> columns = DataQueryRules.parseHeader(table, cmd.headerRow());
        List<ColumnDef> resultColumns = DataQueryRules.resolveColumns(columns, cmd.resultColumns(), "结果列");
        List<ColumnDef> queryColumns = DataQueryRules.resolveColumns(columns, cmd.queryColumns(), "查询列");
        List<DataQueryRow> rows = DataQueryRules.buildRows(table, columns, cmd.startRow(), queryColumns);
        return new PreparedData(columns, resultColumns, queryColumns, rows);
    }

    private void applyFields(DataQueryConfig config, DataQuerySaveCmd cmd, PreparedData prepared) {
        applyCommonFields(config, cmd);
        config.setHeaderRow(cmd.headerRow())
                .setStartRow(cmd.startRow())
                .setColumnNames(prepared.columns())
                .setResultColumns(prepared.resultColumns())
                .setQueryColumns(prepared.queryColumns());
    }

    private void applyCommonFields(DataQueryConfig config, DataQuerySaveCmd cmd) {
        config.setSysName(cmd.sysName() == null ? null : cmd.sysName().trim())
                .setLogoUrl(cmd.logoUrl())
                .setPromptText(cmd.promptText())
                .setQueryLimit(cmd.queryLimit() == null ? 0 : cmd.queryLimit())
                .setDeadline(DeadlineParser.parse(cmd.deadline()))
                .setAnonymousFlag(Boolean.FALSE.equals(cmd.anonymous())
                        ? DataQueryCodes.ANONYMOUS_OFF
                        : DataQueryCodes.ANONYMOUS_ON);
    }

    /**
     * 查询列变了，历史行的 match_key 全部失效 —— 必须按新顺序整体重算。
     * 不重算的后果是「配置改了但查询查不到」，且没有任何报错提示。
     */
    private void rebuildMatchKeys(DataQueryConfig config) {
        List<DataQueryRow> rows = rowRepository.listByQueryId(config.getId());
        if (rows.isEmpty()) {
            return;
        }
        List<ColumnDef> queryColumns = config.getQueryColumns();
        for (DataQueryRow row : rows) {
            String key = DataQueryRules.buildMatchKey(row.getVals(), queryColumns);
            if (key.length() > DataQueryCodes.MATCH_KEY_MAX_LENGTH) {
                throw new ServiceException(
                        "原表格第 " + row.getRowNo() + " 行的查询列取值合计 " + key.length()
                                + " 个字符，超过索引上限 " + DataQueryCodes.MATCH_KEY_MAX_LENGTH + " 个字符；"
                                + "请减少查询列或重新上传表格",
                        DataQueryCodes.BAD_REQUEST);
            }
            row.setMatchKey(key);
        }
        rowRepository.deleteByQueryId(config.getId());
        rowRepository.batchInsert(rows);
        log.info("查询列变更后重建 match_key：id={}, rows={}", config.getId(), rows.size());
    }

    private DataQueryConfig requireConfig(Long id) {
        DataQueryConfig config = configRepository.selectById(id);
        if (config == null) {
            throw new ServiceException("查询系统不存在或已删除", DataQueryCodes.BAD_REQUEST);
        }
        return config;
    }

    private String generateAccessCode() {
        for (int attempt = 0; attempt < 20; attempt++) {
            StringBuilder sb = new StringBuilder(CODE_LENGTH);
            for (int i = 0; i < CODE_LENGTH; i++) {
                sb.append(CODE_ALPHABET.charAt(RANDOM.nextInt(CODE_ALPHABET.length())));
            }
            String code = sb.toString();
            if (!configRepository.existsAccessCode(code)) {
                return code;
            }
        }
        throw new ServiceException("生成公开链接短码失败，请重试", DataQueryCodes.BAD_REQUEST);
    }

    private static boolean sameColumns(List<ColumnDef> left, List<ColumnDef> right) {
        if (left == null || right == null || left.size() != right.size()) {
            return false;
        }
        for (int i = 0; i < left.size(); i++) {
            if (left.get(i).getIdx() != right.get(i).getIdx()) {
                return false;
            }
        }
        return true;
    }

    private DataQueryDetailVO toDetail(DataQueryConfig config) {
        return new DataQueryDetailVO(
                String.valueOf(config.getId()),
                config.getSysName(),
                config.getLogoUrl(),
                config.getPromptText(),
                config.getHeaderRow(),
                config.getStartRow(),
                config.getResultColumns().stream().map(ColumnVO::from).toList(),
                config.getQueryColumns().stream().map(ColumnVO::from).toList(),
                config.getColumnNames().stream().map(ColumnVO::from).toList(),
                config.getQueryLimit(),
                config.getDeadline(),
                config.isAnonymousAllowed(),
                config.getStatus(),
                config.getFileName(),
                config.getDataRowCount(),
                config.getAccessCode(),
                config.getCreateBy(),
                config.getCreateTime(),
                config.getVersion());
    }

    /** 解析结果（一次文件读取得到的三件套） */
    private record PreparedData(List<ColumnDef> columns,
                                List<ColumnDef> resultColumns,
                                List<ColumnDef> queryColumns,
                                List<DataQueryRow> rows) {
    }
}
