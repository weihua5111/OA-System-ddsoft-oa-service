package org.flowengine.crm.application.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.core.utils.StringUtils;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.crm.application.cmd.CrmExportCmd;
import org.flowengine.crm.application.cmd.CrmExportColumn;
import org.flowengine.crm.application.export.CrmExportCsvWriter;
import org.flowengine.crm.application.export.CrmExportFile;
import org.flowengine.crm.application.export.CrmExportFileStore;
import org.flowengine.crm.application.export.CrmExportPage;
import org.flowengine.crm.application.export.CrmExportRowProvider;
import org.flowengine.crm.application.export.CrmExportRowValueExtractor;
import org.flowengine.crm.application.export.CrmExportTaskExecutor;
import org.flowengine.crm.application.support.CrmLoginContext;
import org.flowengine.crm.domain.entity.FeCrmExportRecord;
import org.flowengine.crm.domain.enums.RecordProcessStatusEnum;
import org.flowengine.crm.domain.repository.FeCrmExportRecordRepository;
import org.springframework.stereotype.Service;

import java.io.BufferedWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 全量导出任务应用服务。
 *
 * <p>20261026-chenweihua：全量导出是**异步任务**（原型「导出处理中」面板）——
 * 建一条 processing 记录就立刻把 id 返回给前端，文件在后台线程池里生成，
 * 前端轮询进度，看到 100 才出现「下载导出文件」。
 *
 * <p>之所以不能同步导出：一次全量导出可能上万行，
 * 同步做会让 HTTP 请求挂几十秒甚至超时，用户只看到「转圈」，
 * 还不确定任务到底成没成。异步化之后，任务的成败、进度、失败原因都留在
 * fe_crm_export_record 里，用户十分钟后回来也知道「那次导出失败了，原因是 XXX」。
 *
 * <p><b>取数按模块注册</b>（{@link CrmExportRowProvider}）：每个模块一个实现，
 * 走该模块既有的 Repository，筛选条件映射成该模块的 Query ——
 * 导出的范围必须与列表页看到的完全一致。
 */
@Slf4j
/**
 * 20261026-chenweihua：显式 Bean 名，CRM 模块统一 crm 前缀。
 * Spring 默认取「首字母小写的类名」当 Bean 名，与其它模块同名类会直接抢名导致启动失败。
 */
@Service("crmExportApplicationService")
public class CrmExportApplicationService {

    /** 每批取数条数：一次一万行会把内存打满，一千行是取数与内存的平衡点 */
    private static final int BATCH_SIZE = 1000;

    /** 累计导出条数上限：超过就是「用户误点了全量导出」，直接判失败而不是把库拖垮 */
    private static final int MAX_EXPORT_ROWS = 100000;

    /** 文件名里的时间戳格式 */
    private static final DateTimeFormatter FILE_NAME_TIME = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    /** 文件名最大长度（不含时间戳与扩展名） */
    private static final int MAX_FILE_NAME_LENGTH = 80;

    /** 逻辑删除标记：0 有效 */
    private static final String NOT_DELETED = "0";

    /** 下载地址前缀：file_url 存的是下载地址，不是磁盘路径 */
    private static final String DOWNLOAD_URL_PREFIX = "/crm/export-record/";

    private final FeCrmExportRecordRepository exportRecordRepository;

    private final ExportRecordApplicationService exportRecordService;

    private final CrmExportFileStore fileStore;

    /** 取值器：按列 key 从实体取值，取不到留空 */
    private final CrmExportRowValueExtractor valueExtractor;

    /** 导出任务线程池（模块独立虚拟线程池） */
    private final CrmExportTaskExecutor exportExecutor;

    /** 模块 → 取数实现 */
    private final Map<String, CrmExportRowProvider> providers;

    public CrmExportApplicationService(FeCrmExportRecordRepository exportRecordRepository,
                                       ExportRecordApplicationService exportRecordService,
                                       CrmExportFileStore fileStore,
                                       CrmExportRowValueExtractor valueExtractor,
                                       List<CrmExportRowProvider> rowProviders,
                                       CrmExportTaskExecutor exportExecutor) {
        this.exportRecordRepository = exportRecordRepository;
        this.exportRecordService = exportRecordService;
        this.fileStore = fileStore;
        this.valueExtractor = valueExtractor;
        this.exportExecutor = exportExecutor;
        this.providers = rowProviders.stream()
                .collect(Collectors.toMap(CrmExportRowProvider::module, Function.identity(), (a, b) -> a));
    }

