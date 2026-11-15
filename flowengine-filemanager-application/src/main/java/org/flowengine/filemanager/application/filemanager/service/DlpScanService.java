package org.flowengine.filemanager.application.filemanager.service;

import lombok.extern.slf4j.Slf4j;
import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 20261115-chenweihua：P2-04 DLP 敏感内容检测（轻量正则引擎，无外部依赖）。
 *
 * <p>对文本类文件扫描身份证 / 手机号 / 银行卡等敏感模式，命中即在文件标签上打「敏感」标记，
 * 供后续「敏感文件禁外链/禁下载」策略（清单 P2-04 联动项）使用。Office/PDF 正文抽取需 Tika，
 * 属后续增强；本服务先覆盖 txt/md/csv/log/json/xml 等纯文本。</p>
 *
 * <p>扫描在上传合并后异步触发，失败不阻断上传；只读文件内容，不改动原文。</p>
 */
@Slf4j
@Service
public class DlpScanService {

    /** 敏感标签名（与前端标签云/筛选口径一致） */
    public static final String SENSITIVE_TAG = "敏感";

    /** 可扫描的纯文本扩展名 */
    private static final List<String> TEXT_SUFFIXES = List.of(
            "txt", "md", "csv", "log", "json", "xml", "html", "htm", "yml", "yaml", "properties", "sql", "java", "js", "ts", "py");

    /** 单文件扫描字节上限（1MB），避免超大文本拖慢上传 */
    private static final long MAX_SCAN_BYTES = 1024 * 1024;

    /** 18 位身份证（末位可为 X）；前后须非数字，避免误命中长数字串子段 */
    private static final Pattern ID_CARD = Pattern.compile("(?<!\\d)\\d{17}[\\dXx](?!\\d)");
    /** 11 位大陆手机号 */
    private static final Pattern PHONE = Pattern.compile("(?<!\\d)1[3-9]\\d{9}(?!\\d)");
    /** 16-19 位银行卡号 */
    private static final Pattern BANK_CARD = Pattern.compile("(?<!\\d)\\d{16,19}(?!\\d)");

    private final FileStorage fileStorage;

    public DlpScanService(FileStorage fileStorage) {
        this.fileStorage = fileStorage;
    }

    /** 是否可扫描的文本类型 */
    public boolean isScannable(String suffix) {
        return suffix != null && TEXT_SUFFIXES.contains(suffix.toLowerCase());
    }

    /**
     * 扫描文本内容，返回命中的敏感类型集合（身份证/手机号/银行卡）。
     */
    public Set<String> scanContent(String content) {
        Set<String> hits = new LinkedHashSet<>();
        if (content == null || content.isEmpty()) {
            return hits;
        }
        if (ID_CARD.matcher(content).find()) {
            hits.add("身份证");
        }
        if (PHONE.matcher(content).find()) {
            hits.add("手机号");
        }
        // 银行卡与身份证有重叠，单独计数时排除已被身份证命中的情形由调用方按需处理
        if (BANK_CARD.matcher(content).find()) {
            hits.add("银行卡");
        }
        return hits;
    }

    /**
     * 扫描物理文件（仅文本类型，限长读取）。返回命中的敏感类型；不可扫描/失败返回空集。
     */
    public Set<String> scanFile(String physicalPath, String suffix) {
        if (!isScannable(suffix) || physicalPath == null || !fileStorage.exists(physicalPath)) {
            return Set.of();
        }
        try (InputStream in = fileStorage.open(physicalPath);
             BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            StringBuilder sb = new StringBuilder();
            char[] buffer = new char[8192];
            long total = 0;
            int n;
            while ((n = reader.read(buffer)) != -1 && total < MAX_SCAN_BYTES) {
                sb.append(buffer, 0, n);
                total += n;
            }
            return scanContent(sb.toString());
        } catch (Exception e) {
            log.warn("[DLP] 扫描失败，跳过: path={}", physicalPath, e);
            return Set.of();
        }
    }

    /** 供 Matcher 使用的辅助（保留以便后续按类型计数扩展） */
    @SuppressWarnings("unused")
    private static boolean find(Pattern p, String s) {
        Matcher m = p.matcher(s);
        return m.find();
    }
}