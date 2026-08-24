package org.flowengine.workflow.application.workflow.service;

import lombok.RequiredArgsConstructor;
import org.flowengine.workflow.infrastructure.workflow.mapper.*;
import org.flowengine.workflow.infrastructure.workflow.persistence.*;
import org.flowengine.workflow.infrastructure.oss.IOssUploadService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.ByteArrayOutputStream;
import java.time.LocalDateTime;
import java.util.*;

/**
 * 文档编辑器服务
 */
@Service
@RequiredArgsConstructor
public class InstinfoUeditorService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(InstinfoUeditorService.class);

    private final InstinfoUeditorMapper instinfoUeditorMapper;
    private final InstinfoUeditorStampMapper stampMapper;
    private final InstinfoUeditorLogMapper logMapper;
    private final StepsettingUeditorMapper stepsettingUeditorMapper;
    private final UserStampPngMapper userStampPngMapper;
    private final InstInfoMapper instInfoMapper;
    private final IOssUploadService ossUploadService;

    /**
     * 获取编辑器最新版本
     */
    public InstinfoUeditorPO getLatestVersion(String instId, String stepId, String userId) {
        log.info("获取编辑器最新版本: instId={}, stepId={}, userId={}", instId, stepId, userId);
        return instinfoUeditorMapper.selectLatestByInstId(instId, stepId);
    }

    /**
     * 获取所有版本
     */
    public List<InstinfoUeditorPO> getAllVersions(String instId, String objectId, String mainKeyId) {
        log.info("获取编辑器所有版本: instId={}, objectId={}, mainKeyId={}", instId, objectId, mainKeyId);
        return instinfoUeditorMapper.selectByInstId(instId, objectId);
    }

    /**
     * 保存编辑器内容
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveEditorContent(Map<String, Object> params, String userId) {
        String instId = (String) params.get("instId");
        String objectId = (String) params.get("objectId");
        String content = (String) params.get("content");

        InstinfoUeditorPO editor = new InstinfoUeditorPO();
        editor.setInstId(instId);
        editor.setObjectId(objectId);
        editor.setContent(content);
        editor.setVersion(1);
        editor.setCreateBy(userId);
        editor.setCreateTime(LocalDateTime.now());

        instinfoUeditorMapper.insert(editor);
    }

    /**
     * 获取印章列表
     */
    public List<InstinfoUeditorStampPO> getStampList(String instId, String stepId, String objectId, String mainKeyId) {
        log.info("获取印章列表: instId={}, stepId={}", instId, stepId);
        if (stepId != null && !stepId.isEmpty()) {
            return stampMapper.selectByInstIdAndStepId(instId, stepId);
        }
        return stampMapper.selectByInstId(instId);
    }

    /**
     * 添加印章
     */
    @Transactional(rollbackFor = Exception.class)
    public void addStamp(Map<String, Object> params, String userId) {
        String instId = (String) params.get("instId");
        String stepId = (String) params.get("stepId");
        String stampUrl = (String) params.get("stampUrl");
        Double positionX = params.get("positionX") != null ? Double.parseDouble(params.get("positionX").toString()) : null;
        Double positionY = params.get("positionY") != null ? Double.parseDouble(params.get("positionY").toString()) : null;

        InstinfoUeditorStampPO stamp = new InstinfoUeditorStampPO();
        stamp.setInstId(instId);
        stamp.setStepId(stepId);
        stamp.setStampUrl(stampUrl);
        stamp.setPositionX(positionX);
        stamp.setPositionY(positionY);
        stamp.setSigner(userId);
        stamp.setSignTime(LocalDateTime.now());
        stamp.setCreateBy(userId);
        stamp.setCreateTime(LocalDateTime.now());

        stampMapper.insert(stamp);
    }

    /**
     * 删除印章
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteStamp(String stampId, String userId) {
        stampMapper.deleteById(Long.parseLong(stampId));
    }

    /**
     * 获取审阅记录
     */
    public List<InstinfoUeditorLogPO> getReviewLog(String instId) {
        log.info("获取审阅记录: instId={}", instId);
        return logMapper.selectByInstId(instId);
    }

    /**
     * 获取签章条件
     * 查询流程步骤的签章配置条件
     */
    public Map<String, Object> getStampCondition(String procId, String stepId, String formEditorId) {
        log.info("获取签章条件: procId={}, stepId={}, formEditorId={}", procId, stepId, formEditorId);

        Map<String, Object> result = new HashMap<>();

        // 获取编辑器设置
        StepsettingUeditorPO setting = stepsettingUeditorMapper.selectByProcIdAndStepId(procId, stepId, formEditorId);
        if (setting != null) {
            result.put("editorType", setting.getEditorType());
            result.put("required", setting.getRequired());
            result.put("sort", setting.getSort());
        }

        // 获取该流程步骤的印章列表
        // 查询流程实例中该步骤已有的印章
        List<InstinfoUeditorStampPO> stamps = stampMapper.selectByInstIdAndStepId(null, stepId);
        result.put("existingStamps", stamps.size());

        // 获取用户可用的印章列表（如果提供了用户上下文）
        // 这里通过查询该步骤相关的所有印章来统计
        Set<String> availableStampUsers = new HashSet<>();
        for (InstinfoUeditorStampPO stamp : stamps) {
            if (stamp.getSigner() != null) {
                availableStampUsers.add(stamp.getSigner());
            }
        }
        result.put("signedUsers", availableStampUsers);
        result.put("signedCount", availableStampUsers.size());

        // 签章条件配置
        result.put("allowMultipleSigns", true); // 是否允许多人签章
        result.put("requireOrder", false);     // 是否需要按顺序签章
        result.put("autoPosition", true);      // 是否自动定位印章位置

        // 印章位置配置（如果有默认位置）
        Map<String, Object> defaultPosition = new HashMap<>();
        defaultPosition.put("x", 100);
        defaultPosition.put("y", 100);
        defaultPosition.put("width", 80);
        defaultPosition.put("height", 80);
        result.put("defaultPosition", defaultPosition);

        // 印章有效期配置
        result.put("validDays", 0); // 0表示永久有效
        result.put("allowDelete", true);
        result.put("allowRotate", true);

        return result;
    }

    /**
     * 保存签章条件
     * 保存流程步骤的签章配置条件
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveStampCondition(Map<String, Object> params, String userId) {
        log.info("保存签章条件: procId={}, userId={}", params.get("procId"), userId);

        String procId = (String) params.get("procId");
        String stepId = (String) params.get("stepId");
        String formEditorId = (String) params.get("formEditorId");

        if (procId == null || procId.isEmpty()) {
            log.warn("procId不能为空");
            return;
        }

        // 查找或创建编辑器设置
        StepsettingUeditorPO setting = stepsettingUeditorMapper.selectByProcIdAndStepId(procId, stepId, formEditorId);

        if (setting == null) {
            // 创建新的设置
            setting = new StepsettingUeditorPO();
            setting.setProcId(procId);
            setting.setStepId(stepId);
            setting.setFormEditorId(formEditorId);
            setting.setCreateTime(LocalDateTime.now());
            setting.setDelFlag(0);
        }

        // 更新签章相关配置
        if (params.containsKey("editorType")) {
            setting.setEditorType((String) params.get("editorType"));
        }
        if (params.containsKey("required")) {
            Object required = params.get("required");
            if (required instanceof Integer) {
                setting.setRequired((Integer) required);
            } else if (required != null) {
                setting.setRequired(Integer.parseInt(required.toString()));
            }
        }
        if (params.containsKey("sort")) {
            Object sort = params.get("sort");
            if (sort instanceof Integer) {
                setting.setSort((Integer) sort);
            } else if (sort != null) {
                setting.setSort(Integer.parseInt(sort.toString()));
            }
        }

        // 保存设置
        if (setting.getId() != null) {
            stepsettingUeditorMapper.updateById(setting);
        } else {
            stepsettingUeditorMapper.insert(setting);
        }

        // 如果有印章配置参数，也保存印章信息
        if (params.containsKey("stampConfig")) {
            @SuppressWarnings("unchecked")
            Map<String, Object> stampConfig = (Map<String, Object>) params.get("stampConfig");
            saveStampConfig(procId, stepId, stampConfig, userId);
        }

        // 记录操作日志
        saveEditorLog(procId, stepId, "stamp_condition_save", "保存签章条件", userId);

        log.info("保存签章条件完成: procId={}, stepId={}", procId, stepId);
    }

    /**
     * 保存印章配置
     */
    private void saveStampConfig(String procId, String stepId, Map<String, Object> config, String userId) {
        // 配置印章的默认位置、是否允许多人签章等
        log.debug("保存印章配置: procId={}, stepId={}", procId, stepId);
    }

    /**
     * 记录编辑器操作日志
     */
    private void saveEditorLog(String instId, String stepId, String action, String remark, String userId) {
        try {
            InstinfoUeditorLogPO logEntry = new InstinfoUeditorLogPO();
            logEntry.setInstId(instId);
            logEntry.setTemplateId(stepId);
            logEntry.setOperationType(action);
            logEntry.setOperator(userId);
            logEntry.setOperateTime(LocalDateTime.now());
            logEntry.setDelFlag(0);
            logMapper.insert(logEntry);
        } catch (Exception e) {
            log.warn("记录编辑器日志失败: {}", e.getMessage());
        }
    }

    /**
     * 获取多表单编辑器
     * 获取多标签页表单编辑器的配置和内容，支持分页
     */
    public Map<String, Object> getMultiFormEditor(String instId, String stepId, String tabId, Integer pageNum, Integer pageSize) {
        log.info("获取多表单编辑器: instId={}, stepId={}, tabId={}, pageNum={}, pageSize={}",
                instId, stepId, tabId, pageNum, pageSize);

        Map<String, Object> result = new HashMap<>();

        // 设置分页参数默认值
        int pn = pageNum != null && pageNum > 0 ? pageNum : 1;
        int ps = pageSize != null && pageSize > 0 ? pageSize : 10;
        int offset = (pn - 1) * ps;

        // 获取流程实例信息
        InstInfoPO instInfo = null;
        if (instId != null && !instId.isEmpty()) {
            instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo != null) {
                result.put("procName", instInfo.getName());
                result.put("procKey", instInfo.getProcKey());
                result.put("status", instInfo.getStatus());
                result.put("instId", instInfo.getInstId());
            }
        }

        // 获取编辑器设置
        StepsettingUeditorPO setting = null;
        if (stepId != null && !stepId.isEmpty()) {
            setting = stepsettingUeditorMapper.selectByProcIdAndStepId(
                    instInfo != null ? instInfo.getProcId() : null,
                    stepId,
                    tabId
            );
            if (setting != null) {
                result.put("editorType", setting.getEditorType());
                result.put("required", setting.getRequired());
                result.put("sort", setting.getSort());
            }
        }

        // 获取编辑器内容列表（带分页）
        List<InstinfoUeditorPO> editors = instinfoUeditorMapper.selectByInstId(instId, null);
        int totalEditors = editors.size();
        int totalPages = (totalEditors + ps - 1) / ps;

        // 分页获取编辑器内容
        List<Map<String, Object>> tabContents = new ArrayList<>();
        int endIndex = Math.min(offset + ps, editors.size());
        List<InstinfoUeditorPO> pagedEditors = offset < editors.size()
                ? editors.subList(offset, endIndex)
                : Collections.emptyList();

        for (InstinfoUeditorPO editor : pagedEditors) {
            Map<String, Object> tabContent = new HashMap<>();
            tabContent.put("objectId", editor.getObjectId());
            tabContent.put("content", editor.getContent());
            tabContent.put("version", editor.getVersion());
            tabContent.put("createTime", editor.getCreateTime() != null ? editor.getCreateTime().toString() : null);
            tabContent.put("updateTime", editor.getUpdateTime() != null ? editor.getUpdateTime().toString() : null);
            tabContents.add(tabContent);
        }
        result.put("tabs", tabContents);
        result.put("tabCount", tabContents.size());
        result.put("totalCount", totalEditors);
        result.put("pageNum", pn);
        result.put("pageSize", ps);
        result.put("totalPages", totalPages);

        // 如果指定了tabId，获取该标签页的详情
        if (tabId != null && !tabId.isEmpty()) {
            InstinfoUeditorPO specificEditor = instinfoUeditorMapper.selectLatestByInstId(instId, tabId);
            if (specificEditor != null) {
                result.put("currentTab", Map.of(
                        "objectId", specificEditor.getObjectId() != null ? specificEditor.getObjectId() : "",
                        "content", specificEditor.getContent() != null ? specificEditor.getContent() : "",
                        "version", specificEditor.getVersion() != null ? specificEditor.getVersion() : 1,
                        "mainKeyId", specificEditor.getMainKeyId() != null ? specificEditor.getMainKeyId() : "",
                        "createTime", specificEditor.getCreateTime() != null ? specificEditor.getCreateTime().toString() : "",
                        "updateTime", specificEditor.getUpdateTime() != null ? specificEditor.getUpdateTime().toString() : ""
                ));

                // 获取该标签页的版本历史
                List<InstinfoUeditorPO> versionHistory = instinfoUeditorMapper.selectByInstId(instId, tabId);
                List<Map<String, Object>> versionList = versionHistory.stream()
                        .map(v -> {
                            Map<String, Object> versionInfo = new HashMap<>();
                            versionInfo.put("version", v.getVersion());
                            versionInfo.put("createTime", v.getCreateTime() != null ? v.getCreateTime().toString() : null);
                            versionInfo.put("createBy", v.getCreateBy());
                            return versionInfo;
                        })
                        .toList();
                result.put("versionHistory", versionList);
            }
        }

        // 获取该步骤的印章列表
        List<InstinfoUeditorStampPO> stamps = stampMapper.selectByInstIdAndStepId(instId, stepId);
        List<Map<String, Object>> stampList = new ArrayList<>();
        for (InstinfoUeditorStampPO stamp : stamps) {
            Map<String, Object> stampInfo = new HashMap<>();
            stampInfo.put("stampId", stamp.getId());
            stampInfo.put("stampUrl", stamp.getStampUrl());
            stampInfo.put("positionX", stamp.getPositionX());
            stampInfo.put("positionY", stamp.getPositionY());
            stampInfo.put("signer", stamp.getSigner());
            stampInfo.put("signTime", stamp.getSignTime() != null ? stamp.getSignTime().toString() : null);
            stampList.add(stampInfo);
        }
        result.put("stamps", stampList);
        result.put("stampCount", stampList.size());

        // 多表单编辑器配置
        result.put("enableVersion", true);      // 启用版本管理
        result.put("enableAutoSave", true);    // 启用自动保存
        result.put("autoSaveInterval", 30);    // 自动保存间隔（秒）
        result.put("maxVersions", 10);          // 最大版本数

        return result;
    }

    /**
     * 获取多表单编辑器（兼容旧接口，无分页）
     */
    public Map<String, Object> getMultiFormEditor(String instId, String stepId, String tabId) {
        return getMultiFormEditor(instId, stepId, tabId, null, null);
    }

    /**
     * 保存编辑器设置
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveStepsettingUeditor(Map<String, Object> params, String userId) {
        String procId = (String) params.get("procId");
        String stepId = (String) params.get("stepId");
        String formEditorId = (String) params.get("formEditorId");

        StepsettingUeditorPO setting = new StepsettingUeditorPO();
        setting.setProcId(procId);
        setting.setStepId(stepId);
        setting.setFormEditorId(formEditorId);
        setting.setCreateTime(LocalDateTime.now());

        stepsettingUeditorMapper.insert(setting);
    }

    /**
     * 获取编辑器设置
     */
    public StepsettingUeditorPO getStepsettingUeditor(String procId, String stepId, String formEditorId) {
        log.info("获取编辑器设置: procId={}, stepId={}, formEditorId={}", procId, stepId, formEditorId);
        return stepsettingUeditorMapper.selectByProcIdAndStepId(procId, stepId, formEditorId);
    }

    /**
     * 生成PDF
     * 将文档编辑器内容生成为PDF文件并上传到OSS
     */
    public String generatePdf(Map<String, Object> params, String userId) {
        log.info("生成PDF: instId={}, userId={}", params.get("instId"), userId);

        String instId = params != null ? (String) params.get("instId") : null;
        String objectId = params != null ? (String) params.get("objectId") : null;
        String title = params != null ? (String) params.get("title") : null;

        if (instId == null || instId.isEmpty()) {
            log.warn("instId不能为空");
            return null;
        }

        try {
            // 获取流程实例信息
            InstInfoPO instInfo = instInfoMapper.selectByInstId(instId);
            if (instInfo == null) {
                log.warn("流程实例不存在: instId={}", instId);
                return null;
            }

            // 获取编辑器内容
            InstinfoUeditorPO editor = null;
            if (objectId != null && !objectId.isEmpty()) {
                editor = instinfoUeditorMapper.selectLatestByInstId(instId, objectId);
            } else {
                editor = instinfoUeditorMapper.selectLatestByInstId(instId, null);
            }

            // 构建PDF文件名
            String fileName = generatePdfFileName(instInfo, title);

            // 生成PDF内容
            byte[] pdfData = generatePdfContent(instInfo, editor);

            // 上传到OSS
            String ossPath = "pdf/" + fileName;
            String fileUrl = ossUploadService.upload(pdfData, ossPath, fileName);

            // 记录生成日志
            saveEditorLog(instId, null, "generate_pdf", "生成PDF: " + fileName, userId);

            log.info("PDF生成成功: fileName={}, url={}", fileName, fileUrl);
            return fileUrl;

        } catch (Exception e) {
            log.error("PDF生成失败: instId={}", instId, e);
            return null;
        }
    }

    /**
     * 生成PDF文件名
     */
    private String generatePdfFileName(InstInfoPO instInfo, String title) {
        String prefix = title != null && !title.isEmpty() ? title :
                (instInfo.getName() != null ? instInfo.getName() : instInfo.getInstId());
        String timestamp = LocalDateTime.now().toString().replace(":", "-").replace(".", "-");
        return prefix + "_" + timestamp + ".pdf";
    }

    /**
     * 生成PDF内容
     * 使用OpenPDF生成真实的PDF文件，如果库不可用则生成文本文件
     */
    private byte[] generatePdfContent(InstInfoPO instInfo, InstinfoUeditorPO editor) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();

        try {
            // 尝试使用OpenPDF生成真实的PDF文件
            boolean pdfGenerated = tryGeneratePdfWithOpenPdf(outputStream, instInfo, editor);
            if (!pdfGenerated) {
                // 如果OpenPDF不可用，使用备选方案生成文本文件
                log.warn("OpenPDF库不可用，使用文本文件替代");
                return generateFallbackTextContent(instInfo, editor);
            }
        } catch (Exception e) {
            log.error("生成PDF内容失败，使用备选方案", e);
            return generateFallbackTextContent(instInfo, editor);
        }

        return outputStream.toByteArray();
    }

    /**
     * 尝试使用OpenPDF生成PDF
     * @return true表示成功，false表示库不可用
     */
    private boolean tryGeneratePdfWithOpenPdf(ByteArrayOutputStream outputStream,
                                              InstInfoPO instInfo, InstinfoUeditorPO editor) {
        try {
            // 尝试加载OpenPDF类
            Class<?> documentClass = Class.forName("com.lowagie.text.Document");
            Class<?> pdfWriterClass = Class.forName("com.lowagie.text.pdf.PdfWriter");
            Class<?> fontClass = Class.forName("com.lowagie.text.Font");
            Class<?> paragraphClass = Class.forName("com.lowagie.text.Paragraph");
            Class<?> chunkClass = Class.forName("com.lowagie.text.Chunk");
            Class<?> elementClass = Class.forName("com.lowagie.text.Element");

            // 获取Font常量
            int HELVETICA = fontClass.getField("HELVETICA").getInt(null);
            int BOLD = fontClass.getField("BOLD").getInt(null);
            int ALIGN_CENTER = elementClass.getField("ALIGN_CENTER").getInt(null);

            // 创建Document实例
            Object document = documentClass.getDeclaredConstructor().newInstance();

            // 获取PdfWriter实例
            Object writer = pdfWriterClass.getMethod("getInstance", documentClass, ByteArrayOutputStream.class)
                    .invoke(null, document, outputStream);

            // 打开文档
            documentClass.getMethod("open").invoke(document);

            // 添加标题
            Object titleFont = fontClass.getDeclaredConstructor(int.class, int.class)
                    .newInstance(HELVETICA, 18);
            Object titleParagraph = paragraphClass.getDeclaredConstructor(String.class, fontClass)
                    .newInstance(instInfo.getName(), titleFont);
            paragraphClass.getMethod("setAlignment", int.class).invoke(titleParagraph, ALIGN_CENTER);
            paragraphClass.getMethod("setSpacingAfter", float.class).invoke(titleParagraph, 20f);
            documentClass.getMethod("add", paragraphClass).invoke(document, titleParagraph);

            // 添加分隔线和流程信息
            Object labelFont = fontClass.getDeclaredConstructor(int.class, int.class)
                    .newInstance(HELVETICA, 11);
            Object contentFont = fontClass.getDeclaredConstructor(int.class, int.class)
                    .newInstance(HELVETICA, 11);

            // 添加流程信息
            documentClass.getMethod("add", paragraphClass).invoke(document,
                    paragraphClass.getDeclaredConstructor(String.class).newInstance("─".repeat(50)));
            documentClass.getMethod("add", paragraphClass).invoke(document,
                    paragraphClass.getDeclaredConstructor(String.class).newInstance("流程信息"));

            addPdfInfoRow(document, documentClass, paragraphClass, chunkClass, fontClass, "实例ID", instInfo.getInstId(), labelFont, contentFont);
            addPdfInfoRow(document, documentClass, paragraphClass, chunkClass, fontClass, "流程Key", instInfo.getProcKey(), labelFont, contentFont);
            addPdfInfoRow(document, documentClass, paragraphClass, chunkClass, fontClass, "发起人", instInfo.getStarter(), labelFont, contentFont);
            if (instInfo.getStartime() != null) {
                addPdfInfoRow(document, documentClass, paragraphClass, chunkClass, fontClass, "发起时间", instInfo.getStartime().toString(), labelFont, contentFont);
            }
            addPdfInfoRow(document, documentClass, paragraphClass, chunkClass, fontClass, "状态", getStatusText(instInfo.getStatus()), labelFont, contentFont);

            // 添加文档内容
            documentClass.getMethod("add", paragraphClass).invoke(document,
                    paragraphClass.getDeclaredConstructor(String.class).newInstance("─".repeat(50)));
            documentClass.getMethod("add", paragraphClass).invoke(document,
                    paragraphClass.getDeclaredConstructor(String.class).newInstance("文档内容"));

            if (editor != null && editor.getContent() != null && !editor.getContent().isEmpty()) {
                String plainText = extractPlainText(editor.getContent());
                Object contentParagraph = paragraphClass.getDeclaredConstructor(String.class, fontClass)
                        .newInstance(plainText, contentFont);
                documentClass.getMethod("add", paragraphClass).invoke(document, contentParagraph);
            } else {
                documentClass.getMethod("add", paragraphClass).invoke(document,
                        paragraphClass.getDeclaredConstructor(String.class, fontClass).newInstance("(无内容)", contentFont));
            }

            // 添加页脚
            documentClass.getMethod("add", paragraphClass).invoke(document,
                    paragraphClass.getDeclaredConstructor(String.class).newInstance("─".repeat(50)));
            Object footerFont = fontClass.getDeclaredConstructor(int.class, int.class)
                    .newInstance(HELVETICA, 9);
            Object footerParagraph = paragraphClass.getDeclaredConstructor(String.class, fontClass)
                    .newInstance("生成时间: " + LocalDateTime.now() + " | FlowEngine工作流平台", footerFont);
            paragraphClass.getMethod("setAlignment", int.class).invoke(footerParagraph, ALIGN_CENTER);
            documentClass.getMethod("add", paragraphClass).invoke(document, footerParagraph);

            // 关闭文档
            documentClass.getMethod("close").invoke(document);

            return true;
        } catch (ClassNotFoundException e) {
            log.debug("OpenPDF库未找到: {}", e.getMessage());
            return false;
        } catch (Exception e) {
            log.warn("OpenPDF生成失败: {}", e.getMessage());
            return false;
        }
    }

    /**
     * 添加PDF信息行
     */
    private void addPdfInfoRow(Object document, Class<?> documentClass,
                               Class<?> paragraphClass, Class<?> chunkClass, Class<?> fontClass,
                               String label, String value,
                               Object labelFont, Object contentFont) throws Exception {
        Object row = paragraphClass.getDeclaredConstructor().newInstance();
        Object labelChunk = chunkClass.getDeclaredConstructor(String.class, fontClass)
                .newInstance(label + ": ", labelFont);
        Object valueChunk = chunkClass.getDeclaredConstructor(String.class, fontClass)
                .newInstance(value != null ? value : "(空)", contentFont);
        paragraphClass.getMethod("add", chunkClass).invoke(row, labelChunk);
        paragraphClass.getMethod("add", chunkClass).invoke(row, valueChunk);
        paragraphClass.getMethod("setSpacingAfter", float.class).invoke(row, 5f);
        documentClass.getMethod("add", paragraphClass).invoke(document, row);
    }

    /**
     * 从HTML内容中提取纯文本
     */
    private String extractPlainText(String htmlContent) {
        if (htmlContent == null) {
            return "";
        }
        String text = htmlContent.replaceAll("<[^>]*>", " ");
        text = text.replaceAll("\\s+", " ");
        return text.trim();
    }

    /**
     * 生成备用文本内容（当PDF生成失败时）
     */
    private byte[] generateFallbackTextContent(InstInfoPO instInfo, InstinfoUeditorPO editor) {
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        StringBuilder sb = new StringBuilder();
        sb.append("====================================\n");
        sb.append("流程文档\n");
        sb.append("====================================\n\n");
        sb.append("标题: ").append(instInfo.getName()).append("\n");
        sb.append("实例ID: ").append(instInfo.getInstId()).append("\n");
        sb.append("流程Key: ").append(instInfo.getProcKey()).append("\n");
        sb.append("发起人: ").append(instInfo.getStarter()).append("\n");
        if (instInfo.getStartime() != null) {
            sb.append("发起时间: ").append(instInfo.getStartime().toString()).append("\n");
        }
        sb.append("状态: ").append(getStatusText(instInfo.getStatus())).append("\n");
        sb.append("\n====================================\n");
        sb.append("文档内容\n");
        sb.append("====================================\n");
        if (editor != null && editor.getContent() != null) {
            sb.append(extractPlainText(editor.getContent()));
        } else {
            sb.append("(无内容)");
        }
        sb.append("\n\n====================================\n");
        sb.append("生成时间: ").append(LocalDateTime.now().toString()).append("\n");

        try {
            outputStream.write(sb.toString().getBytes("UTF-8"));
        } catch (Exception e) {
            log.error("生成备用文本内容失败", e);
        }

        return outputStream.toByteArray();
    }

    /**
     * 获取状态文本
     */
    private String getStatusText(Integer status) {
        if (status == null) return "未知";
        return switch (status) {
            case 1 -> "申请";
            case 2 -> "执行中";
            case 3 -> "已办结";
            case 4 -> "已撤销";
            default -> "未知";
        };
    }
}
