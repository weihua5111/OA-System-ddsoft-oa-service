package org.flowengine.filemanager.application.filemanager.preview;

import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestTemplate;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * kkFileView 预览来源白名单契约：只允许本地路径或显式配置的主机。
 */
class KkFileViewSourceGuardTest {

    private static KkFileViewService service(KkFileViewProperties properties) {
        return new KkFileViewService(properties, new RestTemplate());
    }

    @Test
    void localPathAllowedByDefault() {
        assertTrue(service(new KkFileViewProperties()).isAllowedSource("/opt/oa/files/report.pdf"));
    }

    @Test
    void urlRejectedWhenHostWhitelistEmpty() {
        assertFalse(service(new KkFileViewProperties()).isAllowedSource("https://files.example.com/a.pdf"));
    }

    @Test
    void onlyWhitelistedHttpHostAllowed() {
        KkFileViewProperties properties = new KkFileViewProperties();
        properties.setAllowedHosts(List.of("files.example.com"));

        assertTrue(service(properties).isAllowedSource("https://files.example.com/a.pdf"));
        assertFalse(service(properties).isAllowedSource("https://attacker.example.com/a.pdf"));
        assertFalse(service(properties).isAllowedSource("file:///etc/passwd"));
    }

    @Test
    void internalHostRequiresExplicitOptIn() {
        KkFileViewProperties properties = new KkFileViewProperties();
        properties.setAllowedHosts(List.of("10.0.0.5"));
        assertFalse(service(properties).isAllowedSource("http://10.0.0.5/a.pdf"));

        properties.setAllowInternalHosts(true);
        assertTrue(service(properties).isAllowedSource("http://10.0.0.5/a.pdf"));
    }

    @Test
    void localRootRestrictionApplies() {
        KkFileViewProperties properties = new KkFileViewProperties();
        String root = Path.of(System.getProperty("java.io.tmpdir"), "oa-preview").toString();
        properties.setAllowedLocalRoots(List.of(root));

        assertTrue(service(properties).isAllowedSource(Path.of(root, "a.pdf").toString()));
        assertFalse(service(properties).isAllowedSource("/etc/passwd"));
    }
}
