package org.flowengine.partner.domain.entity;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 20261115-chenweihua：伙伴主档对外 JSON 形状测试（契约 00 卷 / 附录 A.0）。
 *
 * <p>三条铁律在这里钉住：
 * <ol>
 *   <li><b>ID 字符串</b>——雪花 id 超出 JS 安全整数，Long 必须序列化成字符串
 *       （ToStringSerializer），否则前端末位精度丢失，按 id 操作全部打偏；</li>
 *   <li><b>JSON text 列对外是数组</b>——roles/tagIds/categoryIds 落库是 text，
 *       出参必须经 JsonTextSerializer 还原成数组，否则前端 roles.map() 直接抛错；</li>
 *   <li><b>审计列不出 DTO</b>——del_flag/tenant_id/create_by 等 @JsonIgnore，
 *       泄漏等于把内部维护字段交给客户端。</li>
 * </ol>
 *
 * <p>必须用 Jackson 3（tools.jackson）：Spring Boot 4.x 的 HTTP 响应走 Jackson 3，
 * 用 Jackson 2 的 ObjectMapper 测会得出与线上不一致的结论。
 *
 * <p>null 入参不在本测试范围：三个 JSON 列 DDL 均 NOT NULL DEFAULT '[]'，
 * 服务层写入也恒为 "[]" 起步，库里不存在 null 可达路径。
 */
@Tag("dev")
@Tag("local")
@DisplayName("伙伴主档对外 JSON 形状")
class FePartnerDtoShapeTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    @DisplayName("id/ownerId/deptId 序列化为字符串，保住雪花精度")
    void id是字符串() {
        FePartner entity = new FePartner();
        entity.setId(2121901374195093505L);
        entity.setOwnerId(7001L);
        entity.setDeptId(3001L);

        JsonNode node = JSON.readTree(JSON.writeValueAsString(entity));
        assertTrue(node.get("id").isTextual(), "id 必须是字符串");
        assertEquals("2121901374195093505", node.get("id").asText());
        assertTrue(node.get("ownerId").isTextual(), "ownerId 必须是字符串");
        assertTrue(node.get("deptId").isTextual(), "deptId 必须是字符串");
    }

    @Test
    @DisplayName("roles/tagIds/categoryIds 对外是真数组而不是 JSON 文本字符串")
    void json列对外是数组() {
        FePartner entity = new FePartner();
        entity.setRoles("[{\"type\":\"supplier\",\"grade\":\"A\",\"status\":\"active\"}]");
        entity.setTagIds("[]");
        entity.setCategoryIds("[\"101\",\"102\"]");

        JsonNode node = JSON.readTree(JSON.writeValueAsString(entity));
        assertTrue(node.get("roles").isArray(), "roles 必须是数组");
        assertEquals("supplier", node.get("roles").get(0).get("type").asText());
        assertEquals("A", node.get("roles").get(0).get("grade").asText());
        assertTrue(node.get("tagIds").isArray(), "tagIds 必须是数组");
        assertEquals(0, node.get("tagIds").size());
        assertTrue(node.get("categoryIds").isArray(), "categoryIds 必须是数组");
        assertEquals(2, node.get("categoryIds").size());
    }

    @Test
    @DisplayName("空白 JSON 文本按空数组输出，前端 forEach 不抛错")
    void 空白文本输出空数组() {
        FePartner entity = new FePartner();
        entity.setRoles("");
        entity.setTagIds("   ");
        entity.setCategoryIds("[]");

        JsonNode node = JSON.readTree(JSON.writeValueAsString(entity));
        assertTrue(node.get("roles").isArray());
        assertEquals(0, node.get("roles").size());
        assertTrue(node.get("tagIds").isArray());
        assertEquals(0, node.get("tagIds").size());
    }

    @Test
    @DisplayName("审计列与逻辑删除位不出现在对外 JSON")
    void 审计列不出DTO() {
        FePartner entity = new FePartner();
        entity.setId(1L);
        entity.setDelFlag("0");
        entity.setTenantId("000000");
        entity.setCreateBy("admin");
        entity.setCreateTime(LocalDateTime.of(2026, 11, 15, 10, 0));
        entity.setUpdateBy("admin");
        entity.setUpdateTime(LocalDateTime.of(2026, 11, 15, 10, 0));

        JsonNode node = JSON.readTree(JSON.writeValueAsString(entity));
        assertFalse(node.has("delFlag"), "del_flag 不出 DTO");
        assertFalse(node.has("tenantId"), "tenant_id 不出 DTO");
        assertFalse(node.has("createBy"), "create_by 不出 DTO");
        assertFalse(node.has("createTime"), "create_time 不出 DTO");
        assertFalse(node.has("updateBy"), "update_by 不出 DTO");
        assertFalse(node.has("updateTime"), "update_time 不出 DTO");
    }
}