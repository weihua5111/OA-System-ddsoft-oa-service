package org.flowengine.im.infrastructure.persistence.po;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.metadata.TableFieldInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * M4 im I1 批 SQL 形态锁定：9 个承接 PO 的 MyBatis-Plus TableInfo（表名/主键列/主键
 * 生成策略/持久化列集与顺序）必须与剥离前直接挂 Mapper 的领域实体逐字一致。
 *
 * <p>快照值取自剥离前实体源码（HEAD 686fe1085 之后的 main d7b2ceaac）：
 * {@code @TableName}/{@code @TableId}/{@code @TableField(exist=false)} 逐字搬入 PO，
 * 非注解字段列名走驼峰转下划线。任何一侧改列名/加删字段/动 IdType，本测试先红。
 *
 * <p>exist=false 的瞬态字段（ImGroup 的 createUserName/createUserAvatar/deleted/members）
 * 不进 TableInfo 列集，与剥离前一致。列集快照为 {@code TableInfo.getFieldList()} 口径
 * （主键列不在其中，另经 keyColumn 断言单独锁住），全部列 = 主键列 + 该列集。
 */
@Tag("dev")
@DisplayName("im I1 九 PO TableInfo 与剥离前实体逐字一致")
class ImM4PoTableInfoParityTest {

    private static void init(Class<?> clazz) {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(clazz.getName());
        TableInfoHelper.initTableInfo(assistant, clazz);
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "ImGroupPO,im_group,group_id,ASSIGN_ID,group_name!group_avatar!group_num!create_user!create_time!group_status!app_list_json!apps!folder_id!folder_name!all_muted!start!tenant_id!del_flag",
            "ImGroupMemberPO,im_group_member,id,ASSIGN_ID,group_id!user_id!user_name!avatar!nickname!dept_id!dept_name!role!join_type!join_time!last_speak_time!speak_count!mute_end_time!is_in_group!is_read!last_read_message_id!unread_count!ext_data!del_flag!create_time!tenant_id",
            "ImGroupInvitePO,im_group_invite,id,ASSIGN_ID,group_id!token!inviter_id!inviter_name!expire_time!max_uses!used_count!create_time!tenant_id",
            "ImGroupAnnouncementPO,im_group_announcement,id,ASSIGN_UUID,group_id!content!publisher_id!publisher_name!publish_time!deleted",
            "ImGroupAnnouncementReadPO,im_group_announcement_read,id,ASSIGN_UUID,announcement_id!group_id!user_id!read_time!tenant_id",
            "ImMessageAuditLogPO,im_message_audit_log,id,AUTO,operation!msg_id!client_msg_id!session_id!from_user_id!from_username!to_user_id!to_username!content!content_type!chat_type!operation_time!ip_address!user_agent!status!error_message!extra_data",
            "ImMessageReportPO,im_message_report,id,ASSIGN_UUID,msg_id!session_id!reporter_id!target_user_id!reason!description!status!create_time!tenant_id",
            "ImSensitiveWordPO,im_sensitive_word,id,AUTO,category!word!is_regex!status!created_by!created_time!updated_by!updated_time!remark",
            "ImUserBlacklistPO,im_user_blacklist,id,ASSIGN_UUID,user_id!blocked_user_id!create_time!tenant_id",
    })
    void po表映射形态与剥离前实体逐字一致(String poName, String table, String keyColumn, String idType, String columns) throws Exception {
        Class<?> clazz = Class.forName("org.flowengine.im.infrastructure.persistence.po." + poName);
        init(clazz);
        TableInfo info = TableInfoHelper.getTableInfo(clazz);
        assertEquals(table, info.getTableName(), poName + " 表名漂移");
        assertEquals(keyColumn, info.getKeyColumn(), poName + " 主键列漂移");
        assertEquals(idType, info.getIdType().name(), poName + " 主键生成策略漂移");
        List<String> actual = info.getFieldList().stream()
                .map(TableFieldInfo::getColumn)
                .collect(Collectors.toList());
        assertEquals(List.of(columns.split("!")), actual, poName + " 持久化列集/顺序漂移");
    }
}
