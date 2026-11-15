package org.flowengine.exam.application;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.exam.domain.model.entity.ExamBaseEntity;
import org.flowengine.exam.domain.repository.ExamRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 考试管理通用 CRUD 应用服务。
 * <p>
 * 20261115-chenweihua：13 资源共享「标量列 + data JSON」形态，统一 CRUD：
 * data 存完整前端 DTO（整块读写），标量列由 DTO 同名字段反射填充供过滤。
 * 读取时以 data 为权威并把列 id 覆盖回去（雪花 ID 字符串）；写入时生成/沿用雪花 ID。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ExamCrudService {

    private final ExamRepository examRepository;

    /** 忽略 DTO 中实体没有的嵌套字段（options/children/sections 等只进 data JSON）；自动注册 JavaTime 等模块 */
    private static final ObjectMapper MAPPER = new ObjectMapper()
            .findAndRegisterModules()
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);

    /** 实体 → 前端 DTO（data 为权威，id 用列值覆盖） */
    @SuppressWarnings("unchecked")
    public Map<String, Object> toDto(ExamBaseEntity entity) {
        Map<String, Object> dto;
        try {
            dto = entity.getData() == null || entity.getData().isBlank()
                    ? new LinkedHashMap<>()
                    : MAPPER.readValue(entity.getData(), LinkedHashMap.class);
        } catch (Exception e) {
            log.warn("[Exam] data JSON 解析失败 id={}", entity.getId(), e);
            dto = new LinkedHashMap<>();
        }
        dto.put("id", String.valueOf(entity.getId()));
        // 考试有效状态按时间推导（published→ongoing→ended），与前端 deriveExamStatus 同口径；
        // 存储态保留生命周期阶段，展示态随时间自动推进，监考/列表据此识别进行中考试。
        if (dto.containsKey("startTime") && dto.containsKey("endTime") && dto.containsKey("status")) {
            com.fasterxml.jackson.databind.node.ObjectNode node = MAPPER.valueToTree(dto);
            String derived = org.flowengine.exam.domain.rule.ExamStateRule.deriveStatus(node, System.currentTimeMillis());
            dto.put("status", derived);
        }
        return dto;
    }

    public List<Map<String, Object>> list(String resource, Map<String, String> filters) {
        List<ExamBaseEntity> entities = examRepository.list(resource, filters);
        List<Map<String, Object>> out = new ArrayList<>(entities.size());
        for (ExamBaseEntity e : entities) {
            out.add(toDto(e));
        }
        return out;
    }

    /** 分页列表：返回 {rows, total, pageNum, pageSize}（前端 unwrap 取 rows） */
    public Map<String, Object> page(String resource, Map<String, String> filters, int pageNum, int pageSize) {
        com.baomidou.mybatisplus.core.metadata.IPage<ExamBaseEntity> p = examRepository.page(resource, filters, pageNum, pageSize);
        List<Map<String, Object>> rows = new ArrayList<>(p.getRecords().size());
        for (ExamBaseEntity e : p.getRecords()) {
            rows.add(toDto(e));
        }
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("rows", rows);
        out.put("total", p.getTotal());
        out.put("pageNum", pageNum);
        out.put("pageSize", pageSize);
        return out;
    }

    public Map<String, Object> getById(String resource, Long id) {
        ExamBaseEntity e = examRepository.getById(resource, id);
        if (e == null) {
            throw new ServiceException("记录不存在或已删除");
        }
        return toDto(e);
    }

    /** DTO → 实体（填充同名标量列，data 存完整 DTO） */
    private ExamBaseEntity toEntity(String resource, Map<String, Object> dto) {
        ExamBaseEntity probe = examRepository.newEntity(resource);
        Map<String, Object> scalar = new LinkedHashMap<>(dto);
        scalar.remove("id");
        ExamBaseEntity entity;
        try {
            entity = MAPPER.convertValue(scalar, probe.getClass());
        } catch (Exception e) {
            throw new ServiceException("字段类型不合法: " + e.getMessage());
        }
        try {
            entity.setData(MAPPER.writeValueAsString(dto));
        } catch (Exception e) {
            throw new ServiceException("DTO 序列化失败");
        }
        return entity;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> create(String resource, Map<String, Object> dto) {
        ExamBaseEntity entity = toEntity(resource, dto);
        entity.setId(null);
        entity.setCreateBy(LoginHelper.getUserIdStr());
        entity.setCreateTime(LocalDateTime.now());
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        entity.setUpdateTime(LocalDateTime.now());
        Long id = examRepository.insert(resource, entity);
        dto.put("id", String.valueOf(id));
        return dto;
    }

    @Transactional(rollbackFor = Exception.class)
    public Map<String, Object> update(String resource, Map<String, Object> dto) {
        Long id = parseId(dto.get("id"));
        if (id == null) {
            throw new ServiceException("缺少有效的记录ID");
        }
        ExamBaseEntity existing = examRepository.getById(resource, id);
        if (existing == null) {
            throw new ServiceException("记录不存在或已删除");
        }
        ExamBaseEntity entity = toEntity(resource, dto);
        entity.setId(id);
        entity.setUpdateBy(LoginHelper.getUserIdStr());
        entity.setUpdateTime(LocalDateTime.now());
        Integer expected = dto.get("version") instanceof Number n ? n.intValue() : existing.getVersion();
        int rows = examRepository.update(resource, entity, expected);
        if (rows == 0) {
            throw new ServiceException("记录已被其他会话修改，请刷新后重试");
        }
        return getById(resource, id);
    }

    @Transactional(rollbackFor = Exception.class)
    public void deleteByIds(String resource, List<Long> ids) {
        examRepository.deleteByIds(resource, ids);
    }

    /** 安全解析 ID（雪花 ID 字符串 → Long）；兼容 JsonNode（取 asText，避免 toString 带引号） */
    public static Long parseId(Object raw) {
        if (raw == null) {
            return null;
        }
        String s = raw instanceof com.fasterxml.jackson.databind.JsonNode jn ? jn.asText() : String.valueOf(raw);
        s = s.trim().replace("\"", "");
        if (s.isEmpty() || "null".equals(s)) {
            return null;
        }
        try {
            return Long.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}