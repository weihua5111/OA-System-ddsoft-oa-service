package org.flowengine.oaproject.task.application.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.oaproject.task.domain.model.CollabTaskFieldDef;
import org.flowengine.oaproject.task.domain.repository.CollabTagStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFieldDefStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskFormStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskSetStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskStatusConfigStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskTagStorePort;
import org.flowengine.oaproject.task.domain.repository.CollabTaskViewStorePort;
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
 */
@Tag("local")
class OaTaskConfigServiceImplTest {

    private CollabTaskFieldDefStorePort fieldPort;
    private OaTaskConfigServiceImpl service;

    @BeforeEach
    void setUp() {
        fieldPort = mock(CollabTaskFieldDefStorePort.class);
        service = new OaTaskConfigServiceImpl(
                fieldPort,
                mock(CollabTaskStatusConfigStorePort.class),
                mock(CollabTagStorePort.class),
                mock(CollabTaskTagStorePort.class),
                mock(CollabTaskSetStorePort.class),
                mock(CollabTaskViewStorePort.class),
                mock(CollabTaskFormStorePort.class),
                new ObjectMapper());
    }

    private CollabTaskFieldDef def(String key, String type, int required, String options) {
        CollabTaskFieldDef po = mock(CollabTaskFieldDef.class);
        when(po.getFieldKey()).thenReturn(key);
        when(po.getFieldName()).thenReturn(key);
        when(po.getFieldType()).thenReturn(type);
        when(po.getRequired()).thenReturn(required);
        when(po.getOptions()).thenReturn(options);
        return po;
    }

    @Test
    void requiredMissingThrows() {
        List<CollabTaskFieldDef> defs = List.of(def("customer", "text", 1, null));
        when(fieldPort.selectList(any())).thenReturn(defs);
        assertThrows(ServiceException.class, () -> service.validateCustomFields(null, Map.of()));
    }

    @Test
    void numberInvalidThrows() {
        List<CollabTaskFieldDef> defs = List.of(def("amount", "number", 0, null));
        when(fieldPort.selectList(any())).thenReturn(defs);
        assertThrows(ServiceException.class, () -> service.validateCustomFields(null, Map.of("amount", "abc")));
    }

    @Test
    void selectOutOfOptionsThrows() {
        List<CollabTaskFieldDef> defs = List.of(def("level", "select", 0, "[\"A\",\"B\"]"));
        when(fieldPort.selectList(any())).thenReturn(defs);
        assertThrows(ServiceException.class, () -> service.validateCustomFields(null, Map.of("level", "C")));
    }

    @Test
    void validValuesSerialized() {
        List<CollabTaskFieldDef> defs = List.of(
                def("customer", "text", 1, null),
                def("amount", "number", 0, null),
                def("level", "select", 0, "[\"A\",\"B\"]"));
        when(fieldPort.selectList(any())).thenReturn(defs);
        String json = service.validateCustomFields(null, Map.of("customer", "甲方", "amount", "12.5", "level", "A"));
        assertTrue(json.contains("甲方"));
        assertTrue(json.contains("12.5"));
        assertTrue(json.contains("\"A\""));
    }

    @Test
    void optionalEmptySkipped() {
        List<CollabTaskFieldDef> defs = List.of(def("note", "text", 0, null));
        when(fieldPort.selectList(any())).thenReturn(defs);
        String json = service.validateCustomFields(null, Map.of("note", ""));
        assertEquals("{}", json);
    }
}
