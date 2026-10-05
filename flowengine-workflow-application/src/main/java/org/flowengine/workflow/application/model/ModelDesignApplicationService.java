package org.flowengine.workflow.application.model;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.model.dto.*;
import org.flowengine.workflow.application.model.request.*;
import org.flowengine.workflow.application.model.util.BpmnValidationExceptionTranslator;
import org.flowengine.workflow.domain.model.definition.Category;
import org.flowengine.workflow.domain.model.definition.WorkflowModel;
import org.flowengine.workflow.domain.repository.CategoryRepository;
import org.flowengine.workflow.domain.repository.WorkflowModelRepository;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.engine.repository.Deployment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.flowable.common.engine.api.io.InputStreamProvider;

/**
 * 流程模型设计应用服务
 * 提供流程模型的CRUD、导入导出、部署等操作
 *
 * 2026-09-04 DDD 整改：应用层改为通过 Repository 接口操作领域模型，
 * 不再直接依赖 ModelMapper/CategoryMapper 和 ModelPO/CategoryPO
 *
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ModelDesignApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ModelDesignApplicationService.class);

    private final WorkflowModelRepository workflowModelRepository;
    private final CategoryRepository categoryRepository;
    private final FlowableEngineService flowableEngineService;

    /**
     * 用于把磁盘IO排除在事务之外后，显式划定数据库部分的边界。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     */
    private final PlatformTransactionManager transactionManager;

    /**
     * 分页获取模型列表
     * @param name 模型名称（模糊查询）
     * @param categoryId 分类ID
     * @param page 页码
     * @param size 每页大小
     * @return 分页结果
     */
    public PageResult<ModelListDTO> list(String name, Long categoryId, Integer page, Integer size) {
        log.info("查询模型列表: name={}, categoryId={}, page={}, size={}", name, categoryId, page, size);

        List<WorkflowModel> modelList;
        if (categoryId != null) {
            modelList = workflowModelRepository.findByCategoryId(String.valueOf(categoryId));
        } else {
            modelList = workflowModelRepository.findAll();
        }

        // 过滤名称
        if (name != null && !name.isBlank()) {
            modelList = modelList.stream()
                    .filter(m -> m.getModelName() != null && m.getModelName().contains(name))
                    .toList();
        }

        // 过滤已删除
        modelList = modelList.stream()
                .filter(m -> m.getDelFlag() == null || m.getDelFlag() == 0)
                .toList();

        // 分页处理
        int total = modelList.size();
        int start = (page - 1) * size;
        int end = Math.min(start + size, total);

        List<ModelListDTO> rows = new ArrayList<>();
        if (start < total) {
            for (WorkflowModel model : modelList.subList(start, end)) {
                rows.add(convertToListDTO(model));
            }
        }

        return PageResult.of(rows, (long) total, page, size);
    }

    /**
     * 获取模型详情
     * @param id 模型ID
     * @return 模型详情DTO
     */
    public ModelDetailDTO getById(Long id) {
        log.info("获取模型详情: id={}", id);

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        ModelDetailDTO dto = new ModelDetailDTO();
        BeanUtil.copyProperties(model, dto);
        dto.setId(model.getId());
        dto.setName(model.getModelName());
        dto.setKey(model.getModelKey());
        dto.setCategoryId(model.getCategoryId());

        // 获取分类名称（按业务ID categoryId 字符串查分类表）
        if (model.getCategoryId() != null) {
            Category category = categoryRepository.findByCategoryId(model.getCategoryId()).orElse(null);
            if (category != null) {
                dto.setCategoryName(category.getCategoryName());
            }
        }

        // 获取版本历史（当前版本）
        List<ModelVersionDTO> versions = new ArrayList<>();
        ModelVersionDTO versionDTO = new ModelVersionDTO();
        versionDTO.setId(model.getId());
        versionDTO.setVersion(1);
        versionDTO.setXml(model.getModelEditorJson());
        versionDTO.setCreateBy(model.getCreateBy() != null ? parseLong(model.getCreateBy()) : null);
        versionDTO.setCreateTime(model.getCreateTime());
        versions.add(versionDTO);
        dto.setVersions(versions);

        return dto;
    }

    /**
     * 获取模型XML
     * @param id 模型ID
     * @return 模型XML字符串
     */
    public String getModelXml(Long id) {
        log.info("获取模型XML: id={}", id);

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        String xml = model.getModelEditorJson();
        if (xml == null || xml.isBlank()) {
            xml = generateDefaultBpmnXml(model);
        }

        return xml;
    }

    /**
     * 创建模型
     * @param request 创建请求
     * @return 新建模型ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long create(ModelCreateRequest request) {
        log.info("创建模型: name={}, key={}", request.getName(), request.getKey());

        // 检查Key唯一性
        if (workflowModelRepository.findByModelKey(request.getKey()).isPresent()) {
            throw new WorkflowBusinessException("模型KEY已存在 " + request.getKey());
        }

        // 2026-09-04: WorkflowModel 只有 @Builder 没有无参构造，新建统一走 builder
        WorkflowModel model = WorkflowModel.builder()
                .modelName(request.getName())
                .modelKey(request.getKey())
                .description(request.getDescription())
                .categoryId(request.getCategoryId())
                .status("draft")
                .delFlag(0)
                .createTime(LocalDateTime.now())
                .createBy("system")
                .build();

        WorkflowModel saved = workflowModelRepository.save(model);

        log.info("创建模型成功: id={}", saved.getId());
        return saved.getId();
    }

    /**
     * 更新模型
     * @param id 模型ID
     * @param request 更新请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ModelUpdateRequest request) {
        log.info("更新模型: id={}", id);

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            model.setModelName(request.getName());
        }
        if (request.getDescription() != null) {
            model.setDescription(request.getDescription());
        }
        if (request.getCategoryId() != null) {
            model.setCategoryId(request.getCategoryId());
        }
        if (request.getModelEditorJson() != null) {
            model.setModelEditorJson(request.getModelEditorJson());
        }
        if (request.getFormJson() != null) {
            model.setFormJson(request.getFormJson());
        }

        workflowModelRepository.update(model);

        log.info("更新模型成功: id={}", id);
    }

    /**
     * 保存模型XML
     * @param id 模型ID
     * @param request XML保存请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void saveXml(Long id, ModelXmlSaveRequest request) {
        log.info("保存模型XML: id={}", id);

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        model.setModelEditorJson(request.getXml());
        if (request.getSvgXml() != null) {
            model.setModelSvgXml(request.getSvgXml());
        }

        workflowModelRepository.update(model);

        log.info("保存模型XML成功: id={}", id);
    }

    /**
     * 部署模型
     * @param id 模型ID
     * @return 部署ID
     */
    @Transactional(rollbackFor = Exception.class)
    public String deploy(Long id) {
        log.info("部署模型: id={}", id);

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        String xml = model.getModelEditorJson();
        if (xml == null || xml.isBlank()) {
            throw new WorkflowBusinessException("模型XML为空，无法部署");
        }

        // 调用Flowable部署（传 version 使 deployment key 唯一，避免 procdef 版本混乱）
        Deployment deployment;
        try {
            deployment = flowableEngineService.deployProcess(
                    model.getModelKey(),
                    model.getModelName(),
                    xml,
                    model.getVersion()
            );
        } catch (Exception e) {
            log.error("部署模型失败: id={}", id, e);
            String friendlyMessage = BpmnValidationExceptionTranslator.translate(e.getMessage());
            if (friendlyMessage == null) {
                friendlyMessage = "部署失败: " + (e.getMessage() == null ? "未知错误" : e.getMessage());
            }
            throw new WorkflowBusinessException(friendlyMessage);
        }

        // 更新模型状态为已部署，并自增版本号（与 FlowModelApplicationService.deploy 行为一致）
        model.setStatus("published");
        model.setVersion(model.getVersion() == null || model.getVersion() < 1 ? 1 : model.getVersion() + 1);
        workflowModelRepository.update(model);

        log.info("部署模型成功: id={}, deploymentId={}", id, deployment.getId());
        return deployment.getId();
    }

    /**
     * 删除模型
     * @param id 模型ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void delete(Long id) {
        log.info("删除模型: id={}", id);

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        model.setDelFlag(1);
        workflowModelRepository.update(model);

        log.info("删除模型成功: id={}", id);
    }

    /**
     * 获取版本历史
     * @param id 模型ID
     * @return 版本历史列表
     */
    public List<ModelVersionDTO> getVersions(Long id) {
        log.info("获取版本历史: id={}", id);

        List<ModelVersionDTO> versions = new ArrayList<>();

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model != null) {
            ModelVersionDTO dto = new ModelVersionDTO();
            dto.setId(model.getId());
            dto.setVersion(1);
            dto.setXml(model.getModelEditorJson());
            dto.setCreateBy(model.getCreateBy() != null ? parseLong(model.getCreateBy()) : null);
            dto.setCreateTime(model.getCreateTime());
            versions.add(dto);
        }

        return versions;
    }

    /**
     * 导出模型
     * @param id 模型ID
     * @param response HTTP响应
     * @throws IOException IO异常
     */
    public void export(Long id, jakarta.servlet.http.HttpServletResponse response) throws IOException {
        log.info("导出模型: id={}", id);

        WorkflowModel model = workflowModelRepository.findById(id).orElse(null);
        if (model == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        String xml = model.getModelEditorJson();
        if (xml == null || xml.isBlank()) {
            xml = generateDefaultBpmnXml(model);
        }

        // 设置响应头
        String fileName = model.getModelKey() + ".bpmn20.xml";
        response.setContentType("application/xml");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        response.getOutputStream().write(xml.getBytes(StandardCharsets.UTF_8));
        response.getOutputStream().flush();

        log.info("导出模型成功: id={}", id);
    }

    /**
     * 导入模型
     *
     * 读取上传文件属不可回滚的磁盘IO，不应在持有数据库连接期间执行，故移到事务外；
     * 数据库部分用 TransactionTemplate 单独划定边界，原子性与回滚语义不变。
     *
     * 开发时间：2026-10-05
     * 作者：chenweihua
     *
     * @param file BPMN文件
     * @param categoryId 分类ID
     * @return 新建模型ID
     * @throws IOException IO异常
     */
    public Long importModel(MultipartFile file, Long categoryId) throws IOException {
        log.info("导入模型: fileName={}, categoryId={}", file.getOriginalFilename(), categoryId);

        // 事务外：读取文件内容
        String xml = new String(file.getBytes(), StandardCharsets.UTF_8);

        return new TransactionTemplate(transactionManager).execute(status -> {
            // 解析基本XML信息
            String key = extractModelKey(xml);
            String name = extractModelName(xml);
            if (name == null || name.isBlank()) {
                name = file.getOriginalFilename().replace(".bpmn20.xml", "");
            }

            // 检查Key唯一性
            if (workflowModelRepository.findByModelKey(key).isPresent()) {
                throw new WorkflowBusinessException("模型KEY已存在 " + key);
            }

            // 2026-09-04: categoryId 在领域模型中是 String，Long 入参需要转换
            WorkflowModel model = WorkflowModel.builder()
                    .modelName(name)
                    .modelKey(key != null ? key : "imported_" + System.currentTimeMillis())
                    .modelEditorJson(xml)
                    .categoryId(categoryId != null ? String.valueOf(categoryId) : null)
                    .status("draft")
                    .delFlag(0)
                    .createTime(LocalDateTime.now())
                    .createBy("system")
                    .build();

            WorkflowModel saved = workflowModelRepository.save(model);

            log.info("导入模型成功: id={}", saved.getId());
            return saved.getId();
        });
    }

    /**
     * 获取分类列表
     * @return 分类列表
     */
    public List<ModelCategoryDTO> getCategoryList() {
        log.info("获取分类列表");

        List<Category> categories = categoryRepository.findAllActive();
        return categories.stream().map(this::convertToCategoryDTO).toList();
    }

    /**
     * 创建分类
     * @param request 创建请求
     * @return 新建分类ID
     */
    @Transactional(rollbackFor = Exception.class)
    public Long createCategory(CategoryCreateRequest request) {
        log.info("创建分类: name={}", request.getName());

        Category category = Category.builder()
                .categoryName(request.getName())
                .categoryCode(request.getCode())
                .parentId(request.getParentId())
                .sort(request.getSort() != null ? request.getSort() : 0)
                .status(request.getStatus() != null ? request.getStatus() : 0)
                .build();

        Category saved = categoryRepository.save(category);

        log.info("创建分类成功: id={}", saved.getId());
        return saved.getId();
    }

    /**
     * 删除分类
     * @param id 分类ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        log.info("删除分类: id={}", id);

        Category category = categoryRepository.findById(id).orElse(null);
        if (category == null) {
            throw new WorkflowBusinessException("分类不存在 " + id);
        }

        categoryRepository.deleteById(id);
        log.info("删除分类成功: id={}", id);
    }

    /**
     * 检查模型Key是否存在
     * @param key 模型Key
     * @return 是否存在
     */
    public boolean existsByKey(String key) {
        log.info("检查模型KEY: key={}", key);

        return workflowModelRepository.findByModelKey(key).isPresent();
    }

    /**
     * 验证XML格式
     * @param xml XML内容
     * @return 验证结果
     */
    public XmlValidateResultDTO validateXml(String xml) {
        log.info("验证XML");

        XmlValidateResultDTO result = new XmlValidateResultDTO();
        result.setValid(true);
        result.setErrors(new ArrayList<>());

        if (xml == null || xml.isBlank()) {
            result.setValid(false);
            result.setErrors(List.of("XML内容为空"));
            return result;
        }

        try {
            // 简单验证XML结构：检查是否包含process标签和startEvent
            if (!xml.contains("process") || !xml.contains("startEvent")) {
                result.setValid(false);
                result.setErrors(List.of("XML格式错误：缺少process或startEvent元素"));
                return result;
            }
        } catch (Exception e) {
            result.setValid(false);
            result.setErrors(List.of("XML解析错误: " + e.getMessage()));
        }

        return result;
    }

    /**
     * 获取StencilSet配置
     * @return StencilSet JSON
     */
    public String getStencilSet() {
        log.info("获取StencilSet");
        return """
            {
                "resourceUri": "/stencilset/bpmn/stencilset.json",
                "namespace": "http://b3mn.org/stencilset/bpmn/2.0#"
            }
            """;
    }

    // ========== 私有方法 ==========

    private ModelListDTO convertToListDTO(WorkflowModel model) {
        ModelListDTO dto = new ModelListDTO();
        dto.setId(model.getId());
        dto.setName(model.getModelName());
        dto.setKey(model.getModelKey());
        dto.setDescription(model.getDescription());
        dto.setVersion(1);
        dto.setCategoryId(model.getCategoryId());
        dto.setXml(model.getModelEditorJson());
        dto.setThumbnail(model.getModelSvgXml());
        dto.setStatus(model.getStatus());
        dto.setCreateBy(model.getCreateBy() != null ? parseLong(model.getCreateBy()) : null);
        dto.setCreateTime(model.getCreateTime());

        // 获取分类名称（按业务ID categoryId 字符串查分类表）
        if (model.getCategoryId() != null) {
            Category category = categoryRepository.findByCategoryId(model.getCategoryId()).orElse(null);
            if (category != null) {
                dto.setCategoryName(category.getCategoryName());
            }
        }

        return dto;
    }

    private ModelCategoryDTO convertToCategoryDTO(Category category) {
        ModelCategoryDTO dto = new ModelCategoryDTO();
        dto.setId(category.getId());
        dto.setName(category.getCategoryName());
        dto.setCode(category.getCategoryCode());
        dto.setParentId(category.getParentId());
        dto.setSort(category.getSort());
        dto.setStatus(category.getStatus());
        return dto;
    }

    private String generateDefaultBpmnXml(WorkflowModel model) {
        return """
            <?xml version="1.0" encoding="UTF-8"?>
            <definitions xmlns="http://www.omg.org/spec/BPMN/20100524/MODEL"
                        xmlns:bpmndi="http://www.omg.org/spec/BPMN/20100524/DI"
                        xmlns:dc="http://www.omg.org/spec/DD/20100524/DC"
                        targetNamespace="http://flowable.org/bpmn">
              <process id="%s" name="%s" isExecutable="true">
                <startEvent id="startEvent1"/>
              </process>
            </definitions>
            """.formatted(model.getModelKey(), model.getModelName());
    }

    private String extractModelKey(String xml) {
        int idStart = xml.indexOf("id=\"");
        if (idStart > 0) {
            idStart += 4;
            int idEnd = xml.indexOf("\"", idStart);
            if (idEnd > idStart) {
                return xml.substring(idStart, idEnd);
            }
        }
        return null;
    }

    private String extractModelName(String xml) {
        int nameStart = xml.indexOf("name=\"");
        if (nameStart > 0) {
            nameStart += 6;
            int nameEnd = xml.indexOf("\"", nameStart);
            if (nameEnd > nameStart) {
                return xml.substring(nameStart, nameEnd);
            }
        }
        return null;
    }

    private Long parseLong(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
