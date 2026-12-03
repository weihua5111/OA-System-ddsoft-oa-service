package org.flowengine.filemanager.domain.model.filemanager.aggregate;

import lombok.Data;

/**
 * 临时态文件引用（回收任务只需要 id 与两种路径，不暴露持久化 PO）。
 */
@Data
public class TempFileRef {

    private Long id;

    private String filePath;

    private String fileHref;
}
