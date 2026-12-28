package org.flowengine.studio.application.document;

/**
 * STUDIO-AI-03-WP2：UI Document v2 Schema 加载失败（文件不存在/读取失败/JSON 损坏/根不是对象/含不支持关键字）。
 * 与前端 WP1 UiDocumentSchemaLoadError 同口径：携带实际 schemaPath 与底层 detail。
 * 20261227-chenweihua
 */
public class UiDocumentSchemaLoadException extends RuntimeException {

    private final String schemaPath;
    private final String detail;

    public UiDocumentSchemaLoadException(String message, String schemaPath, String detail) {
        super(message);
        this.schemaPath = schemaPath;
        this.detail = detail;
    }

    public UiDocumentSchemaLoadException(String message, String schemaPath, String detail, Throwable cause) {
        super(message, cause);
        this.schemaPath = schemaPath;
        this.detail = detail;
    }

    public String schemaPath() {
        return schemaPath;
    }

    public String detail() {
        return detail;
    }
}
