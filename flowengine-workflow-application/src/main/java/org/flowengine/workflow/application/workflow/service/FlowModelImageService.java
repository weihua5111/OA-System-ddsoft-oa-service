package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowable.bpmn.model.BpmnModel;
import org.flowable.engine.RepositoryService;
import org.flowable.engine.history.HistoricActivityInstance;
import org.flowable.engine.history.HistoricProcessInstance;
import org.flowable.image.ProcessDiagramGenerator;
import org.flowable.image.impl.DefaultProcessDiagramGenerator;
import org.flowengine.workflow.application.workflow.config.ChineseFontRegistrar;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.springframework.stereotype.Service;

import javax.imageio.ImageIO;
import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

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
    private final WorkflowModelRepository workflowModelRepository;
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
                WorkflowModel model = workflowModelRepository.findByIdIncludeDeleted(modelId).orElse(null);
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

            // 20261110-chenweihua：模型图不做任何高亮（纯静态），统一走 renderDiagram
            byte[] processed = renderDiagram(bpmnModel, Collections.emptyList(), Collections.emptyList());
            if (processed == null) {
                log.warn("【终】流程图渲染失败: id={}", id);
                return null;
            }
            log.info("【终】裁剪+居中后: {} bytes", processed.length);
            return processed;
        } catch (Exception e) {
            log.error("【终】生成流程模型图片异常: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 统一渲染入口（模型图 / 业务图共用）。
     *
     * <p>用中文字体实时画图（{@link ChineseFontRegistrar} 已注册 SimHei），
     * 画完再 {@link #cropAndCenter(byte[])} 裁掉空白边距。任何异常返回 null，由调用方决定降级。</p>
     *
     * @param highlightedActivities 红框高亮的活动节点 ID
     * @param highlightedFlows      红箭头高亮的连线（sequenceFlow）ID
     */
    private byte[] renderDiagram(BpmnModel bpmnModel,
                                 List<String> highlightedActivities,
                                 List<String> highlightedFlows) {
        try {
            ProcessDiagramGenerator generator = new DefaultProcessDiagramGenerator();
            byte[] rawPng;
            try (InputStream in = generator.generateDiagram(
                    bpmnModel,
                    "png",
                    highlightedActivities,
                    highlightedFlows,
                    ChineseFontRegistrar.ACTIVITY_FONT_NAME,
                    ChineseFontRegistrar.LABEL_FONT_NAME,
                    ChineseFontRegistrar.ANNOTATION_FONT_NAME,
                    Thread.currentThread().getContextClassLoader(),
                    1.0,
                    true)) {
                if (in == null) {
                    log.warn("[renderDiagram] generator 返回 null");
                    return null;
                }
                rawPng = in.readAllBytes();
            }
            // 后处理：裁剪透明/白色边距，把内容包围盒重新画到刚好包裹内容的画布上居中显示
            return cropAndCenter(rawPng);
        } catch (Exception e) {
            log.error("[renderDiagram] 渲染流程图异常: {}", e.getMessage(), e);
            return null;
        }
    }

    /**
     * 生成「运行时业务图」（前端「业务图」按钮）。
     *
     * <p>20261110-chenweihua 修复两个根因：</p>
     * <ol>
     *   <li>原实现把业务 instId 直接当成 Flowable 的 proc_inst_id_ 去查。两者根本不是同一个值：
     *       业务 id 是 32 位十六进制（fe_wf_inst_info.inst_id），Flowable 主键是自增数字；
     *       业务 id 真正落在 act_hi_procinst.business_key_ 上，所以必须优先按 businessKey 查，
     *       否则永远查不到 → 返回 null → 前端只剩图例、没有图。</li>
     *   <li>原实现转调 generateModelImage 只画静态图，前端图例承诺的红色箭头/红色框永远不会出现。</li>
     * </ol>
     *
     * <p>高亮语义严格对齐前端图例（ProcessImage.vue）：</p>
     * <ul>
     *   <li>红色箭头 = 业务已流转：act_hi_actinst 中 act_type_='sequenceFlow' 的记录
     *       （需 history level=FULL；拿不到就只是不画红箭头，图本身仍正常）。</li>
     *   <li>红色框 = 当前步骤：运行时 getActiveActivityIds；实例已结束则回退到调用方正在查看的 stepId。</li>
     *   <li>灰色跳转箭头：Flowable 原生画不出（自由流跳转不是 BPMN 连线），图例保留、后端不伪造。</li>
     * </ul>
     */
    public byte[] generateInstImage(String instId, String stepId) {
        log.info("generateInstImage: instId={}, stepId={}", instId, stepId);
        if (instId == null || instId.isBlank()) {
            log.warn("[instImage] instId 为空，无法生成流程图");
            return null;
        }
        try {
            // 1. 业务实例ID → Flowable 历史流程实例（含运行中与已结束）
            HistoricProcessInstance hi = findHistoricInstance(instId.trim());
            if (hi == null) {
                log.warn("[instImage] instId={} 在 Flowable 中找不到流程实例", instId);
                return null;
            }
            final String procInstId = hi.getId();
            final String procDefId = hi.getProcessDefinitionId();
            log.info("[instImage] instId={} -> procInstId={}, procDefId={}", instId, procInstId, procDefId);

            // 2. 取部署时的 BPMN 模型（自带图形坐标，是画图的唯一依据）
            BpmnModel bpmnModel = repositoryService.getBpmnModel(procDefId);
            if (bpmnModel == null || bpmnModel.getProcesses() == null || bpmnModel.getProcesses().isEmpty()) {
                log.warn("[instImage] procDefId={} 对应 BpmnModel 为空", procDefId);
                return null;
            }

            // 3. 已流转连线：历史活动表中的 sequenceFlow 记录，天然按真实轨迹去重
            Set<String> highlightedFlows = new LinkedHashSet<>();
            for (HistoricActivityInstance ai : historyService.createHistoricActivityInstanceQuery()
                    .processInstanceId(procInstId)
                    .list()) {
                if ("sequenceFlow".equals(ai.getActivityType()) && ai.getActivityId() != null) {
                    highlightedFlows.add(ai.getActivityId());
                }
            }

            // 4. 当前步骤：仅运行中才有活动节点；已结束时用调用方正在查看的 stepId 兜底
            List<String> highlightedActivities = new ArrayList<>();
            if (hi.getEndTime() == null) {
                List<String> activeIds = runtimeService.getActiveActivityIds(procInstId);
                if (activeIds != null && !activeIds.isEmpty()) {
                    highlightedActivities.addAll(activeIds);
                }
            }
            if (highlightedActivities.isEmpty() && stepId != null && !stepId.isBlank()) {
                highlightedActivities.add(stepId.trim());
            }

            // 5. 渲染（与模型图同一套中文字体 + 裁剪居中）
            byte[] png = renderDiagram(bpmnModel, highlightedActivities, new ArrayList<>(highlightedFlows));
            if (png != null) {
                log.info("[instImage] 成功生成业务图 {} bytes（红框节点={}, 红箭头连线={}）",
                        png.length, highlightedActivities, highlightedFlows);
            }
            return png;
        } catch (Exception e) {
            log.error("[instImage] 生成实例流程图异常: instId={}, err={}", instId, e.getMessage(), e);
            return null;
        }
    }

    /**
     * 按业务实例ID查 Flowable 历史流程实例。
     *
     * <p>业务 id 记录在 act_hi_procinst.business_key_；同一业务 id 可能被重复发起，
     * 取启动时间最新的一条。同时兼容调用方直接传 Flowable 数字实例 ID（历史主键唯一）。</p>
     */
    private HistoricProcessInstance findHistoricInstance(String instId) {
        List<HistoricProcessInstance> byBusinessKey = historyService.createHistoricProcessInstanceQuery()
                .processInstanceBusinessKey(instId)
                .orderByProcessInstanceStartTime().desc()
                .list();
        if (byBusinessKey != null && !byBusinessKey.isEmpty()) {
            return byBusinessKey.get(0);
        }
        return historyService.createHistoricProcessInstanceQuery()
                .processInstanceId(instId)
                .singleResult();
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
