package org.flowengine.studio.application.ai.vision;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * 20261227-chenweihua STUDIO-AI-21：视觉复刻常量（安全上限/错误码/视口）。
 * 与 spec/studio/vision-protocol/v1.json 保持一致。
 */
public final class VisionConstants {

    private VisionConstants() {
    }

    public static final String SIR_VERSION = "1.0";
    public static final long MAX_BYTES = 10L * 1024 * 1024;
    public static final long MAX_PIXELS = 40_000_000L;
    public static final int MAX_DIMENSION = 12_000;
    /** 解压后允许的最大估算字节数（防解码炸弹）。 */
    public static final long MAX_DECOMPRESSED_BYTES = 160L * 1024 * 1024;
    public static final int MAX_SIR_CHILDREN = 400;
    public static final int MAX_SECTIONS = 80;

    public static final Set<String> ALLOWED_FORMATS = Set.of("PNG", "JPEG", "WEBP");

    /** 错误码（与 vision-protocol/v1.json enums.errorCode 一致）。 */
    public static final String ERR_BAD_REQUEST = "VISION_BAD_REQUEST";
    public static final String ERR_NOTICE_REQUIRED = "VISION_NOTICE_REQUIRED";
    public static final String ERR_TENANT_DISABLED = "VISION_TENANT_DISABLED";
    public static final String ERR_EMPTY_FILE = "VISION_EMPTY_FILE";
    public static final String ERR_TOO_LARGE = "VISION_TOO_LARGE";
    public static final String ERR_UNSUPPORTED_TYPE = "VISION_UNSUPPORTED_TYPE";
    public static final String ERR_SVG_REJECTED = "VISION_SVG_REJECTED";
    public static final String ERR_TOO_MANY_PIXELS = "VISION_TOO_MANY_PIXELS";
    public static final String ERR_CORRUPT_IMAGE = "VISION_CORRUPT_IMAGE";
    public static final String ERR_VIRUS_DETECTED = "VISION_VIRUS_DETECTED";
    public static final String ERR_ASSET_NOT_FOUND = "VISION_ASSET_NOT_FOUND";
    public static final String ERR_RUN_NOT_FOUND = "VISION_RUN_NOT_FOUND";
    public static final String ERR_FORBIDDEN = "VISION_FORBIDDEN";
    public static final String ERR_MODEL_UNAVAILABLE = "MODEL_CAPABILITY_UNAVAILABLE";
    public static final String ERR_MODEL_TRUNCATED = "MODEL_TRUNCATED";
    public static final String ERR_SIR_TRUNCATED = "SIR_TRUNCATED";
    public static final String ERR_SIR_INVALID = "SIR_INVALID_JSON";
    public static final String ERR_VALIDATION_FAILED = "VALIDATION_FAILED";
    public static final String ERR_UNSAFE_OUTPUT = "UNSAFE_OUTPUT";
    public static final String ERR_OCR_UNAVAILABLE = "OCR_UNAVAILABLE";
    public static final String ERR_RENDER_FAILED = "RENDER_FAILED";
    public static final String ERR_DRAFT_FAILED = "DRAFT_CREATE_FAILED";
    public static final String ERR_INTERNAL = "VISION_INTERNAL_ERROR";

    public static final List<String> ERROR_CODES = List.of(
            ERR_BAD_REQUEST, ERR_NOTICE_REQUIRED, ERR_TENANT_DISABLED, ERR_EMPTY_FILE, ERR_TOO_LARGE,
            ERR_UNSUPPORTED_TYPE, ERR_SVG_REJECTED, ERR_TOO_MANY_PIXELS, ERR_CORRUPT_IMAGE, ERR_VIRUS_DETECTED,
            ERR_ASSET_NOT_FOUND, ERR_RUN_NOT_FOUND, ERR_FORBIDDEN, ERR_MODEL_UNAVAILABLE, ERR_MODEL_TRUNCATED,
            ERR_SIR_TRUNCATED,
            ERR_SIR_INVALID, ERR_VALIDATION_FAILED, ERR_UNSAFE_OUTPUT, ERR_OCR_UNAVAILABLE, ERR_RENDER_FAILED,
            ERR_DRAFT_FAILED, ERR_INTERNAL);

    /** 允许的视口宽度（§4.9 多视口）；高度统一 900（对齐 AI-24 夹具 1440×900）。 */
    public static final List<Integer> VIEWPORT_WIDTHS = List.of(1440, 768, 390);
    public static final int VIEWPORT_HEIGHT = 900;

    public static Set<String> allowedCatalogTypes() {
        return new LinkedHashSet<>(List.of(
                "frame", "flex", "space", "grid", "split", "card", "text", "button", "input", "select", "checkbox",
                "switch", "textarea", "date", "table", "image", "chart", "tabs", "tag", "timeline", "tree", "steps",
                "avatar", "divider", "progress", "statistic", "list", "descriptions", "radio", "icon", "pageHeader",
                "menu", "breadcrumb", "pagination", "alert", "result", "empty", "badge", "collapse", "slider", "rate",
                "upload", "modal", "drawer", "popover", "tooltip", "biz-calendar", "biz-calendar1", "biz-calendar2"));
    }
}
