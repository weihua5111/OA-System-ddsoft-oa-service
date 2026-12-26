package org.flowengine.web.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Map;
import org.flowengine.system.service.D3DesktopSyncActionPort;
import org.flowengine.system.service.D3OfficeDocumentActionPort;
import org.flowengine.system.service.D3QueryDefinitionActionPort;
import org.flowengine.system.service.D3StudioAiGenActionPort;
import org.flowengine.system.service.D3StudioProjectActionPort;
import org.flowengine.system.service.D3TeableAppActionPort;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;

/** D3 治理片 B 执行扩展：12 码 supports、save 默认值、act 动作白名单与委派。 */
@Tag("local")
class D3SliceBActionExtensionTest {

    private final D3StudioProjectActionPort studioProject = mock(D3StudioProjectActionPort.class);
    private final D3StudioAiGenActionPort studioAiGen = mock(D3StudioAiGenActionPort.class);
    private final D3TeableAppActionPort teableApp = mock(D3TeableAppActionPort.class);
    private final D3QueryDefinitionActionPort queryDefinition = mock(D3QueryDefinitionActionPort.class);
    private final D3OfficeDocumentActionPort officeDocument = mock(D3OfficeDocumentActionPort.class);
    private final D3DesktopSyncActionPort desktopSync = mock(D3DesktopSyncActionPort.class);

    private static <T> ObjectProvider<T> provider(T target) {
        return new ObjectProvider<T>() {
            @Override
            public T getIfAvailable() {
                return target;
            }
        };
    }

    private D3SliceBActionExtension extension() {
        return new D3SliceBActionExtension(provider(studioProject), provider(studioAiGen), provider(teableApp),
                provider(queryDefinition), provider(officeDocument), provider(desktopSync));
    }

    @Test
    void supportsAllTwelveContractCodesOnly() {
        D3SliceBActionExtension ext = extension();
        for (String code : new String[]{"d30501.save", "d30501.act", "d30502.save", "d30502.act",
                "d30601.save", "d30601.act", "d30701.save", "d30701.act",
                "d30801.save", "d30801.act", "d30901.save", "d30901.act"}) {
            assertTrue(ext.supports(code), code);
        }
        assertFalse(ext.supports("d30101.save"));
        assertFalse(ext.supports(null));
        assertThrows(IllegalArgumentException.class, () -> ext.execute("unknown.code", Map.of(), "t1", 1L));
    }

    @Test
    void saveDefaultsPayloadAndAiOriginated() {
        when(studioProject.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("id", 1));
        when(studioAiGen.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("id", 2));
        when(teableApp.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("id", 3));
        when(queryDefinition.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("id", 4));
        when(officeDocument.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("id", 5));
        when(desktopSync.save(anyString(), anyString(), anyString(), anyBoolean())).thenReturn(Map.of("id", 6));

        extension().execute("d30501.save", Map.of("bizKey", "K1", "requestKey", "rk1"), "t1", 1L);
        verify(studioProject).save("K1", "{}", "rk1", true);
        extension().execute("d30502.save", Map.of("bizKey", "K2", "aiOriginated", false), "t1", 1L);
        verify(studioAiGen).save(org.mockito.ArgumentMatchers.eq("K2"),
                org.mockito.ArgumentMatchers.eq("{}"), anyString(), org.mockito.ArgumentMatchers.eq(false));
        extension().execute("d30601.save", Map.of("bizKey", "K3"), "t1", 1L);
        verify(teableApp).save(org.mockito.ArgumentMatchers.eq("K3"),
                org.mockito.ArgumentMatchers.eq("{}"), anyString(), org.mockito.ArgumentMatchers.eq(true));
        extension().execute("d30701.save", Map.of("bizKey", "K4"), "t1", 1L);
        verify(queryDefinition).save(org.mockito.ArgumentMatchers.eq("K4"),
                org.mockito.ArgumentMatchers.eq("{}"), anyString(), org.mockito.ArgumentMatchers.eq(true));
        extension().execute("d30801.save", Map.of("bizKey", "K5"), "t1", 1L);
        verify(officeDocument).save(org.mockito.ArgumentMatchers.eq("K5"),
                org.mockito.ArgumentMatchers.eq("{}"), anyString(), org.mockito.ArgumentMatchers.eq(true));
        extension().execute("d30901.save", Map.of("bizKey", "K6"), "t1", 1L);
        verify(desktopSync).save(org.mockito.ArgumentMatchers.eq("K6"),
                org.mockito.ArgumentMatchers.eq("{}"), anyString(), org.mockito.ArgumentMatchers.eq(true));

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30501.save", Map.of("bizKey", " "), "t1", 1L));
    }

    @Test
    void actDefaultsAndAllowedActionsPerDomain() {
        when(studioProject.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(studioAiGen.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(teableApp.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(queryDefinition.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(officeDocument.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));
        when(desktopSync.act(any(), anyString(), anyString())).thenReturn(Map.of("ok", true));

        extension().execute("d30501.act", Map.of("id", 1), "t1", 1L);
        verify(studioProject).act(1L, "rollback", "{}");
        extension().execute("d30502.act", Map.of("id", 2), "t1", 1L);
        verify(studioAiGen).act(2L, "apply", "{}");
        extension().execute("d30601.act", Map.of("id", 3, "action", "addRecord"), "t1", 1L);
        verify(teableApp).act(3L, "addRecord", "{}");
        extension().execute("d30701.act", Map.of("id", 4), "t1", 1L);
        verify(queryDefinition).act(4L, "execute", "{}");
        extension().execute("d30801.act", Map.of("id", 5), "t1", 1L);
        verify(officeDocument).act(5L, "callback", "{}");
        extension().execute("d30901.act", Map.of("id", 6), "t1", 1L);
        verify(desktopSync).act(6L, "sync", "{}");
        extension().execute("d30901.act", Map.of("id", 7, "action", "degrade", "payloadJson", "{\"k\":1}"), "t1", 1L);
        verify(desktopSync).act(7L, "degrade", "{\"k\":1}");

        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30501.act", Map.of("id", 8, "action", "apply"), "t1", 1L));
        assertThrows(IllegalArgumentException.class,
                () -> extension().execute("d30501.act", Map.of(), "t1", 1L));
    }
}
