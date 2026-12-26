package org.flowengine.audit.application.dto;

/**
 * 内控手册版本新增入参。
 */
public record StdHandbookCmd(
        Integer year,
        Integer versionNo,
        String title,
        String remark
) {
}
