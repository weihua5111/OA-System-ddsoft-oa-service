package org.flowengine.reservation.domain.valueobject;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 签到取证凭据的校验与定位派生测试。
 *
 * <p>规则原在 QueueApplicationService 的 validateEvidence/buildLocation 私有方法里。
 * 异常文案原样透出到前端 toast，本测试逐字锁住；坐标边界（±90/±180）与
 * 空白方式回落 qrcode 的口径也一并钉住。
 */
@Tag("dev")
class CheckinEvidenceTest {

    private CheckinEvidence evidence(String mode, String qrToken, Double lat, Double lng,
                                     String location, Long photoOssId) {
        return new CheckinEvidence(mode, qrToken, lat, lng, location, photoOssId);
    }

    // ---------- validate：qrcode / code ----------

    @Test
    void 扫码与核销码持令牌通过() {
        assertDoesNotThrow(() -> evidence("qrcode", "token-1", null, null, null, null).validate());
        assertDoesNotThrow(() -> evidence("code", "123456", null, null, null, null).validate());
    }

    @Test
    void 扫码缺令牌拒绝且文案一致() {
        for (String mode : new String[]{"qrcode", "code"}) {
            for (String token : new String[]{null, "", "   "}) {
                ServiceException ex = assertThrows(ServiceException.class,
                        () -> evidence(mode, token, null, null, null, null).validate());
                assertEquals("请出示有效凭证后再签到", ex.getMessage());
            }
        }
    }

    @Test
    void 方式为空白按扫码口径校验() {
        for (String mode : new String[]{null, "", "   "}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> evidence(mode, null, null, null, null, null).validate());
            assertEquals("请出示有效凭证后再签到", ex.getMessage());
        }
        assertDoesNotThrow(() -> evidence(null, "token-1", null, null, null, null).validate());
    }

    // ---------- validate：location ----------

    @Test
    void 定位签到坐标齐备通过() {
        assertDoesNotThrow(() -> evidence("location", null, 30.5, 114.3, null, null).validate());
    }

    @Test
    void 定位缺任一坐标拒绝且文案一致() {
        ServiceException noLat = assertThrows(ServiceException.class,
                () -> evidence("location", null, null, 114.3, null, null).validate());
        assertEquals("定位签到需要提供位置信息", noLat.getMessage());
        ServiceException noLng = assertThrows(ServiceException.class,
                () -> evidence("location", null, 30.5, null, null, null).validate());
        assertEquals("定位签到需要提供位置信息", noLng.getMessage());
    }

    @Test
    void 坐标越界拒绝且文案一致() {
        double[][] bad = {{90.1, 0}, {-90.1, 0}, {0, 180.1}, {0, -180.1}};
        for (double[] pair : bad) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> evidence("location", null, pair[0], pair[1], null, null).validate());
            assertEquals("位置信息不合法，请检查定位权限", ex.getMessage());
        }
    }

    @Test
    void 坐标恰在正负边界通过() {
        assertDoesNotThrow(() -> evidence("location", null, 90.0, 180.0, null, null).validate());
        assertDoesNotThrow(() -> evidence("location", null, -90.0, -180.0, null, null).validate());
    }

    // ---------- validate：manual ----------

    @Test
    void 人工代签有照片或有说明即通过() {
        assertDoesNotThrow(() -> evidence("manual", null, null, null, null, 9L).validate());
        assertDoesNotThrow(() -> evidence("manual", null, null, null, "老人不会用手机", null).validate());
    }

    @Test
    void 人工代签既无照片也无说明拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> evidence("manual", null, null, null, "   ", null).validate());
        assertEquals("人工代签必须上传现场照片或填写说明", ex.getMessage());
    }

    // ---------- validate：未知方式 ----------

    @Test
    void 未知签到方式拒绝并带原始方式码() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> evidence("face", null, null, null, null, null).validate());
        assertEquals("不支持的签到方式：face", ex.getMessage());
    }

    // ---------- locationText ----------

    @Test
    void 坐标齐备时派生结构化JSON文本() {
        assertEquals("{\"lat\":30.5,\"lng\":114.3}",
                evidence("location", null, 30.5, 114.3, "原始定位", null).locationText());
    }

    @Test
    void 缺任一坐标时退回原始定位信息() {
        assertEquals("原始定位",
                evidence("manual", null, null, 114.3, "原始定位", null).locationText());
        assertEquals("原始定位",
                evidence("manual", null, 30.5, null, "原始定位", null).locationText());
        assertNull(evidence("manual", null, null, null, null, 9L).locationText());
    }
}