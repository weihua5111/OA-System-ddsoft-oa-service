package org.flowengine.application.im.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * 群文件条目 DTO。
 *
 * <p>20261109-chenweihua：群文件夹里由群聊消息归档产生的文件，供群信息面板展示。
 * 只暴露展示所需字段，不返回 filePath 等服务器路径。
 *
 * @author 陈伟华
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GroupFileDTO {
    /** 文件管理模块的文件 ID */
    private Long id;
    /** 文件名 */
    private String fileName;
    /** 文件大小（字节） */
    private Long fileSize;
    /** 文件类型（image/video/pdf/word/excel/...） */
    private String fileType;
    /** 文件后缀 */
    private String fileSuffix;
    /** 静态访问地址，如 /im/2026-11/xxx.png */
    private String fileHref;
    /** 上传人用户ID */
    private String createBy;
    /** 上传时间 */
    private LocalDateTime createTime;
}
