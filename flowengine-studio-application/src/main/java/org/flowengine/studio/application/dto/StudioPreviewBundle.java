package org.flowengine.studio.application.dto;

import org.flowengine.studio.domain.model.entity.StudioCanvas;
import org.flowengine.studio.domain.model.entity.StudioFolder;
import org.flowengine.studio.domain.model.entity.StudioPage;
import org.flowengine.studio.domain.model.entity.StudioProject;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 预览一次拉齐包（P2-T29-02）：项目 + 全页 content + 画布 + 文件夹。
 * 替代冷路径 N+1 getPage，便于边缘/浏览器按 revision ETag 缓存。
 * 20260923-chenweihua
 */
@Data
public class StudioPreviewBundle {

    private StudioProject project;
    private List<StudioPage> pages = new ArrayList<>();
    private List<StudioCanvas> canvases = new ArrayList<>();
    private List<StudioFolder> folders = new ArrayList<>();
}
