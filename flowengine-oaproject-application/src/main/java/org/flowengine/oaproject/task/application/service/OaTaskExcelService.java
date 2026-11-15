package org.flowengine.oaproject.task.application.service;

import org.flowengine.oaproject.task.application.dto.OaTaskQueryDTO;
import org.springframework.web.multipart.MultipartFile;

import java.io.OutputStream;
import java.util.Map;

/**
 * 任务 Excel 导入导出（P2-04）
 *
 * @author 陈伟华
 * @since JDK 25
 */
public interface OaTaskExcelService {

    /** 按筛选全量导出（字段权限裁剪，流式写出） */
    void export(OaTaskQueryDTO query, Long userId, OutputStream out);

    /** 下载导入模板 */
    void template(OutputStream out);

    /** 导入：逐行校验创建，返回成功数与错误明细 */
    Map<String, Object> importExcel(MultipartFile file, Long userId, String userName);
}