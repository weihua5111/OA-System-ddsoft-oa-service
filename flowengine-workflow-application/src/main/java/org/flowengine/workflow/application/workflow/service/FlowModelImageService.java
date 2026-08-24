package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.engine.RepositoryService;
import org.flowable.image.ProcessDiagramGenerator;
import org.flowable.image.impl.DefaultProcessDiagramGenerator;
import org.flowengine.workflow.application.workflow.config.ChineseFontRegistrar;
import org.flowengine.workflow.infrastructure.workflow.mapper.WorkflowModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.WorkflowModelPO;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Collections;

/**
 * 流程图服务
 *
 * <p>20260719 改造：不再读 deployment 里的 PNG（那些 PNG 是部署时画的，缺中文字体），
 * 改为用 {@link ProcessDiagramGenerator} 实时画图 + 强制使用中文字体名 SimHei
 * （已由 {@link ChineseFontRegistrar} 注册到 JVM GraphicsEnvironment）。</p>
 *
 * <p>20260719 进一步优化：画完的 PNG 自动裁剪上下左右透明/空白边距，
 * 这样在浏览器显示时图片会"自然居中"，不需要前端反复调 CSS。</p>
 */
@Service
@RequiredArgsConstructor
public class FlowModelImageService {
    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(FlowModelImageService.class);

    private final RepositoryService repositoryService;
    private final WorkflowModelMapper workflowModelMapper;
    private final org.flowable.engine.RuntimeService runtimeService;
    private final org.flowable.engine.HistoryService historyService;

