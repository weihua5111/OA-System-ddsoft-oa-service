package org.flowengine.workflow.application.model;

import cn.hutool.core.bean.BeanUtil;
import lombok.RequiredArgsConstructor;
import org.flowengine.common.result.PageResult;
import org.flowengine.workflow.application.model.dto.*;
import org.flowengine.workflow.application.model.request.*;
import org.flowengine.workflow.application.model.util.BpmnValidationExceptionTranslator;
import org.flowengine.workflow.domain.service.WorkflowBusinessException;
import org.flowengine.workflow.infrastructure.workflow.engine.FlowableEngineService;
import org.flowengine.workflow.infrastructure.workflow.mapper.CategoryMapper;
import org.flowengine.workflow.infrastructure.workflow.mapper.ModelMapper;
import org.flowengine.workflow.infrastructure.workflow.persistence.CategoryPO;
import org.flowengine.workflow.infrastructure.workflow.persistence.ModelPO;
import org.flowable.bpmn.converter.BpmnXMLConverter;
import org.flowable.engine.repository.Deployment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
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
 * @author ChenWeihua
 * @since JDK 25
 */
@Service
@RequiredArgsConstructor
public class ModelDesignApplicationService {

    private static final org.slf4j.Logger log = org.slf4j.LoggerFactory.getLogger(ModelDesignApplicationService.class);

    private final ModelMapper modelMapper;
    private final CategoryMapper categoryMapper;
    private final FlowableEngineService flowableEngineService;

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

        List<ModelPO> modelList;
        if (categoryId != null) {
            modelList = modelMapper.selectByCateid(categoryId);
        } else {
            modelList = modelMapper.selectList(null);
        }