    /**
     * 创建导出任务：立刻落一条 processing 记录并返回 id，文件在后台生成。
     *
     * @return 导出记录 id
     */
    public Long createTask(CrmExportCmd cmd) {
        if (cmd == null) {
            throw new ServiceException("导出参数不能为空");
        }
        if (StringUtils.isBlank(cmd.getModule())) {
            throw new ServiceException("导出模块不能为空");
        }
        String module = cmd.getModule().trim();
        List<CrmExportColumn> columns = normalizeColumns(cmd.getColumns());
        if (columns.isEmpty()) {
            throw new ServiceException("导出列不能为空");
        }
        String fileName = buildFileName(module, cmd.getFileName());

        Long id = IdWorker.getId();
        FeCrmExportRecord record = new FeCrmExportRecord();
        record.setId(id);
        record.setModule(module);
        record.setFileName(fileName);
        record.setFileUrl(downloadUrl(id));
        // 条数与进度都从 0 起步：文件还没生成，谁也不知道会导出多少行
        record.setTotalCount(0);
        record.setProgress(0);
        record.setStatus(RecordProcessStatusEnum.PROCESSING.getCode());
        // 导出人以登录人为准：这份文件是谁导出的必须可信，不能由前端自报
        record.setCreatorId(currentUserId());
        record.setCreatorName(currentUserName());
        record.setDeptId(currentDeptId());
        record.setDelFlag(NOT_DELETED);
        record.setVersion(0);
        record.setCreateBy(currentUserId());
        record.setUpdateBy(currentUserId());
        exportRecordRepository.insert(record);

        // 后台生成文件：任务已落库，返回 id 后前端开始轮询进度
        Map<String, Object> query = cmd.getQuery();
        // 20261026-chenweihua：请求线程里把「谁导的」捕获下来带进后台线程 ——
        // 后台线程没有登录态，不带的话数据范围会收敛成恒不匹配的归属值，导出文件是空的
        CrmLoginContext loginContext = CrmLoginContext.capture();
        exportExecutor.execute(() -> loginContext.runWith(() -> runExport(id, module, columns, query, fileName)));
        log.info("[CRM·导出] 导出任务已创建 id={} module={} file={}", id, module, fileName);
        return id;
    }

    /**
     * 准备下载：校验导出记录状态并解析文件路径。
     *
     * <p>20261026-chenweihua：只有 success 的记录才能下载 ——
     * 处理中的文件还没写完，失败的记录根本没有文件，
     * 让用户下到一个半截文件比直接报错更糟。
     */
    public CrmExportFile prepareDownload(Long id) {
        if (id == null) {
            throw new ServiceException("导出记录 id 不能为空");
        }
        FeCrmExportRecord record = exportRecordService.detail(id);
        String status = record.getStatus();
        if (!RecordProcessStatusEnum.SUCCESS.getCode().equals(status)) {
            if (RecordProcessStatusEnum.FAILED.getCode().equals(status)) {
                throw new ServiceException("导出失败：" + record.getErrorMsg());
            }
            throw new ServiceException("导出文件尚未生成完成");
        }
        if (StringUtils.isBlank(record.getFileName())) {
            throw new ServiceException("导出记录缺少文件名");
        }
        Path path = fileStore.resolve(record.getFileName());
        if (!Files.exists(path)) {
            throw new ServiceException("导出文件不存在或已被清理");
        }
        CrmExportFile file = new CrmExportFile();
        file.setFileName(record.getFileName());
        file.setPath(path);
        return file;
    }

    /**
     * 后台生成导出文件。
     *
     * <p>异常必须落库（status=failed + error_msg）—— 静默丢失的话，
     * 用户看到的永远是「处理中」，既不知道成没成，也不知道原因。
     */
    private void runExport(Long id,
                           String module,
                           List<CrmExportColumn> columns,
                           Map<String, Object> rawQuery,
                           String fileName) {
        try {
            CrmExportRowProvider provider = providers.get(module);
            if (provider == null) {
                markFailed(id, "暂不支持导出 " + module + " 模块");
                return;
            }
            Path file = fileStore.resolve(fileName);
            int written = 0;
            boolean overflow = false;
            long declaredTotal = -1;
            try (BufferedWriter writer = fileStore.openWriter(file)) {
                // BOM 必须写在最前面：Excel 靠它判断编码，没有 BOM 的 UTF-8 CSV 打开是乱码
                writer.write(CrmExportCsvWriter.BOM);
                CrmExportCsvWriter.writeHeader(writer, columns);
                int pageNum = 1;
                while (written < MAX_EXPORT_ROWS) {
                    CrmExportPage page = provider.fetchPage(rawQuery, pageNum, BATCH_SIZE);
                    List<?> rows = page.getRows();
                    if (rows == null || rows.isEmpty()) {
                        break;
                    }
                    if (declaredTotal < 0) {
                        declaredTotal = page.getTotal();
                        if (declaredTotal > MAX_EXPORT_ROWS) {
                            overflow = true;
                            break;
                        }
                    }
                    for (Object row : rows) {
                        if (written >= MAX_EXPORT_ROWS) {
                            overflow = true;
                            break;
                        }
                        CrmExportCsvWriter.writeRow(writer, rowValues(row, columns));
                        written++;
                    }
                    exportRecordService.updateProgress(id, progressOf(written, declaredTotal));
                    if (overflow || rows.size() < BATCH_SIZE) {
                        break;
                    }
                    pageNum++;
                }
            }
            if (overflow) {
                markFailed(id, "导出条数超过上限");
                deleteQuietly(file);
                return;
            }
            exportRecordService.markSuccess(id, written, downloadUrl(id));
            log.info("[CRM·导出] 导出任务完成 id={} module={} rows={}", id, module, written);
        } catch (Exception e) {
            log.error("[CRM·导出] 导出任务失败 id={} module={}", id, module, e);
            markFailed(id, "导出失败：" + rootMessage(e));
        }
    }

