package org.flowengine.studio.application.ai.vision;

import org.flowengine.studio.application.ai.vision.upload.HeuristicVirusScanner;
import org.flowengine.studio.application.ai.vision.upload.LocalVisionAssetStorage;
import org.flowengine.studio.application.ai.vision.upload.VisionPolicyService;
import org.flowengine.studio.application.ai.vision.upload.VisionUploadService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import javax.imageio.ImageIO;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * STUDIO-AI-21 WP1 上传安全验收：
 * 告知确认/租户开关/大小/SVG 拒绝/魔数/像素上限/病毒扫描/EXIF+元数据剥离/同租户去重/租户隔离/路径穿越防护。
 */
@Tag("local")
class VisionUploadSecurityTest {

    private static final String TENANT = "tenant-a";
    private static final Long USER = 1001L;

    @TempDir
    Path tempDir;

    private VisionSettings settings;
    private VisionTestSupport.InMemoryVisionAssetRepository repository;
    private LocalVisionAssetStorage storage;
    private VisionUploadService uploadService;

    @BeforeEach
    void setUp() {
        settings = VisionTestSupport.defaultSettings(tempDir);
        repository = new VisionTestSupport.InMemoryVisionAssetRepository();
        storage = new LocalVisionAssetStorage(settings);
        uploadService = new VisionUploadService(new VisionPolicyService(settings), repository, storage,
                new HeuristicVirusScanner(), settings);
    }

    private VisionUploadService.UploadOutcome upload(String tenant, byte[] bytes, Boolean notice) {
        return uploadService.upload(new VisionUploadService.UploadCommand(
                tenant, USER, false, null, "sample.png", bytes, notice));
    }

    private static VisionException expectCode(String code, Runnable action) {
        VisionException error = assertThrows(VisionException.class, action::run);
        assertEquals(code, error.code(), "错误码不符: " + error.getMessage());
        return error;
    }

    @Test
    void noticeMustBeAcknowledgedBeforeUpload() {
        byte[] image = VisionTestSupport.png(64, 48);
        expectCode(VisionConstants.ERR_NOTICE_REQUIRED, () -> upload(TENANT, image, null));
        expectCode(VisionConstants.ERR_NOTICE_REQUIRED, () -> upload(TENANT, image, false));
        assertTrue(repository.selectByIdAndTenant(1001L, TENANT) == null, "未确认告知不得登记资产");
    }

    @Test
    void tenantSwitchDisablesUpload() {
        settings.setDisabledTenants("tenant-blocked, tenant-other");
        expectCode(VisionConstants.ERR_TENANT_DISABLED,
                () -> upload("tenant-blocked", VisionTestSupport.png(32, 32), true));
        expectCode(VisionConstants.ERR_TENANT_DISABLED,
                () -> upload("TENANT-OTHER", VisionTestSupport.png(32, 32), true));
    }

    @Test
    void emptyFileRejected() {
        expectCode(VisionConstants.ERR_EMPTY_FILE, () -> upload(TENANT, new byte[0], true));
    }

    @Test
    void svgAndXmlRejected() {
        byte[] svg = "<svg xmlns=\"http://www.w3.org/2000/svg\"><script>alert(1)</script></svg>"
                .getBytes(StandardCharsets.UTF_8);
        expectCode(VisionConstants.ERR_SVG_REJECTED, () -> upload(TENANT, svg, true));
        byte[] xml = "<?xml version=\"1.0\"?><svg></svg>".getBytes(StandardCharsets.UTF_8);
        expectCode(VisionConstants.ERR_SVG_REJECTED, () -> upload(TENANT, xml, true));
    }

    @Test
    void nonImageMagicRejectedEvenWithImageExtension() {
        byte[] gif = "GIF89a-not-supported".getBytes(StandardCharsets.UTF_8);
        expectCode(VisionConstants.ERR_UNSUPPORTED_TYPE, () -> upload(TENANT, gif, true));
    }

    @Test
    void oversizeFileRejected() {
        byte[] tooLarge = new byte[(int) VisionConstants.MAX_BYTES + 1];
        expectCode(VisionConstants.ERR_TOO_LARGE, () -> upload(TENANT, tooLarge, true));
    }

