package org.flowengine.filemanager.application.filemanager.service;

import org.flowengine.filemanager.domain.service.filemanager.FileStorage;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261115-chenweihua：P2-04 DLP 敏感检测正则回归。
 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class DlpScanServiceTest {

    @Mock
    private FileStorage fileStorage;

    @InjectMocks
    private DlpScanService dlpScanService;

    @Test
    void detectsIdCard() {
        Set<String> hits = dlpScanService.scanContent("身份证号 110101199003077758 请保密");
        assertTrue(hits.contains("身份证"));
    }

    @Test
    void detectsPhone() {
        Set<String> hits = dlpScanService.scanContent("联系电话 13812345678");
        assertTrue(hits.contains("手机号"));
    }

    @Test
    void detectsBankCard() {
        Set<String> hits = dlpScanService.scanContent("卡号 6222021234567890123");
        assertTrue(hits.contains("银行卡"));
    }

    @Test
    void cleanContentNoHit() {
        Set<String> hits = dlpScanService.scanContent("这是一段普通文本，没有敏感信息。order 12345");
        assertTrue(hits.isEmpty());
    }

    @Test
    void shortNumberNotPhone() {
        // 10 位数字不应误判为手机号
        Set<String> hits = dlpScanService.scanContent("编号 1381234567");
        assertFalse(hits.contains("手机号"));
    }

    @Test
    void scannableSuffix() {
        assertTrue(dlpScanService.isScannable("txt"));
        assertTrue(dlpScanService.isScannable("CSV"));
        assertFalse(dlpScanService.isScannable("docx"));
        assertFalse(dlpScanService.isScannable(null));
    }
}