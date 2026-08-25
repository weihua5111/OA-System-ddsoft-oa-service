package org.flowengine.filemanager.application.filemanager.service.office;

import org.flowengine.filemanager.application.filemanager.dto.office.PdfConversionRequestDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfConversionResultDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfPageDTO;
import org.flowengine.filemanager.application.filemanager.dto.office.PdfPreviewDTO;
import org.springframework.core.io.Resource;

import java.util.List;

/**
 * 20260417-文件管理-PDF转换服务接口
 * 定义PDF转换、预览相关的服务方法
 */
public interface PdfConversionService {

    /**
     * 提交PDF转换任务
     */
    PdfConversionResultDTO submitConversionTask(PdfConversionRequestDTO request);

    /**
     * 获取PDF预览信息
     */
    PdfPreviewDTO getPdfPreviewInfo(String taskId);

    /**
     * 获取PDF资源文件
     */
    Resource getPdfResource(String taskId);

    /**
     * 获取PDF页数
     */
    Integer getPdfPageCount(String taskId);

    /**
     * 获取指定页图片
     */
    Resource getPageImage(String taskId, int pageNum);

    /**
     * 获取PDF缩略图
     */
    Resource getThumbnail(String taskId);

    /**
     * 转换为图片列表
     */
    List<PdfPageDTO> convertToImages(String fileUrl);

    /**
     * 获取PDF预览URL
     */
    String getPdfPreviewUrl(String taskId);
}