    @Test
    void oversizedPixelDimensionsRejectedFromHeader() {
        // 8 字节 PNG 签名 + IHDR(13)：声明 20000 x 100 像素（超单边 12000 上限）
        ByteBuffer buffer = ByteBuffer.allocate(33);
        buffer.put(new byte[]{(byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A});
        buffer.putInt(13);
        buffer.put("IHDR".getBytes(StandardCharsets.US_ASCII));
        buffer.putInt(20000);
        buffer.putInt(100);
        buffer.put(new byte[]{8, 6, 0, 0, 0});
        buffer.putInt(0);
        expectCode(VisionConstants.ERR_TOO_MANY_PIXELS, () -> upload(TENANT, buffer.array(), true));
    }

    @Test
    void virusSignatureDetected() {
        byte[] clean = VisionTestSupport.png(64, 48);
        byte[] eicar = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"
                .getBytes(StandardCharsets.ISO_8859_1);
        byte[] infected = new byte[clean.length + eicar.length];
        System.arraycopy(clean, 0, infected, 0, clean.length);
        System.arraycopy(eicar, 0, infected, clean.length, eicar.length);
        expectCode(VisionConstants.ERR_VIRUS_DETECTED, () -> upload(TENANT, infected, true));
    }

    @Test
    void virusSignatureDetectedBeyondTwoMegabytePrefix() {
        // 旧实现只扫前 2MB：把 EICAR 特征夹带在 2MB 之后可绕过启发式扫描
        byte[] clean = VisionTestSupport.png(64, 48);
        byte[] eicar = "X5O!P%@AP[4\\PZX54(P^)7CC)7}$EICAR-STANDARD-ANTIVIRUS-TEST-FILE!$H+H*"
                .getBytes(StandardCharsets.ISO_8859_1);
        byte[] infected = new byte[clean.length + 2 * 1024 * 1024 + eicar.length];
        System.arraycopy(clean, 0, infected, 0, clean.length);
        System.arraycopy(eicar, 0, infected, clean.length + 2 * 1024 * 1024, eicar.length);
        expectCode(VisionConstants.ERR_VIRUS_DETECTED, () -> upload(TENANT, infected, true));
    }

    private static byte[] jpeg(int width, int height) {
        java.awt.image.BufferedImage image = new java.awt.image.BufferedImage(
                width, height, java.awt.image.BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = image.createGraphics();
        try {
            g.setColor(java.awt.Color.WHITE);
            g.fillRect(0, 0, width, height);
        } finally {
            g.dispose();
        }
        try {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            ImageIO.write(image, "jpg", out);
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    @Test
    void jpegTrailingBytesAfterEoiAreStrippedAndImageStillDecodes() throws Exception {
        byte[] jpeg = jpeg(120, 90);
        byte[] trailing = "TRAILINGDATA-AFTER-EOI".getBytes(StandardCharsets.ISO_8859_1);
        byte[] withTrailing = new byte[jpeg.length + trailing.length];
        System.arraycopy(jpeg, 0, withTrailing, 0, jpeg.length);
        System.arraycopy(trailing, 0, withTrailing, jpeg.length, trailing.length);

        VisionUploadService.UploadOutcome outcome = uploadService.upload(new VisionUploadService.UploadCommand(
                TENANT, USER, false, null, "sample.jpg", withTrailing, true));
        assertEquals("JPEG", outcome.asset().getFormat());
        assertEquals(120, outcome.asset().getWidth());
        assertEquals(90, outcome.asset().getHeight());
        byte[] stored = storage.load(outcome.asset().getStorageRef());
        String storedText = new String(stored, StandardCharsets.ISO_8859_1);
        assertFalse(storedText.contains("TRAILINGDATA-AFTER-EOI"), "JPEG EOI 后尾部数据必须被丢弃");
        var decoded = ImageIO.read(new ByteArrayInputStream(stored));
        assertNotNull(decoded, "剥离尾部后 JPEG 仍应可解码");
        assertEquals(120, decoded.getWidth());
        assertEquals(90, decoded.getHeight());
    }

    @Test
    void metadataChunksStrippedBeforeManagedStorage() throws Exception {
        byte[] base = VisionTestSupport.png(120, 90);
        byte[] withText = VisionTestSupport.insertPngChunk(base, "tEXt",
                "Comment\u0000secret-exif-marker".getBytes(StandardCharsets.ISO_8859_1));
        byte[] withTrailing = new byte[withText.length + 12];
        System.arraycopy(withText, 0, withTrailing, 0, withText.length);
        System.arraycopy("TRAILINGDATA".getBytes(StandardCharsets.ISO_8859_1), 0, withTrailing, withText.length, 12);

        VisionUploadService.UploadOutcome outcome = upload(TENANT, withTrailing, true);
        assertEquals(Boolean.TRUE, outcome.asset().getExifStripped());
        assertEquals(Boolean.TRUE, outcome.asset().getMetadataStripped());
        assertEquals("PNG", outcome.asset().getFormat());
        assertEquals(120, outcome.asset().getWidth());
        assertEquals(90, outcome.asset().getHeight());
        assertEquals(64, outcome.asset().getSha256().length());
        assertEquals("CLEAN", outcome.asset().getVirusScanStatus());

        byte[] stored = storage.load(outcome.asset().getStorageRef());
        String storedText = new String(stored, StandardCharsets.ISO_8859_1);
        assertFalse(storedText.contains("tEXt"), "tEXt 元数据块必须被剥离");
        assertFalse(storedText.contains("secret-exif-marker"), "元数据内容不得进入受管字节");
        assertFalse(storedText.contains("TRAILINGDATA"), "IEND 后尾部数据必须被丢弃");
        // 剥离后仍是可解码 PNG 且尺寸不变
        var decoded = ImageIO.read(new ByteArrayInputStream(stored));
        assertNotNull(decoded);
        assertEquals(120, decoded.getWidth());
        assertEquals(90, decoded.getHeight());
        // 视图与摘要不含原图 base64 / 原始字节
        Map<String, Object> view = outcome.view();
        assertFalse(view.containsKey("bytes"));
        assertFalse(view.containsKey("base64"));
        String summary = outcome.requestSummary().toString();
        assertFalse(summary.contains("base64"));
        assertFalse(summary.contains("data:image"));
        assertFalse(summary.contains("iVBOR"));
    }

    @Test
    void sameTenantDedupesByShaAndCrossTenantIsolated() {
        byte[] image = VisionTestSupport.png(80, 60);
        VisionUploadService.UploadOutcome first = upload(TENANT, image, true);
        assertFalse((Boolean) first.requestSummary().get("reused"));
        VisionUploadService.UploadOutcome second = upload(TENANT, image, true);
        assertEquals(first.asset().getId(), second.asset().getId(), "同租户同 sha256 应复用受管资产");
        assertEquals(Boolean.TRUE, second.requestSummary().get("reused"));

        Long assetId = first.asset().getId();
        assertNotNull(uploadService.requireAsset(TENANT, assetId));
        expectCode(VisionConstants.ERR_ASSET_NOT_FOUND,
                () -> uploadService.requireAsset("tenant-b", assetId));
    }

    @Test
    void storageRejectsPathTraversal() {
        expectCode(VisionConstants.ERR_FORBIDDEN, () -> storage.load("../escape.png"));
    }

    @Test
    void configExposesNoticeAndLimitsWithoutSecrets() {
        Map<String, Object> config = new VisionPolicyService(settings).config(TENANT);
        assertEquals(Boolean.TRUE, config.get("enabled"));
        assertEquals(Boolean.TRUE, config.get("noticeRequired"));
        assertTrue(String.valueOf(config.get("noticeText")).contains("视觉模型"));
        assertEquals(VisionConstants.MAX_BYTES, config.get("maxBytes"));
        assertEquals(Boolean.TRUE, config.get("exifStripping"));
        assertFalse(config.toString().contains("WORKAI_AI_API_KEY"));
    }
}
