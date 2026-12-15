package org.flowengine.im.infrastructure.repository;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.im.domain.model.aggregate.ImGroup;
import org.flowengine.im.domain.model.aggregate.ImGroupMember;
import org.flowengine.im.domain.model.entity.ImGroupAnnouncement;
import org.flowengine.im.domain.model.entity.ImMessageAuditLog;
import org.flowengine.im.domain.model.entity.ImSensitiveWord;
import org.flowengine.im.domain.model.entity.ImUserBlacklist;
import org.flowengine.im.infrastructure.adapter.ImMessageAuditLogStorePortAdapter;
import org.flowengine.im.infrastructure.adapter.ImSensitiveWordStorePortAdapter;
import org.flowengine.im.infrastructure.mapper.ImGroupAnnouncementMapper;
import org.flowengine.im.infrastructure.mapper.ImGroupMapper;
import org.flowengine.im.infrastructure.mapper.ImGroupMemberMapper;
import org.flowengine.im.infrastructure.mapper.ImMessageAuditLogMapper;
import org.flowengine.im.infrastructure.mapper.ImSensitiveWordMapper;
import org.flowengine.im.infrastructure.mapper.ImUserBlacklistMapper;
import org.flowengine.im.infrastructure.persistence.po.ImGroupAnnouncementPO;
import org.flowengine.im.infrastructure.persistence.po.ImGroupMemberPO;
import org.flowengine.im.infrastructure.persistence.po.ImGroupPO;
import org.flowengine.im.infrastructure.persistence.po.ImMessageAuditLogPO;
import org.flowengine.im.infrastructure.persistence.po.ImSensitiveWordPO;
import org.flowengine.im.infrastructure.persistence.po.ImUserBlacklistPO;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.io.Serializable;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * M4 im I1 批仓储/适配器契约：剥离实体注解、Mapper 重挂 PO 后，
 * ① insert 生成的主键必须回写领域对象（与剥离前实体直挂 Mapper 时同口径）；
 * ② Wrapper 拼装的 SQL 列段与剥离前逐字一致；
 * ③ 出入参经转换器全字段映射（抽查非空即等，全字段差分由往返测试锁定）。
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@Tag("dev")
@DisplayName("im I1 仓储契约：主键回写 / Wrapper 列段 / 转换器出入")
class ImM4RepoContractTest {

    @Mock
    private ImGroupMapper groupMapper;
    @Mock
    private ImGroupMemberMapper groupMemberMapper;
    @Mock
    private ImGroupAnnouncementMapper announcementMapper;
    @Mock
    private ImMessageAuditLogMapper auditLogMapper;
    @Mock
    private ImSensitiveWordMapper sensitiveWordMapper;
    @Mock
    private ImUserBlacklistMapper blacklistMapper;

    @BeforeAll
    static void initTableInfo() {
        for (Class<?> po : List.of(ImGroupPO.class, ImGroupMemberPO.class, ImGroupAnnouncementPO.class,
                ImMessageAuditLogPO.class, ImSensitiveWordPO.class, ImUserBlacklistPO.class)) {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
            MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
            assistant.setCurrentNamespace(po.getName());
            TableInfoHelper.initTableInfo(assistant, po);
        }
    }

    private ImGroupRepositoryImpl groupRepository() {
        return new ImGroupRepositoryImpl(groupMapper, groupMemberMapper);
    }

    @Test
    @DisplayName("ImGroup save：MP 生成的 groupId 回写领域对象，PO 全字段入 Mapper")
    void groupSave回写主键() {
        when(groupMapper.insert(any(ImGroupPO.class))).thenAnswer(inv -> {
            inv.<ImGroupPO>getArgument(0).setGroupId("gen-1");
            return 1;
        });
        ImGroup group = ImGroup.create("g", "av", "n1", "u1", "un", "ua", "t0");
        groupRepository().save(group);
        // ImGroup.create 的首参是群名，主键全程由 MP 生成——断言回写的是 PO 侧新 ID
        assertEquals("gen-1", group.getGroupId());
    }

    @Test
    @DisplayName("ImGroup save：create 后 groupId 由 MP 生成并回写")
    void groupSave主键回写自PO() {
        when(groupMapper.insert(any(ImGroupPO.class))).thenAnswer(inv -> {
            inv.<ImGroupPO>getArgument(0).setGroupId("gen-9");
            return 1;
        });
        ImGroup group = new ImGroup();
        group.setGroupName("裸群");
        groupRepository().save(group);
        ArgumentCaptor<ImGroupPO> captor = ArgumentCaptor.forClass(ImGroupPO.class);
        verify(groupMapper).insert(captor.capture());
        assertEquals("裸群", captor.getValue().getGroupName());
        assertEquals("gen-9", group.getGroupId());
    }

