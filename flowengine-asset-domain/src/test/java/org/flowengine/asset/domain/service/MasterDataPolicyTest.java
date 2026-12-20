package org.flowengine.asset.domain.service;

import org.flowengine.asset.domain.model.entity.AssetCategory;
import org.flowengine.asset.domain.model.entity.AssetLocation;
import org.flowengine.common.core.exception.ServiceException;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@Tag("dev")
class MasterDataPolicyTest {

    @Test
    void onlyLeafCategoryCanHoldCards() {
        AssetCategory category = new AssetCategory();
        category.setCategoryName("办公设备");
        category.setIsLeaf("0");
        assertThrows(ServiceException.class, () -> CategoryPolicy.assertLeaf(category));
        category.setIsLeaf("1");
        CategoryPolicy.assertLeaf(category);
    }

    @Test
    void referencedCategoryAndLocationCannotBeDisabled() {
        AssetCategory category = new AssetCategory();
        category.setCategoryName("打印机");
        assertThrows(ServiceException.class, () -> CategoryPolicy.assertCanDisable(category, 3));
        CategoryPolicy.assertCanDisable(category, 0);

        AssetLocation location = new AssetLocation();
        location.setLocationName("3 楼东侧");
        assertThrows(ServiceException.class, () -> LocationPolicy.assertCanDisable(location, 2));
        assertEquals("1", LocationPolicy.assertCanDisable(location, 0));
    }

    @Test
    void nodeWithChildrenCannotBeRemoved() {
        assertThrows(ServiceException.class, () -> CategoryPolicy.assertCanRemove(1, 0));
        assertThrows(ServiceException.class, () -> LocationPolicy.assertCanRemove(1, 0));
        CategoryPolicy.assertCanRemove(0, 0);
        LocationPolicy.assertCanRemove(0, 0);
    }

    @Test
    void invalidStatusIsRejected() {
        assertThrows(ServiceException.class, () -> CategoryPolicy.normalizeStatus("2"));
        assertThrows(ServiceException.class, () -> LocationPolicy.normalizeStatus("Y"));
        assertEquals("1", CategoryPolicy.normalizeStatus("1"));
    }
}
