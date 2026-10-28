package org.flowengine.crm.application.export;

import lombok.Data;
import lombok.experimental.Accessors;

import java.nio.file.Path;

/**
 * 待下载的导出文件。
 *
 * <p>20261026-chenweihua：接口层只负责把文件流写进响应，
 * 「文件在哪、叫什么」由应用层给 —— 路径拼装是业务规则，不该散在 Controller 里。
 */
@Data
@Accessors(chain = true)
public class CrmExportFile {

    /** 下载时展示的文件名 */
    private String fileName;

    /** 文件在存储根目录下的绝对路径 */
    private Path path;
}
