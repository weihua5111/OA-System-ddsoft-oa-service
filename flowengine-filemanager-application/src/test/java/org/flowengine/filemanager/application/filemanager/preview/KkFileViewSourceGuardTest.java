package org.flowengine.filemanager.application.filemanager.preview;

import org.flowengine.filemanager.application.filemanager.config.KkFileViewProperties;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * kkFileView 预览来源白名单契约：只允许本地路径或显式配置的主机。
 * <p>
 * 20261219-chenweihua：补 @Tag("local")——此前无标签，被 surefire 的
 * {@code <groups>local,dev</groups>} 整类过滤，这个测试从来没有真正执行过。
 */
@Tag("local")
class KkFileViewSourceGuardTest {

    private static KkFileViewService service(KkFileViewProperties properties) {
        return new KkFileViewService(properties);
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
        // 20261219-chenweihua：本用例只验证白名单，不验证内网地址拦截（那由
        // internalHostRequiresExplicitOptIn 覆盖）。内网判定要走 DNS，
        // 解析失败时按拒绝处理，会让白名单断言随机器网络状况时过时不过，这里显式放开。
        properties.setAllowInternalHosts(true);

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
