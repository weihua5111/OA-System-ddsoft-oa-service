package org.flowengine.system.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.flowengine.common.core.domain.model.LoginUser;
import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.common.satoken.utils.LoginHelper;
import org.flowengine.common.tenant.helper.TenantHelper;
import org.flowengine.system.domain.SysOntologyDefinition;
import org.flowengine.system.mapper.SysOntologyDefinitionMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.MockedStatic;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** D1-01 本体注册：类型/编码/SemVer 校验、版本不可覆盖、激活切换。 */
@ExtendWith(MockitoExtension.class)
@Tag("dev")
@Tag("local")
class OntologyRegistryActionServiceTest {
    @Mock SysOntologyDefinitionMapper mapper;

    private OntologyRegistryActionService service() { return new OntologyRegistryActionService(mapper, new ObjectMapper()); }

    private LoginUser user(String... perms) {
        LoginUser u = new LoginUser();
        u.setUserId(1L); u.setTenantId("000000"); u.setMenuPermission(Set.of(perms));
        return u;
    }

    private Map<String, Object> glossary() {
        return Map.of("term", "TravelPolicy", "version", "1.0.0", "display_name", "差旅制度", "definition", "口径定义", "owner", "finance");
    }

    @Test
    void registerShouldValidateKindCodeSemverAndDuplicateVersion() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            assertTrue(assertThrows(ServiceException.class, () -> service().register("BAD", "TravelPolicy", "1.0.0", glossary()))
                .getMessage().contains("ONTOLOGY_KIND_INVALID"));
            assertTrue(assertThrows(ServiceException.class, () -> service().register("GLOSSARY", "TravelPolicy", "v1", glossary()))
                .getMessage().contains("ONTOLOGY_VERSION_INVALID"));
            when(mapper.selectCount(any())).thenReturn(1L);
            assertTrue(assertThrows(ServiceException.class, () -> service().register("GLOSSARY", "TravelPolicy", "1.0.0", glossary()))
                .getMessage().contains("ONTOLOGY_VERSION_EXISTS"));
        }
    }

    @Test
    void registerValidAndActivateShouldDeprecatePreviousActiveVersion() {
        try (MockedStatic<LoginHelper> login = mockStatic(LoginHelper.class);
             MockedStatic<TenantHelper> tenant = mockStatic(TenantHelper.class)) {
            login.when(LoginHelper::getLoginUser).thenReturn(user("system:config:edit"));
            login.when(() -> LoginHelper.isSuperAdmin(1L)).thenReturn(false);
            tenant.when(TenantHelper::getTenantId).thenReturn("000000");
            when(mapper.selectCount(any())).thenReturn(0L);
            Map<String, Object> out = service().register("GLOSSARY", "TravelPolicy", "1.0.0", glossary());
            assertEquals("DRAFT", out.get("status"));
            verify(mapper).insert(any(SysOntologyDefinition.class));

            SysOntologyDefinition target = def(2L, "DRAFT");
            target.setSchemaJson("{\"term\":\"TravelPolicy\",\"version\":\"1.0.0\",\"display_name\":\"差旅制度\"}");
            SysOntologyDefinition old = def(1L, "ACTIVE");
            when(mapper.selectOne(any())).thenReturn(target);
            when(mapper.selectList(any())).thenReturn(List.of(old));
            Map<String, Object> act = service().activate("GLOSSARY", "TravelPolicy", "1.0.0");
            assertEquals("ACTIVE", act.get("status"));
            assertEquals("DEPRECATED", old.getStatus());
            verify(mapper).updateById(old);
        }
    }

    private SysOntologyDefinition def(Long id, String status) {
        SysOntologyDefinition d = new SysOntologyDefinition();
        ReflectionTestUtils.setField(d, "definitionId", id);
        d.setTenantId("000000"); d.setKind("GLOSSARY"); d.setCode("TravelPolicy"); d.setVersion("1.0.0");
        d.setDisplayName("差旅制度"); d.setStatus(status); d.setSchemaJson("{}"); d.setChecksum("x");
        return d;
    }
}
