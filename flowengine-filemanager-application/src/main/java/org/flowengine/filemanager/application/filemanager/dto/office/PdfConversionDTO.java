package org.flowengine.filemanager.application.filemanager.dto.office;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 20260405-PDF预览DTO
 * 用于方案三：PDF转换后端预览服务
 */
public class PdfConversionDTO {

    /**
     * PDF转换请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PdfConversionRequestDTO {
        /**
         * 源文件URL
         */
        private String sourceUrl;

        /**
         * 源文件ID
         */
        private Long sourceFileId;

        /**
         * 源文件名
         */
        private String sourceFileName;

        /**
         * 源文件扩展名
         */
        private String sourceFileExtension;

        /**
         * 用户ID
         */
        private Long userId;

        /**
         * 是否添加水印
         */
        @lombok.Builder.Default
        private Boolean watermark = false;

        /**
         * 水印文字
         */
        private String watermarkText;

        /**
         * 异步转换
         */
        @lombok.Builder.Default
        private Boolean async = false;
    }

    /**
     * PDF转换结果
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PdfConversionResultDTO {
        /**
         * 任务ID
         */
        private String taskId;

        /**
         * 状态: pending/processing/completed/failed
         */
        private String status;

        /**
         * PDF文件URL
         */
        private String pdfUrl;

        /**
         * 页数
         */
        private Integer pageCount;

        /**
         * 文件大小(字节)
         */
        private Long fileSize;

        /**
         * 错误信息
         */
        private String error;

        /**
         * 创建时间
         */
        private Long createTime;

        /**
         * 完成时间
         */
        private Long completeTime;

        /**
         * 过期时间
         */
        private Long expireTime;
    }

    /**
     * PDF预览信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PdfPreviewDTO {
        /**
         * 任务ID
         */
        private String taskId;

        /**
         * PDF文件URL
         */
        private String pdfUrl;

        /**
         * 总页数
         */
        private Integer totalPages;

        /**
         * 当前页码
         */
        private Integer currentPage;

        /**
         * 缩放比例
         */
        private Float scale;

        /**
         * 文件名
         */
        private String fileName;

        /**
         * 文件大小
         */
        private Long fileSize;
    }

    /**
     * PDF页面信息
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PdfPageDTO {
        /**
         * 页码
         */
        private Integer pageNumber;

        /**
         * 页面图片URL
         */
        private String imageUrl;

        /**
         * 页面宽度
         */
        private Integer width;

        /**
         * 页面高度
         */
        private Integer height;

        /**
         * 缩放比例
         */
        private Float scale;
    }

    /**
     * PDF缩略图请求
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PdfThumbnailRequestDTO {
        /**
         * 任务ID
         */
        private String taskId;

        /**
         * 页码
         */
        private Integer pageNumber;

        /**
         * 宽度
         */
        private Integer width;

        /**
         * 高度
         */
        private Integer height;
    }

    /**
     * PDF缩略图结果
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PdfThumbnailResultDTO {
        /**
         * 缩略图URL
         */
        private String thumbnailUrl;

        /**
         * 宽度
         */
        private Integer width;

        /**
         * 高度
         */
        private Integer height;
    }

    /**
     * PDF分页预览结果
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PdfPagesResultDTO {
        /**
         * 总页数
         */
        private Integer totalPages;

        /**
         * 页面列表
         */
        private List<PdfPageDTO> pages;

        /**
         * 每页加载状态
         */
        private List<Boolean> loaded;
    }

    /**
     * PDF转换统计
     */
    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class PdfConversionStatsDTO {
        /**
         * 今日转换数量
         */
        private Long todayCount;

        /**
         * 缓存PDF数量
         */
        private Long cachedCount;

        /**
         * 缓存总大小(字节)
         */
        private Long totalCacheSize;

        /**
         * 平均转换时间(毫秒)
         */
        private Long avgConversionTime;
    }
}