        // 过滤名称
        if (name != null && !name.isBlank()) {
            modelList = modelList.stream()
                    .filter(m -> m.getName() != null && m.getName().contains(name))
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
            for (ModelPO po : modelList.subList(start, end)) {
                rows.add(convertToListDTO(po));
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

        ModelPO po = modelMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        ModelDetailDTO dto = new ModelDetailDTO();
        BeanUtil.copyProperties(po, dto);
        dto.setId(po.getId());
        dto.setName(po.getName());
        dto.setKey(po.getKey());
        dto.setCategoryId(po.getCateid() != null ? po.getCateid() : null);

        // 获取分类名称（按业务ID categoryId 字符串查分类表）
        if (po.getCateid() != null) {
            CategoryPO category = categoryMapper.selectByCategoryId(po.getCateid());
            if (category != null) {
                dto.setCategoryName(category.getCategoryName());
            }
        }

        // 获取版本历史（当前版本）
        List<ModelVersionDTO> versions = new ArrayList<>();
        ModelVersionDTO versionDTO = new ModelVersionDTO();
        versionDTO.setId(po.getId());
        versionDTO.setVersion(1);
        versionDTO.setXml(po.getModelEditorJson());
        versionDTO.setCreateBy(po.getCreator() != null ? parseLong(po.getCreator()) : null);
        versionDTO.setCreateTime(po.getCreatime());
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

        ModelPO po = modelMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        String xml = po.getModelEditorJson();
        if (xml == null || xml.isBlank()) {
            xml = generateDefaultBpmnXml(po);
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
        ModelPO existing = modelMapper.selectByModelKey(request.getKey());
        if (existing != null) {
            throw new WorkflowBusinessException("模型KEY已存在 " + request.getKey());
        }

        ModelPO po = new ModelPO();
        po.setModelId(String.valueOf(System.currentTimeMillis()));
        po.setName(request.getName());
        po.setKey(request.getKey());
        po.setDescription(request.getDescription());
        po.setCateid(request.getCategoryId() != null ? parseLong(request.getCategoryId()) : null);
        po.setStatus("draft"); // 草稿
        po.setDelFlag(0);
        po.setCreatime(LocalDateTime.now());
        po.setCreator("system");

        modelMapper.insert(po);

        log.info("创建模型成功: id={}", po.getId());
        return po.getId();
    }

    /**
     * 更新模型
     * @param id 模型ID
     * @param request 更新请求
     */
    @Transactional(rollbackFor = Exception.class)
    public void update(Long id, ModelUpdateRequest request) {
        log.info("更新模型: id={}", id);

        ModelPO po = modelMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            po.setName(request.getName());
        }
        if (request.getDescription() != null) {
            po.setDescription(request.getDescription());
        }
        if (request.getCategoryId() != null) {
            po.setCateid(parseLong(request.getCategoryId()));
        }
        if (request.getModelEditorJson() != null) {
            po.setModelEditorJson(request.getModelEditorJson());
        }
        if (request.getFormJson() != null) {
            po.setFormJson(request.getFormJson());
        }

        modelMapper.updateById(po);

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

        ModelPO po = modelMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        po.setModelEditorJson(request.getXml());
        if (request.getSvgXml() != null) {
            po.setSvgXml(request.getSvgXml());
        }

        modelMapper.updateById(po);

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

        ModelPO po = modelMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        String xml = po.getModelEditorJson();
        if (xml == null || xml.isBlank()) {
            throw new WorkflowBusinessException("模型XML为空，无法部署");
        }

        // 调用Flowable部署（传 version 使 deployment key 唯一，避免 procdef 版本混乱）
        Deployment deployment;
        try {
            deployment = flowableEngineService.deployProcess(
                    po.getKey(),
                    po.getName(),
                    xml,
                    po.getVersion()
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
        po.setStatus("published");
        po.setVersion(po.getVersion() == null || po.getVersion() < 1 ? 1 : po.getVersion() + 1);
        modelMapper.updateById(po);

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

        ModelPO po = modelMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        po.setDelFlag(1);
        modelMapper.updateById(po);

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

        ModelPO po = modelMapper.selectById(id);
        if (po != null) {
            ModelVersionDTO dto = new ModelVersionDTO();
            dto.setId(po.getId());
            dto.setVersion(1);
            dto.setXml(po.getModelEditorJson());
            dto.setCreateBy(po.getCreator() != null ? parseLong(po.getCreator()) : null);
            dto.setCreateTime(po.getCreatime());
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

        ModelPO po = modelMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("模型不存在 " + id);
        }

        String xml = po.getModelEditorJson();
        if (xml == null || xml.isBlank()) {
            xml = generateDefaultBpmnXml(po);
        }

        // 设置响应头
        String fileName = po.getKey() + ".bpmn20.xml";
        response.setContentType("application/xml");
        response.setHeader("Content-Disposition", "attachment; filename=\"" + fileName + "\"");
        response.getOutputStream().write(xml.getBytes(StandardCharsets.UTF_8));
        response.getOutputStream().flush();

        log.info("导出模型成功: id={}", id);
    }

    /**
     * 导入模型
     * @param file BPMN文件
     * @param categoryId 分类ID
     * @return 新建模型ID
     * @throws IOException IO异常
     */
    @Transactional(rollbackFor = Exception.class)
    public Long importModel(MultipartFile file, Long categoryId) throws IOException {
        log.info("导入模型: fileName={}, categoryId={}", file.getOriginalFilename(), categoryId);

        String xml = new String(file.getBytes(), StandardCharsets.UTF_8);

        // 解析基本XML信息
        String key = extractModelKey(xml);
        String name = extractModelName(xml);
        if (name == null || name.isBlank()) {
            name = file.getOriginalFilename().replace(".bpmn20.xml", "");
        }

        // 检查Key唯一性
        ModelPO existing = modelMapper.selectByModelKey(key);
        if (existing != null) {
            throw new WorkflowBusinessException("模型KEY已存在 " + key);
        }

        ModelPO po = new ModelPO();
        po.setModelId(String.valueOf(System.currentTimeMillis()));
        po.setName(name);
        po.setKey(key != null ? key : "imported_" + System.currentTimeMillis());
        po.setModelEditorJson(xml);
        po.setCateid(categoryId);
        po.setStatus("draft");
        po.setDelFlag(0);
        po.setCreatime(LocalDateTime.now());
        po.setCreator("system");

        modelMapper.insert(po);

        log.info("导入模型成功: id={}", po.getId());
        return po.getId();
    }

    /**
     * 获取分类列表
     * @return 分类列表
     */
    public List<ModelCategoryDTO> getCategoryList() {
        log.info("获取分类列表");

        List<CategoryPO> categories = categoryMapper.selectList(null);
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

        CategoryPO po = new CategoryPO();
        po.setCategoryName(request.getName());
        po.setCategoryCode(request.getCode());
        po.setParentId(request.getParentId());
        po.setSort(request.getSort() != null ? request.getSort() : 0);
        po.setStatus(request.getStatus() != null ? request.getStatus() : 0);

        categoryMapper.insert(po);

        log.info("创建分类成功: id={}", po.getId());
        return po.getId();
    }

    /**
     * 删除分类
     * @param id 分类ID
     */
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(Long id) {
        log.info("删除分类: id={}", id);

        CategoryPO po = categoryMapper.selectById(id);
        if (po == null) {
            throw new WorkflowBusinessException("分类不存在 " + id);
        }

        categoryMapper.deleteById(id);
        log.info("删除分类成功: id={}", id);
    }

    /**
     * 检查模型Key是否存在
     * @param key 模型Key
     * @return 是否存在
     */
    public boolean existsByKey(String key) {
        log.info("检查模型KEY: key={}", key);

        ModelPO po = modelMapper.selectByModelKey(key);
        return po != null;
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

    private ModelListDTO convertToListDTO(ModelPO po) {
        ModelListDTO dto = new ModelListDTO();
        dto.setId(po.getId());
        dto.setName(po.getName());
        dto.setKey(po.getKey());
        dto.setDescription(po.getDescription());
        dto.setVersion(1);
        dto.setCategoryId(po.getCateid());
        dto.setXml(po.getModelEditorJson());
        dto.setThumbnail(po.getSvgXml());
        dto.setStatus(po.getStatus());
        dto.setCreateBy(po.getCreator() != null ? parseLong(po.getCreator()) : null);
        dto.setCreateTime(po.getCreatime());

        // 获取分类名称（按业务ID categoryId 字符串查分类表）
        if (po.getCateid() != null) {
            CategoryPO category = categoryMapper.selectByCategoryId(po.getCateid());
            if (category != null) {
                dto.setCategoryName(category.getCategoryName());
            }
        }

        return dto;
    }

    private ModelCategoryDTO convertToCategoryDTO(CategoryPO po) {
        ModelCategoryDTO dto = new ModelCategoryDTO();
        dto.setId(po.getId());
        dto.setName(po.getCategoryName());
        dto.setCode(po.getCategoryCode());
        dto.setParentId(po.getParentId());
        dto.setSort(po.getSort());
        dto.setStatus(po.getStatus());
        return dto;
    }

    private String generateDefaultBpmnXml(ModelPO po) {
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
            """.formatted(po.getKey(), po.getName());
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
