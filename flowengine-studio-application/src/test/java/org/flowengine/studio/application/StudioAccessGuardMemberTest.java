package org.flowengine.studio.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.studio.domain.model.entity.StudioMember;
import org.flowengine.studio.domain.repository.StudioCollabRepository;
import org.flowengine.studio.domain.repository.StudioProjectRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** Studio 显式身份访问守卫：创建人、项目成员、管理员与无权用户的统一口径。 */
@Tag("local")
class StudioAccessGuardMemberTest {

    private StudioProjectRepository projectRepository;
    private StudioCollabRepository collabRepository;
    private StudioAccessGuard guard;

    @BeforeEach
    void setUp() {
        projectRepository = mock(StudioProjectRepository.class);
        collabRepository = mock(StudioCollabRepository.class);
        Map<Long, String> owners = new HashMap<>();
        owners.put(7L, "1001");
        when(projectRepository.selectOwnersByIds(List.of(7L))).thenReturn(owners);
        guard = new StudioAccessGuard(projectRepository, null, collabRepository);
    }

    @Test
    void ownerIsAllowed() {
        assertDoesNotThrow(() -> guard.assertAccessibleOwned(7L, 1001L, false));
    }

    @Test
    void activeMemberIsAllowed() {
        when(collabRepository.findMember("7", "1002")).thenReturn(member(0));

        assertDoesNotThrow(() -> guard.assertAccessibleOwned(7L, 1002L, false));
    }

    @Test
    void deletedMemberIsRejected() {
        when(collabRepository.findMember("7", "1002")).thenReturn(member(1));

        assertThrows(ServiceException.class, () -> guard.assertAccessibleOwned(7L, 1002L, false));
    }

    @Test
    void nonMemberIsRejectedUnlessAdmin() {
        assertThrows(ServiceException.class, () -> guard.assertAccessibleOwned(7L, 1002L, false));
        assertDoesNotThrow(() -> guard.assertAccessibleOwned(7L, 1002L, true));
    }

    private static StudioMember member(int delFlag) {
        StudioMember member = new StudioMember();
        member.setDelFlag(delFlag);
        return member;
    }
}