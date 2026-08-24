package org.flowengine.admin.web.personnel.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 批量导入结果 DTO
 *
 * @author 陈伟华
 */
@Data
@Schema(description = "批量导入结果")
public class ImportResultDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Schema(description = "成功数量")
    private Integer successCount = 0;

    @Schema(description = "失败数量")
    private Integer failCount = 0;

    @Schema(description = "总数量")
    private Integer totalCount = 0;

    @Schema(description = "跳过数量")
    private Integer skipCount = 0;

    @Schema(description = "失败明细")
    private List<ImportError> failList = new ArrayList<>();

    @Schema(description = "导入消息")
    private String message;

    @Data
    public static class ImportError {
        @Schema(description = "行号")
        private Integer row;

        @Schema(description = "字段名")
        private String field;

        @Schema(description = "错误原因")
        private String reason;

        @Schema(description = "原始数据")
        private String rawData;

        public ImportError() {}

        public ImportError(Integer row, String field, String reason) {
            this.row = row;
            this.field = field;
            this.reason = reason;
        }

        public ImportError(Integer row, String field, String reason, String rawData) {
            this.row = row;
            this.field = field;
            this.reason = reason;
            this.rawData = rawData;
        }
    }

    public void addError(Integer row, String field, String reason) {
        this.failCount++;
        this.failList.add(new ImportError(row, field, reason));
    }

    public void addError(Integer row, String field, String reason, String rawData) {
        this.failCount++;
        this.failList.add(new ImportError(row, field, reason, rawData));
    }

    public void incrementSuccess() {
        this.successCount++;
    }

    public void incrementSkip() {
        this.skipCount++;
    }

    public void setTotalCount(Integer totalCount) {
        this.totalCount = totalCount;
    }

    public boolean hasErrors() {
        return this.failCount > 0;
    }

    public boolean isAllSuccess() {
        return this.failCount == 0 && this.skipCount == 0;
    }

    public String getSummaryMessage() {
        if (isAllSuccess()) {
            return String.format("导入成功！共导入 %d 条数据", successCount);
        } else if (failCount > 0 && successCount > 0) {
            return String.format("部分导入成功！成功 %d 条，失败 %d 条，跳过 %d 条",
                    successCount, failCount, skipCount);
        } else if (failCount > 0) {
            return String.format("导入失败！共 %d 条数据全部失败", failCount);
        } else {
            return String.format("导入完成！成功 %d 条，跳过 %d 条（已存在）",
                    successCount, skipCount);
        }
    }
}
