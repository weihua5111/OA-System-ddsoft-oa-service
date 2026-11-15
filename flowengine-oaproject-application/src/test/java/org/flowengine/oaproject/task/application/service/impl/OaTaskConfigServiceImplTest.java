package org.flowengine.oaproject.task.application.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.oaproject.task.infrastructure.entity.CollabTaskFieldDefPO;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTagMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFieldDefMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskFormMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskSetMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskStatusConfigMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskTagMapper;
import org.flowengine.oaproject.task.infrastructure.mapper.CollabTaskViewMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 自定义字段校验测试（P2-01：必填/类型/选项）
 *
 * @author 陈伟华
 * @since JDK 25
 */
@Tag("local")
class OaTaskConfigServiceImplTest {

    private CollabTaskFieldDefMapper fieldMapper;
    private OaTaskConfigServiceImpl service;

    @BeforeEach
    void setUp() {
        fieldMapper = mock(CollabTaskFieldDefMapper.class);
        service = new OaTaskConfigServiceImpl(
                fieldMapper,
                mock(CollabTaskStatusConfigMapper.class),
                mock(CollabTagMapper.class),
                mock(CollabTaskTagMapper.class),
                mock(CollabTaskSetMapper.class),
                mock(CollabTaskViewMapper.class),
                mock(CollabTaskFormMapper.class),
                new ObjectMapper());
    }

    private CollabTaskFieldDefPO def(String key, String type, int required, String options) {
        CollabTaskFieldDefPO po = new CollabTaskFieldDefPO();
        po.setFieldKey(key);
        po.setFieldName(key);
        po.setFieldType(type);
        po.setRequired(required);
        po.setOptions(options);
        po.setEnabled(1);
        return po;
    }

    @Test
    void requiredMissingThrows() {
        when(fieldMapper.selectList(any())).thenReturn(List.of(def("customer", "text", 1, null)));
        assertThrows(ServiceException.class, () -> service.validateCustomFields(null, Map.of()));
    }

    @Test
    void numberInvalidThrows() {
        when(fieldMapper.selectList(any())).thenReturn(List.of(def("amount", "number", 0, null)));
        assertThrows(ServiceException.class, () -> service.validateCustomFields(null, Map.of("amount", "abc")));
    }

    @Test
    void selectOutOfOptionsThrows() {
        when(fieldMapper.selectList(any())).thenReturn(List.of(def("level", "select", 0, "[\"A\",\"B\"]")));
        assertThrows(ServiceException.class, () -> service.validateCustomFields(null, Map.of("level", "C")));
    }

    @Test
    void validValuesSerialized() {
        when(fieldMapper.selectList(any())).thenReturn(List.of(
                def("customer", "text", 1, null),
                def("amount", "number", 0, null),
                def("level", "select", 0, "[\"A\",\"B\"]")));
        String json = service.validateCustomFields(null, Map.of("customer", "甲方", "amount", "12.5", "level", "A"));
        assertTrue(json.contains("甲方"));
        assertTrue(json.contains("12.5"));
        assertTrue(json.contains("\"A\""));
    }

    @Test
    void optionalEmptySkipped() {
        when(fieldMapper.selectList(any())).thenReturn(List.of(def("note", "text", 0, null)));
        String json = service.validateCustomFields(null, Map.of("note", ""));
        assertEquals("{}", json);
    }
}