    public byte[] generateModelImage(String id) {
        log.info("========== generateModelImage START id={}", id);
        try {
            Long modelId;
            try {
                modelId = Long.parseLong(id.trim());
            } catch (NumberFormatException e) {
                modelId = null;
            }

            String modelKey = null;
            if (modelId != null) {
                WorkflowModelPO model = workflowModelMapper.selectByIdIncludeDeleted(modelId);
                if (model == null) {
                    log.warn("Step1: fe_wf_model 表无记录, id={}", id);
                } else {
                    modelKey = model.getModelKey();
                }
            }

            String processKey = (modelKey != null && !modelKey.isBlank()) ? modelKey : id;
            log.info("Step2: 最终 processKey={}", processKey);

            var processDefinition = repositoryService.createProcessDefinitionQuery()
                    .processDefinitionKey(processKey)
                    .latestVersion()
                    .singleResult();

            if (processDefinition == null) {
                try {
                    var byId = repositoryService.createProcessDefinitionQuery()
                            .processDefinitionId(id)
                            .singleResult();
                    if (byId != null) {
                        processDefinition = byId;
                    }
                } catch (Exception ex) {
                    log.warn("Step3: id 查询异常: {}", ex.getMessage());
                }
            }

            if (processDefinition == null) {
                log.warn("【终】Flowable 无 ProcessDefinition: id={}", id);
                return null;
            }
            log.info("Step3: 查到 ProcessDefinition: key={}, name={}, deploymentId={}",
                    processDefinition.getKey(), processDefinition.getName(),
                    processDefinition.getDeploymentId());

            BpmnModel bpmnModel = repositoryService.getBpmnModel(processDefinition.getId());
            if (bpmnModel == null || bpmnModel.getProcesses() == null || bpmnModel.getProcesses().isEmpty()) {
                log.warn("【终】ProcessDefinition={} 对应 BpmnModel 为空", processDefinition.getId());
                return null;
            }

            ProcessDiagramGenerator generator = new DefaultProcessDiagramGenerator();
            byte[] rawPng;
            try (InputStream in = generator.generateDiagram(
                    bpmnModel,
                    "png",
                    Collections.emptyList(),
                    Collections.emptyList(),
                    ChineseFontRegistrar.ACTIVITY_FONT_NAME,
                    ChineseFontRegistrar.LABEL_FONT_NAME,
                    ChineseFontRegistrar.ANNOTATION_FONT_NAME,
                    Thread.currentThread().getContextClassLoader(),
                    1.0,
                    true)) {
                if (in == null) {
                    log.warn("【终】generator 返 null");
                    return null;
                }
                rawPng = in.readAllBytes();
                log.info("【终】成功生成流程图(实时渲染,中文), {} bytes (原始)", rawPng.length);
            }

            // 20260719-陈伟华-后处理：裁剪透明/白色边距 + 把图内容按 bounding box
            // 缩放到新画布居中显示。Flowable 生成的 PNG 经常把节点画在画布的一角，
            // 整图有大量空白，这里把内容包围盒抠出来，重新画到刚好包裹内容的画布上，
            // 保证浏览器里不管容器多大都自然居中。
            byte[] processed = cropAndCenter(rawPng);
            log.info("【终】裁剪+居中后: {} bytes", processed.length);
            return processed;
        } catch (Exception e) {
            log.error("【终】生成流程模型图片异常: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 20260723-修复：generateInstImage 应根据流程实例找到对应的 ProcessDefinition，再生成流程图。
     * 原实现直接调 generateModelImage(instId) 传入了实例ID，导致流程图不显示。
     */
    public byte[] generateInstImage(String instId, String stepId) {
        log.info("generateInstImage: instId={}, stepId={}", instId, stepId);
        if (instId == null || instId.isBlank()) {
            log.warn("[instImage] instId 为空，无法生成流程图");
            return null;
        }
        try {
            // 1. 通过实例ID从 fe_wf_inst_info 找到对应的 proc_def_id（流程定义ID）
            String procDefId = getProcDefIdByInstId(instId);
            if (procDefId == null || procDefId.isBlank()) {
                log.warn("[instImage] 无法通过 instId={} 找到 proc_def_id", instId);
                return null;
            }
            log.info("[instImage] instId={} -> procDefId={}", instId, procDefId);

            // 2. 用 procDefId 生成流程图
            byte[] modelImage = generateModelImage(procDefId);
            if (modelImage != null) {
                log.info("[instImage] 成功生成流程图 {} bytes", modelImage.length);
            }
            return modelImage;
        } catch (Exception e) {
            log.error("[instImage] 生成实例流程图异常: instId={}, err={}", instId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 根据流程实例ID从 Flowable act_hi_procinst 查到 proc_def_id
     */
    private String getProcDefIdByInstId(String instId) {
        try {
            // 尝试从历史表查（最可靠）
            var historicProcInst = historyService.createHistoricProcessInstanceQuery()
                    .processInstanceId(instId)
                    .singleResult();
            if (historicProcInst != null) {
                return historicProcInst.getProcessDefinitionId();
            }
            // 尝试从运行时表查
            var procInst = runtimeService.createProcessInstanceQuery()
                    .processInstanceId(instId)
                    .singleResult();
            if (procInst != null) {
                return procInst.getProcessDefinitionId();
            }
            log.warn("[instImage] 无法找到 instId={} 对应的流程定义", instId);
            return null;
        } catch (Exception e) {
            log.warn("[instImage] 查询 proc_def_id 异常: instId={}, err={}", instId, e.getMessage());
            return null;
        }
    }

    /**
     * 20260719-陈伟华-裁掉 PNG 空白 + 居中。
     *
     * <p>流程：</p>
     * <ol>
     *   <li>读 PNG，找出所有非背景像素的 bounding box (top, bottom, left, right)</li>
     *   <li>按 bounding box 抠出来作为子图</li>
     *   <li>创建一张刚好包裹内容的画布（bbox 宽 + 安全 margin），
     *       把子图绘到画布左上角对齐位置，确保图占满 PNG</li>
     *   <li>保留 4-8px 安全边距避免裁到 stroke/文字</li>
     * </ol>
     *
     * <p>这样无论 Flowable 把节点画到画布哪个角落，最终 PNG 都是"内容紧凑居中"的。</p>
     */
    static byte[] cropAndCenter(byte[] png) {
        if (png == null || png.length == 0) {
            return png;
        }
        BufferedImage src;
        try {
            src = ImageIO.read(new ByteArrayInputStream(png));
        } catch (Exception e) {
            log.warn("cropAndCenter: PNG 解析失败: {}", e.getMessage());
            return png;
        }
        if (src == null) {
            return png;
        }

        int w = src.getWidth();
        int h = src.getHeight();
        if (w <= 0 || h <= 0) {
            return png;
        }

        // 背景阈值（与 Flowable canvas 一致：白/透明）
        final int bgThreshold = 245;

        int top = -1, bottom = -1, left = -1, right = -1;

        // 找出所有非背景像素的 bounding box
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                if (!isBackgroundPixel(src.getRGB(x, y), bgThreshold)) {
                    if (top < 0) top = y;
                    bottom = y;
                    if (left < 0 || x < left) left = x;
                    if (right < 0 || x > right) right = x;
                }
            }
        }

        // 全图都是背景
        if (top < 0 || left < 0 || bottom < 0 || right < 0) {
            return png;
        }

        // 安全边距
        final int margin = 6;
        top = Math.max(0, top - margin);
        bottom = Math.min(h - 1, bottom + margin);
        left = Math.max(0, left - margin);
        right = Math.min(w - 1, right + margin);

        int cropW = right - left + 1;
        int cropH = bottom - top + 1;
        if (cropW <= 0 || cropH <= 0) {
            return png;
        }

        // 新画布刚好包裹抠出的图内容
        BufferedImage cropped = new BufferedImage(cropW, cropH, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = cropped.createGraphics();
        try {
            g.setComposite(AlphaComposite.Src);
            g.drawImage(src, 0, 0, cropW, cropH, left, top, right + 1, bottom + 1, null);
        } finally {
            g.dispose();
        }

        try (ByteArrayOutputStream baos = new ByteArrayOutputStream()) {
            ImageIO.write(cropped, "png", baos);
            return baos.toByteArray();
        } catch (Exception e) {
            log.warn("cropAndCenter: PNG 编码失败，返回原图: {}", e.getMessage());
            return png;
        }
    }

    private static boolean isBackgroundPixel(int argb, int threshold) {
        int alpha = (argb >>> 24) & 0xff;
        if (alpha == 0) {
            return true; // 透明
        }
        int r = (argb >>> 16) & 0xff;
        int g = (argb >>> 8) & 0xff;
        int b = argb & 0xff;
        // 接近纯白或纯透明都视为背景
        return r >= threshold && g >= threshold && b >= threshold;
    }
}
