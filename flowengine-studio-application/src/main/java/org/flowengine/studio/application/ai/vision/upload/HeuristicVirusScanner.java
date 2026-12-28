package org.flowengine.studio.application.ai.vision.upload;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * 20261227-chenweihua STUDIO-AI-21：默认病毒/恶意内容启发式扫描实现。
 * <p>
 * 检测 EICAR 测试特征、内嵌脚本/可执行文件标记等；只作为可插拔 {@link VirusScanPort} 的默认实现，
 * 不替代生产杀毒引擎（limitation 已在证据中登记）。
 */
@Component
public class HeuristicVirusScanner implements VirusScanPort {

    private static final List<String> SIGNATURES = List.of(
            "x5o!p%@ap[4\\pzx54(p^)7cc)7}$eicar-standard-antivirus-test-file",
            "<script",
            "<?php",
            "javascript:",
            "powershell -enc",
            "/bin/sh -c");

    @Override
    public ScanResult scan(byte[] data, String mimeType) {
        if (data == null || data.length == 0) {
            return ScanResult.clean("heuristic-v1");
        }
        byte[] sample = data.length > 2 * 1024 * 1024 ? java.util.Arrays.copyOf(data, 2 * 1024 * 1024) : data;
        String text = new String(sample, StandardCharsets.ISO_8859_1).toLowerCase(Locale.ROOT);
        for (String signature : SIGNATURES) {
            if (text.contains(signature)) {
                return ScanResult.blocked("heuristic-v1", "命中可疑特征: " + signature);
            }
        }
        // 可执行文件魔数夹带（MZ/ELF/PE）且声明为图片
        if (data.length > 4 && data[0] == 'M' && data[1] == 'Z') {
            return ScanResult.blocked("heuristic-v1", "图片内容包含可执行文件魔数");
        }
        if (data.length > 4 && data[0] == 0x7F && data[1] == 'E' && data[2] == 'L' && data[3] == 'F') {
            return ScanResult.blocked("heuristic-v1", "图片内容包含 ELF 魔数");
        }
        return ScanResult.clean("heuristic-v1");
    }
}