    /** 回写失败状态：这一步本身也不能抛，否则失败原因就丢了 */
    private void markFailed(Long id, String message) {
        try {
            exportRecordService.markFailed(id, message);
        } catch (Exception e) {
            log.error("[CRM·导出] 回写失败状态出错 id={}", id, e);
        }
    }

    /** 进度换算：处理中最多到 99，到 100 由成功回写时统一置 */
    private int progressOf(int written, long total) {
        if (total <= 0) {
            return 99;
        }
        long percent = written * 100L / total;
        return (int) Math.max(0L, Math.min(99L, percent));
    }

    /** 一行的取值：按列 key 从实体里取，取不到留空 */
    private List<String> rowValues(Object row, List<CrmExportColumn> columns) {
        List<String> values = new ArrayList<>(columns.size());
        for (CrmExportColumn column : columns) {
            values.add(valueExtractor.extract(row, column.getKey(), column.getLabels()));
        }
        return values;
    }

    /** 导出列清洗：去掉没有 key 的列，key 重复的只留第一列 */
    private List<CrmExportColumn> normalizeColumns(List<CrmExportColumn> columns) {
        List<CrmExportColumn> result = new ArrayList<>();
        if (columns == null) {
            return result;
        }
        for (CrmExportColumn column : columns) {
            if (column == null || StringUtils.isBlank(column.getKey())) {
                continue;
            }
            boolean duplicated = result.stream().anyMatch(item -> column.getKey().equals(item.getKey()));
            if (!duplicated) {
                result.add(column);
            }
        }
        return result;
    }

    /**
     * 生成导出文件名。
     *
     * <p>20261026-chenweihua：文件名会参与路径拼接，必须先剥掉路径分隔符与控制字符；
     * 再拼时间戳保证同一模块多次导出的文件不互相覆盖。
     */
    private String buildFileName(String module, String rawName) {
        String base = StringUtils.isBlank(rawName) ? module : rawName.trim();
        if (base.toLowerCase(Locale.ROOT).endsWith(".csv")) {
            base = base.substring(0, base.length() - 4);
        }
        base = base.replaceAll("[\\\\/:*?\"<>|\\p{Cntrl}]", "_").trim();
        if (base.isEmpty()) {
            base = module;
        }
        if (base.length() > MAX_FILE_NAME_LENGTH) {
            base = base.substring(0, MAX_FILE_NAME_LENGTH);
        }
        return base + "_" + LocalDateTime.now().format(FILE_NAME_TIME) + ".csv";
    }

    /** 下载地址 */
    private String downloadUrl(Long id) {
        return DOWNLOAD_URL_PREFIX + id + "/download";
    }

    /** 删除半截文件（导出超限时清理） */
    private void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (Exception e) {
            log.warn("[CRM·导出] 清理半截导出文件失败 path={}", file, e);
        }
    }

    /** 异常信息：取最内层的原因，堆栈太长写进库里没意义 */
    private String rootMessage(Throwable e) {
        Throwable cause = e;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        String message = cause.getMessage();
        return StringUtils.isBlank(message) ? cause.getClass().getSimpleName() : message;
    }

    /** 当前登录人 id，取不到返回 null */
    private Long currentUserId() {
        try {
            return LoginHelper.getUserId();
        } catch (Exception e) {
            return null;
        }
    }

    /** 当前登录人姓名，取不到返回 null */
    private String currentUserName() {
        try {
            return LoginHelper.getNickName();
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 当前登录人部门，取不到返回 null
     */
    private Long currentDeptId() {
        try {
            return LoginHelper.getDeptId();
        } catch (Exception e) {
            return null;
        }
    }
}
