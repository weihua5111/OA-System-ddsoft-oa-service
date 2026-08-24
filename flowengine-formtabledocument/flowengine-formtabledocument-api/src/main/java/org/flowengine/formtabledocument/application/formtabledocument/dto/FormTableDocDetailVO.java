package org.flowengine.formtabledocument.application.formtabledocument.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;
import org.flowengine.formtabledocument.infrastructure.formtabledocument.persistence.FeFormTableDocPO;

import java.util.List;
import java.util.Map;

/**
 * 表格文档详情 VO
 */
@Data
@Schema(description = "表格文档详情VO")
public class FormTableDocDetailVO {

    @Schema(description = "文档信息")
    private FeFormTableDocPO doc;

    @Schema(description = "用户权限列表")
    private List<Map<String, Object>> permissions;

    @Schema(description = "文档内容")
    private String content;

    @Schema(description = "可编辑用户ID列表")
    private List<String> editUserIds;

    @Schema(description = "可读用户ID列表")
    private List<String> readUserIds;
}