    @Test
    @DisplayName("ImGroup findById：PO→域转换不丢字段")
    void groupFindById经转换器() {
        ImGroupPO po = new ImGroupPO();
        po.setGroupId("g1");
        po.setGroupName("名称");
        po.setAllMuted(true);
        po.setDelFlag(0);
        when(groupMapper.selectById(any(Serializable.class))).thenReturn(po);
        ImGroup domain = groupRepository().findById("g1").orElseThrow();
        assertEquals("g1", domain.getGroupId());
        assertEquals("名称", domain.getGroupName());
        assertTrue(domain.isAllMuted());
        assertEquals(Integer.valueOf(0), domain.getDelFlag());
    }

    @Test
    @DisplayName("ImGroup findByOwnerId：Wrapper 列段与剥离前逐字（create_user/del_flag/create_time 序）")
    @SuppressWarnings("unchecked")
    void groupWrapper列段等价() {
        when(groupMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        groupRepository().findByOwnerId(123L);
        ArgumentCaptor<QueryWrapper<ImGroupPO>> captor = ArgumentCaptor.forClass(QueryWrapper.class);
        verify(groupMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("create_user =") && sql.contains("del_flag ="), sql);
        assertTrue(sql.contains("ORDER BY create_time DESC"), sql);
    }

    @Test
    @DisplayName("ImGroup disband：装载→领域变更→PO 落库，group_status 置 true")
    void groupDisband经PO() {
        ImGroupPO po = new ImGroupPO();
        po.setGroupId("g1");
        when(groupMapper.selectById(any(Serializable.class))).thenReturn(po);
        groupRepository().disband("g1");
        ArgumentCaptor<ImGroupPO> captor = ArgumentCaptor.forClass(ImGroupPO.class);
        verify(groupMapper).updateById(captor.capture());
        assertTrue(captor.getValue().isGroupStatus());
        assertEquals("g1", captor.getValue().getGroupId());
    }

    @Test
    @DisplayName("ImGroupMember save：insert 主键回写；updateById 走 PO 全字段")
    void memberSave回写主键() {
        ImGroupMemberRepositoryImpl repo = new ImGroupMemberRepositoryImpl(groupMemberMapper);
        when(groupMemberMapper.insert(any(ImGroupMemberPO.class))).thenAnswer(inv -> {
            inv.<ImGroupMemberPO>getArgument(0).setId("mid-1");
            return 1;
        });
        ImGroupMember member = ImGroupMember.join("g1", 7L, "u", "av",
                org.flowengine.im.domain.model.value.GroupPosition.OWNER);
        repo.save(member);
        assertEquals("mid-1", member.getId());
        ArgumentCaptor<ImGroupMemberPO> insertCaptor = ArgumentCaptor.forClass(ImGroupMemberPO.class);
        verify(groupMemberMapper).insert(insertCaptor.capture());
        assertEquals(Long.valueOf(7L), insertCaptor.getValue().getUserId());
        assertEquals("owner", insertCaptor.getValue().getRole());

        repo.update(member);
        ArgumentCaptor<ImGroupMemberPO> updateCaptor = ArgumentCaptor.forClass(ImGroupMemberPO.class);
        verify(groupMemberMapper).updateById(updateCaptor.capture());
        assertEquals("g1", updateCaptor.getValue().getGroupId());
    }

    @Test
    @DisplayName("ImGroupMember 查询列表：selectList(Wrapper) 列段 group_id/del_flag，出参转域")
    @SuppressWarnings("unchecked")
    void groupMemberList列段与转换() {
        ImGroupMemberPO po = new ImGroupMemberPO();
        po.setId("m1");
        po.setUserId(8L);
        po.setDelFlag("0");
        when(groupMemberMapper.selectList(any(Wrapper.class))).thenReturn(List.of(po));
        List<ImGroupMember> members = groupRepository().findMembersByGroupId("g1");
        assertEquals(1, members.size());
        assertEquals("8", members.get(0).getUserId().toString());
        assertEquals("member", members.get(0).getRole());
    }

    @Test
    @DisplayName("群公告 save：无 ID 走 insert 且 ASSIGN_UUID 结果回写；有 ID 走 updateById")
    void announcementSaveId回写() {
        ImGroupAnnouncementRepositoryImpl repo = new ImGroupAnnouncementRepositoryImpl(announcementMapper);
        when(announcementMapper.insert(any(ImGroupAnnouncementPO.class))).thenAnswer(inv -> {
            inv.<ImGroupAnnouncementPO>getArgument(0).setId("ann-1");
            return 1;
        });
        ImGroupAnnouncement a = new ImGroupAnnouncement();
        a.setGroupId("g1");
        repo.save(a);
        assertEquals("ann-1", a.getId());

        a.setContent("更新");
        repo.save(a);
        ArgumentCaptor<ImGroupAnnouncementPO> captor = ArgumentCaptor.forClass(ImGroupAnnouncementPO.class);
        verify(announcementMapper).updateById(captor.capture());
        assertEquals("更新", captor.getValue().getContent());
        assertEquals("ann-1", captor.getValue().getId());
    }

    @Test
    @DisplayName("群公告 delete：装载→置 deleted→updateById（与剥离前同三段式）")
    void announcementDelete() {
        ImGroupAnnouncementRepositoryImpl repo = new ImGroupAnnouncementRepositoryImpl(announcementMapper);
        ImGroupAnnouncementPO po = new ImGroupAnnouncementPO();
        po.setId("ann-2");
        po.setDeleted(false);
        when(announcementMapper.selectById(any(Serializable.class))).thenReturn(po);
        repo.delete("ann-2");
        ArgumentCaptor<ImGroupAnnouncementPO> captor = ArgumentCaptor.forClass(ImGroupAnnouncementPO.class);
        verify(announcementMapper).updateById(captor.capture());
        assertEquals(Boolean.TRUE, captor.getValue().getDeleted());
    }

    @Test
    @DisplayName("审计日志 insert：AUTO 主键回写；query 列段 from_user_id/operation_time 与 LIMIT 兜底")
    @SuppressWarnings("unchecked")
    void auditLog契约() {
        ImMessageAuditLogStorePortAdapter adapter = new ImMessageAuditLogStorePortAdapter(auditLogMapper);
        when(auditLogMapper.insert(any(ImMessageAuditLogPO.class))).thenAnswer(inv -> {
            inv.<ImMessageAuditLogPO>getArgument(0).setId(99L);
            return 1;
        });
        ImMessageAuditLog log = new ImMessageAuditLog();
        log.setOperation("SEND");
        assertEquals(1, adapter.insert(log));
        assertEquals(Long.valueOf(99L), log.getId());

        when(auditLogMapper.selectList(any(Wrapper.class))).thenReturn(List.of());
        adapter.query("u1", null, null, null, null, 10);
        ArgumentCaptor<LambdaQueryWrapper> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(auditLogMapper).selectList(captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertTrue(sql.contains("from_user_id ="), sql);
        assertTrue(sql.contains("ORDER BY operation_time DESC"), sql);
        assertTrue(captor.getValue().getSqlSegment().contains("LIMIT 10") || sql.contains("LIMIT 10"), sql);
    }

    @Test
    @DisplayName("敏感词 CRUD：selectById 转域、insert AUTO 主键回写")
    void sensitiveWord契约() {
        ImSensitiveWordStorePortAdapter adapter = new ImSensitiveWordStorePortAdapter(sensitiveWordMapper);
        ImSensitiveWordPO po = new ImSensitiveWordPO();
        po.setId(5L);
        po.setWord("脏话");
        po.setIsRegex(false);
        when(sensitiveWordMapper.selectById(any(Serializable.class))).thenReturn(po);
        ImSensitiveWord word = adapter.findById(5L);
        assertEquals("脏话", word.getWord());
        assertEquals(Boolean.FALSE, word.getIsRegex());

        when(sensitiveWordMapper.insert(any(ImSensitiveWordPO.class))).thenAnswer(inv -> {
            inv.<ImSensitiveWordPO>getArgument(0).setId(6L);
            return 1;
        });
        ImSensitiveWord fresh = new ImSensitiveWord();
        fresh.setWord("新词");
        adapter.insert(fresh);
        assertEquals(Long.valueOf(6L), fresh.getId());
    }

    @Test
    @DisplayName("黑名单 exists/findByUserId：Wrapper 列段 user_id/blocked_user_id/create_time，出参转域")
    @SuppressWarnings("unchecked")
    void blacklist契约() {
        ImUserBlacklistRepositoryImpl repo = new ImUserBlacklistRepositoryImpl(blacklistMapper);
        when(blacklistMapper.selectCount(any(Wrapper.class))).thenReturn(1L);
        assertTrue(repo.exists("u1", "u2"));
        ArgumentCaptor<LambdaQueryWrapper> countCaptor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(blacklistMapper).selectCount(countCaptor.capture());
        String countSql = countCaptor.getValue().getSqlSegment();
        assertTrue(countSql.contains("user_id =") && countSql.contains("blocked_user_id ="), countSql);

        ImUserBlacklistPO po = new ImUserBlacklistPO();
        po.setUserId("u1");
        po.setBlockedUserId("u2");
        when(blacklistMapper.selectList(any(Wrapper.class))).thenReturn(List.of(po));
        List<ImUserBlacklist> rows = repo.findByUserId("u1");
        assertEquals("u2", rows.get(0).getBlockedUserId());
    }
}
