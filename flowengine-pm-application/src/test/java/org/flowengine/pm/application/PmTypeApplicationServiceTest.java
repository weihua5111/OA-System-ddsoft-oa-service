package org.flowengine.pm.application;

import org.flowengine.common.core.exception.ServiceException;
import org.flowengine.pm.domain.model.entity.PmProjectType;
import org.flowengine.pm.domain.repository.PmProjectTypeRepository;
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
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 项目类型模板应用服务行为锁定（M4 pm P1 剥离前置）：
 * 编码必填/长度门禁、乐观锁 409 双文案、发布 version+1、内置类型禁删。
 * 剥离 MP 注解后本测试原样复跑。
 */
@Tag("dev")
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PmTypeApplicationServiceTest extends PmApplicationTestSupport {

    @Mock
    private PmProjectTypeRepository typeRepository;

    @InjectMocks
    private PmTypeApplicationService service;

    private static PmProjectType existing(int version, String builtin) {
        PmProjectType t = new PmProjectType();
        t.setId(10L);
        t.setTypeCode("SW");
        t.setName("软件研发");
        t.setVersion(version);
        t.setIsBuiltin(builtin);
        return t;
    }

    @Test
    void insert_编码或名称空白拒绝() {
        PmProjectType entity = new PmProjectType();
        entity.setName("软件研发");
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertEquals("类型编码与名称不能为空", e.getMessage());
        verify(typeRepository, never()).insert(any());
    }

    @Test
    void insert_编码超过8字符拒绝() {
        PmProjectType entity = new PmProjectType();
        entity.setTypeCode("ABCDEFGHI");
        entity.setName("超长编码");
        ServiceException e = assertThrows(ServiceException.class, () -> service.insert(entity));
        assertEquals("类型编码最多 8 个字符", e.getMessage());
    }

    @Test
    void get_不存在时文案逐字不变() {
        when(typeRepository.selectById(10L)).thenReturn(null);
        ServiceException e = assertThrows(ServiceException.class, () -> service.get(10L));
        assertEquals("项目类型不存在或已被删除", e.getMessage());
    }

    @Test
    void update_版本冲突409文案() {
        when(typeRepository.selectById(10L)).thenReturn(existing(3, "0"));
        when(typeRepository.updateWithVersion(any(), eq(3))).thenReturn(0);
        PmProjectType cmd = new PmProjectType();
        cmd.setId(10L);
        cmd.setVersion(3);
        ServiceException e = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("类型已被其他人修改，请重新加载后再保存", e.getMessage());
        assertEquals(409, e.getCode());
    }

    @Test
    void update_未带版本号命中0行按不存在处理() {
        when(typeRepository.selectById(10L)).thenReturn(existing(3, "0"));
        when(typeRepository.updateWithVersion(any(), eq(null))).thenReturn(0);
        PmProjectType cmd = new PmProjectType();
        cmd.setId(10L);
        ServiceException e = assertThrows(ServiceException.class, () -> service.update(cmd));
        assertEquals("项目类型不存在或已被删除", e.getMessage());
    }

    @Test
    void publish_冲突409文案与成功版本加一() {
        when(typeRepository.selectById(10L)).thenReturn(existing(3, "0"));
        when(typeRepository.updateWithVersion(any(), eq(3))).thenReturn(0);
        ServiceException e = assertThrows(ServiceException.class, () -> service.publish(10L));
        assertEquals("类型已被其他人修改，请刷新后重试", e.getMessage());
        assertEquals(409, e.getCode());

        when(typeRepository.updateWithVersion(any(), eq(3))).thenReturn(1);
        assertEquals(4, service.publish(10L));
    }

    @Test
    void delete_内置类型禁删且文案带名称() {
        when(typeRepository.selectByIds(List.of(10L))).thenReturn(List.of(existing(3, "1")));
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete(List.of(10L)));
        assertEquals("内置类型不可删除：软件研发", e.getMessage());
        verify(typeRepository, never()).deleteByIds(any());
    }

    @Test
    void delete_空清单拒绝() {
        ServiceException e = assertThrows(ServiceException.class, () -> service.delete(List.of()));
        assertEquals("请选择要删除的类型", e.getMessage());
    }
}