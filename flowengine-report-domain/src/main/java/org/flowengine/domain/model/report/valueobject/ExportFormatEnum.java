package org.flowengine.domain.model.report.valueobject;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 导出格式枚举
 *
 * @author 陈伟华 Team
 * @since 2026-04-17
 */
@Getter
@AllArgsConstructor
public enum ExportFormatEnum {

    /**
     * PDF格式
     */
    PDF("PDF", "application/pdf", ".pdf"),

    /**
     * Excel格式
     */
    EXCEL("EXCEL", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", ".xlsx"),

    /**
     * Word格式
     */
    WORD("WORD", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", ".docx"),

    /**
     * HTML格式
     */
    HTML("HTML", "text/html", ".html");

    private final String code;
    private final String contentType;
    private final String extension;

    public static ExportFormatEnum getByCode(String code) {
        for (ExportFormatEnum format : values()) {
            if (format.getCode().equals(code)) {
                return format;
            }
        }
        return null;
    }

    public boolean isPdf() {
        return this == PDF;
    }

    public boolean isExcel() {
        return this == EXCEL;
    }

    public boolean isWord() {
        return this == WORD;
    }

    public boolean isHtml() {
        return this == HTML;
    }
}