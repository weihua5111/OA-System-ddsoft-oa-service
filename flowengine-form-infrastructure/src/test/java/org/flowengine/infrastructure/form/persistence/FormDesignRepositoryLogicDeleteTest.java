package org.flowengine.infrastructure.form.persistence;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.flowengine.domain.model.form.aggregate.FormDesign;
import org.flowengine.domain.model.form.repository.FormDesignContentRepository;
import org.flowengine.domain.model.form.repository.FormDesignGroupRepository;
import org.flowengine.domain.model.form.repository.FormFieldVersionRepository;
import org.flowengine.domain.model.form.repository.FormWarningRepository;
import org.flowengine.infrastructure.form.mapper.FormDataReportMapper;
import org.flowengine.infrastructure.form.mapper.FormDesignMapper;
import org.flowengine.infrastructure.form.mapper.FormFollowMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * 回归（D1-03-02）：form.design.delete（FormDesignApplicationService.deleteDesign → repository.save(delFlag=1)）
 * 返回 SUCCESS 但库里 form_design.del_flag 仍为 0。
 *
 * <p>根因：FormDesignPO.delFlag 标注了 @TableLogic，MyBatis-Plus 的 updateById 既不会把逻辑删除列放进 SET，
 * 又会在 WHERE 追加 del_flag=0，save(delFlag=1) 静默更新 0 行。
 * 修复：delFlag=1 时改用显式 LambdaUpdateWrapper 写 del_flag=1（并带 updateBy/updateTime）。
 */
@Tag("dev")
@Tag("local")
@DisplayName("表单设计逻辑删除落库契约")
class FormDesignRepositoryLogicDeleteTest {

    /** LambdaUpdateWrapper 需要 FormDesignPO 的 TableInfo/lambda 缓存（单测无 MyBatis 启动流程，需手工灌一次）。 */
    @BeforeAll
    static void initTableInfo() {
        MybatisConfiguration configuration = new MybatisConfiguration();
        configuration.setMapUnderscoreToCamelCase(true);
        GlobalConfigUtils.setGlobalConfig(configuration, GlobalConfigUtils.defaults());
        MapperBuilderAssistant assistant = new MapperBuilderAssistant(configuration, "");
        assistant.setCurrentNamespace(FormDesignPO.class.getName());
        TableInfoHelper.initTableInfo(assistant, FormDesignPO.class);
    }

    @Test
    void saveWithDelFlagOneMustExplicitlyWriteDelFlagInsteadOfUpdateById() {
        FormDesignMapper mapper = mock(FormDesignMapper.class);
        FormDesignRepositoryImpl repo = new FormDesignRepositoryImpl(
            mapper,
            mock(FormFollowMapper.class),
            mock(FormDataReportMapper.class),
            mock(FormDesignContentRepository.class),
            mock(FormDesignGroupRepository.class),
            mock(FormFieldVersionRepository.class),
            mock(FormWarningRepository.class));

        FormDesign form = new FormDesign();
        form.setFormId(7);
        form.setDelFlag(1);
        form.setUpdateBy("u1");
        LocalDateTime now = LocalDateTime.of(2026, 12, 25, 10, 0, 0);
        form.setUpdateTime(now);

        repo.save(form);

        // @TableLogic + updateById 写不进 del_flag=1，必须改走显式 UpdateWrapper
        verify(mapper, never()).updateById(any(FormDesignPO.class));
        @SuppressWarnings("unchecked")
        ArgumentCaptor<LambdaUpdateWrapper<FormDesignPO>> cap =
            ArgumentCaptor.forClass(LambdaUpdateWrapper.class);
        verify(mapper).update(isNull(), cap.capture());

        LambdaUpdateWrapper<FormDesignPO> wrapper = cap.getValue();
        String setSql = wrapper.getSqlSet();
        assertTrue(setSql.contains("del_flag"), "显式更新必须 SET del_flag: " + setSql);
        assertTrue(setSql.contains("update_by"), "显式更新必须带 update_by: " + setSql);
        assertTrue(setSql.contains("update_time"), "显式更新必须带 update_time: " + setSql);
        long oneBindings = wrapper.getParamNameValuePairs().values().stream()
            .filter(v -> Integer.valueOf(1).equals(v)).count();
        assertEquals(1L, oneBindings, "del_flag 必须绑定为 1");
        // 主键条件保留，按 form_id 定位待删行
        String whereSql = wrapper.getExpression() == null ? "" : wrapper.getSqlSegment();
        assertTrue(whereSql.contains("form_id"), "必须按 form_id 定位: " + whereSql);
    }

    /**
     * 普通更新（delFlag 非 1，如保存/发布）语义保持不变，仍走 updateById。
     */
    @Test
    void saveWithNormalDelFlagStillUsesUpdateById() {
        FormDesignMapper mapper = mock(FormDesignMapper.class);
        FormDesignRepositoryImpl repo = new FormDesignRepositoryImpl(
            mapper,
            mock(FormFollowMapper.class),
            mock(FormDataReportMapper.class),
            mock(FormDesignContentRepository.class),
            mock(FormDesignGroupRepository.class),
            mock(FormFieldVersionRepository.class),
            mock(FormWarningRepository.class));

        FormDesign form = new FormDesign();
        form.setFormId(7);
        form.setDelFlag(0);
        form.setFormName("请假单");
        repo.save(form);

        verify(mapper).updateById(any(FormDesignPO.class));
        verify(mapper, never()).update(isNull(), any());
    }
}
