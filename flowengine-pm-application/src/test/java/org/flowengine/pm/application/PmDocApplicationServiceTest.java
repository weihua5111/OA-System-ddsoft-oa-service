package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.application.support.PmRecycleRecorder;
import org.flowengine.pm.domain.model.entity.PmDocDir;
import org.flowengine.pm.domain.repository.PmDocDirRepository;
import org.flowengine.pm.domain.repository.PmDocVersionRepository;
import org.flowengine.pm.domain.repository.PmDocumentRepository;
import org.flowengine.pm.domain.repository.PmMilestoneRepository;
import org.flowengine.pm.domain.repository.PmTaskRepository;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 文档库应用服务行为锁定（M4 pm P1 剥离前置）：
 * 目录必填/长度/上级归属门禁、删除清单必填、目录不存在文案。
 * 剥离 MP 注解后本测试原样复跑。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmDocApplicationServiceTest extends PmApplicationTestSupport {

    @Mock
    private PmDocDirRepository dirRepository;
    @Mock
    private PmDocumentRepository documentRepository;
    @Mock
    private PmDocVersionRepository docVersionRepository;
    @Mock
    private PmTaskRepository taskRepository;
    @Mock
    private PmMilestoneRepository milestoneRepository;
    @Mock
    private PmRecycleRecorder recycleRecorder;

    @InjectMocks
    private PmDocApplicationService service;

    private static PmDocDir dir(String name) {
        PmDocDir d = new PmDocDir();
        d.setProjectId(PROJECT_ID);
        d.setName(name);
        return d;
    }

    @Test
    void dirTree_projectId缺失拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.dirTree(null));
        assertEquals("projectId 不能为空", e.getMessage());
    }

    @Test
    void insertDir_projectId缺失拒绝() {
        PmDocDir d = dir("交付物");
        d.setProjectId(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.insertDir(d));
        assertEquals("projectId 不能为空", e.getMessage());
        verify(dirRepository, never()).insert(any());
    }

    @Test
    void insertDir_名称空白拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.insertDir(dir(" ")));
        assertEquals("目录名称不能为空", e.getMessage());
    }

    @Test
    void insertDir_名称超长拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.insertDir(dir("长".repeat(101))));
        assertEquals("目录名称最多 100 个字符", e.getMessage());
    }

    @Test
    void insertDir_上级目录不属于该项目拒绝() {
        PmDocDir d = dir("子目录");
        d.setParentId(999L);
        when(dirRepository.selectByProjectId(PROJECT_ID)).thenReturn(List.of());
        ServiceException e = assertThrows(ServiceException.class, () -> service.insertDir(d));
        assertEquals("上级目录不存在或不属于该项目", e.getMessage());
    }

    @Test
    void updateDir_ID缺失拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.updateDir(dir("改名")));
        assertEquals("ID不能为空", e.getMessage());
    }

    @Test
    void updateDir_目录不存在时文案逐字不变() {
        PmDocDir d = dir("改名");
        d.setId(40L);
        when(dirRepository.selectById(40L)).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.updateDir(d));
        assertEquals("目录不存在或已被删除", e.getMessage());
    }

    @Test
    void deleteDir_空清单拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.deleteDir(List.of()));
        assertEquals("请选择要删除的目录", e.getMessage());
    }

    @Test
    void delete_空清单拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete(List.of()));
        assertEquals("请选择要删除的文档", e.getMessage());
    }
}