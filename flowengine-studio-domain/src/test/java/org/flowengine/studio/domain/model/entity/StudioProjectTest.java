package org.flowengine.studio.domain.model.entity;

import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * 项目实体的建项校验规则测试。
 *
 * <p>规则原先在 StudioProjectApplicationService.validate 私有方法里，
 * 收进实体后由本测试锁住搬迁前后行为逐字一致——包括异常文案与抛出顺序，
 * 因为前端可能按文案提示，改字等于改对外表现。
 */
@Tag("dev")
class StudioProjectTest {

    private StudioProject project() {
        return new StudioProject().setProjectName("官网改版");
    }

    // ---------- 名称校验 ----------

    @Test
    void 名称齐备时通过() {
        assertDoesNotThrow(() -> project().validateForCreate());
    }

    @Test
    void 名称为空或空白均拒绝且文案一致() {
        for (String bad : new String[]{null, "", "   "}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> project().setProjectName(bad).validateForCreate());
            assertEquals("项目名称不能为空", ex.getMessage());
        }
    }

    @Test
    void 名称恰好二百字符通过() {
        assertDoesNotThrow(() -> project().setProjectName("名".repeat(200)).validateForCreate());
    }

    @Test
    void 名称二百零一字符拒绝且文案一致() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> project().setProjectName("名".repeat(201)).validateForCreate());
        assertEquals("项目名称不能超过 200 个字符", ex.getMessage());
    }

    // ---------- projectType 缺省与准入 ----------

    @Test
    void 类型为空或空白按design落库() {
        for (String blank : new String[]{null, "", "   "}) {
            StudioProject entity = project().setProjectType(blank);
            entity.validateForCreate();
            assertEquals("design", entity.getProjectType());
        }
    }

    @Test
    void 类型为design时原样通过() {
        StudioProject entity = project().setProjectType("design");
        assertDoesNotThrow(entity::validateForCreate);
        assertEquals("design", entity.getProjectType());
    }

    @Test
    void 旧三形态与未知类型一律拒绝且文案一致() {
        for (String bad : new String[]{"prototype", "whiteboard", "DESIGN", " design", "design "}) {
            ServiceException ex = assertThrows(ServiceException.class,
                    () -> project().setProjectType(bad).validateForCreate());
            assertEquals("项目类型只能是 design（设计 / 原型 / 白板已融合为一个工具）", ex.getMessage());
        }
    }

    // ---------- 校验顺序与副作用边界 ----------

    @Test
    void 名称非法时先抛名称错误且不落缺省类型() {
        // 原实现先校验名称再补类型缺省：名称非法时 projectType 必须保持原样（null），
        // 不能被顺手写成 design —— 抛出顺序与副作用范围都属于对外行为。
        StudioProject entity = project().setProjectName("").setProjectType("prototype");
        ServiceException ex = assertThrows(ServiceException.class, entity::validateForCreate);
        assertEquals("项目名称不能为空", ex.getMessage());
        assertEquals("prototype", entity.getProjectType());

        StudioProject blankType = project().setProjectName(null);
        assertThrows(ServiceException.class, blankType::validateForCreate);
        assertNull(blankType.getProjectType());
    }

    @Test
    void 名称超长时先于类型准入抛出() {
        ServiceException ex = assertThrows(ServiceException.class,
                () -> project().setProjectName("名".repeat(201)).setProjectType("prototype").validateForCreate());
        assertEquals("项目名称不能超过 200 个字符", ex.getMessage());
    }
}