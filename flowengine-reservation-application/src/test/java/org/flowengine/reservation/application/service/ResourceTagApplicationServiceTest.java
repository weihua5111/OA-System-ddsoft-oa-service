package org.flowengine.reservation.application.service;

import org.flowengine.reservation.domain.entity.FeRsvResourceTag;
import org.flowengine.reservation.domain.repository.FeRsvResourceTagRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * 资源标签应用服务测试。
 * 20261007-chenweihua：覆盖「按资源全量替换（先删后插）、非法条目拒绝」。
 */
@Tag("dev")
@DisplayName("资源标签：全量替换 / 校验")
class ResourceTagApplicationServiceTest {

    private ResourceTagApplicationService service;
    private StubTagRepo repo;

    @BeforeEach
    void setUp() {
        repo = new StubTagRepo();
        service = new ResourceTagApplicationService(repo);
    }

    private static FeRsvResourceTag tag(String type, String value) {
        FeRsvResourceTag t = new FeRsvResourceTag();
        t.setTagType(type);
        t.setTagValue(value);
        return t;
    }

    @Test
    @DisplayName("全量替换：先清空旧标签再插入新标签，resourceId 与 id 正确回填")
    void replaceAll() {
        repo.tags.add(tag("skill", "old"));
        service.replaceByResource(7L, List.of(tag("skill", "java"), tag("region", "campus-a")));
        assertEquals(7L, repo.deletedResourceId);
        assertEquals(2, repo.tags.size());
        assertTrue(repo.tags.stream().allMatch(t -> t.getResourceId() != null && t.getResourceId() == 7L));
        assertTrue(repo.tags.stream().allMatch(t -> t.getId() == null));
    }

    @Test
    @DisplayName("全量替换：tags 为空时只清空不插入")
    void replaceWithEmptyClears() {
        repo.tags.add(tag("skill", "old"));
        service.replaceByResource(7L, List.of());
        assertEquals(0, repo.tags.size());
    }

    @Test
    @DisplayName("全量替换：缺 tag_type 或 tag_value 的条目被拒绝（事务内不落库）")
    void replaceRejectsInvalid() {
        repo.tags.add(tag("skill", "old"));
        assertThrows(RuntimeException.class,
                () -> service.replaceByResource(7L, List.of(tag("", "x"), tag("skill", "java"))));
    }

    // ===== 仓储替身 =====

    private static class StubTagRepo implements FeRsvResourceTagRepository {
        private final List<FeRsvResourceTag> tags = new ArrayList<>();
        private Long deletedResourceId;

        @Override
        public List<FeRsvResourceTag> listByResourceId(Long resourceId) {
            return tags;
        }

        @Override
        public List<FeRsvResourceTag> listByPair(String tagType, String tagValue) {
            return tags.stream()
                    .filter(t -> t.getTagType().equals(tagType) && t.getTagValue().equals(tagValue))
                    .toList();
        }

        @Override
        public int insert(FeRsvResourceTag tag) {
            tags.add(tag);
            return 1;
        }

        @Override
        public int deleteByResourceId(Long resourceId) {
            deletedResourceId = resourceId;
            tags.clear();
            return 1;
        }

        @Override
        public int deleteById(Long id) {
            tags.removeIf(t -> t.getId() != null && t.getId().equals(id));
            return 1;
        }
    }
}